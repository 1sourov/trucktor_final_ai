package com.example.data.remote

import com.example.data.model.SupabaseErrorDto
import com.squareup.moshi.JsonDataException
import com.squareup.moshi.JsonEncodingException
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import okhttp3.ConnectionPool
import okhttp3.Dns
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.logging.HttpLoggingInterceptor
import org.json.JSONObject
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.io.IOException
import java.net.ConnectException
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLException
import javax.net.ssl.SSLHandshakeException

internal class InvalidSupabaseHostException(
    val host: String
) : UnknownHostException("Supabase host does not exist (NXDOMAIN): $host")

/**
 * IPv4-first DNS resolver with Cloudflare (1.1.1.1) and Google (8.8.8.8) DoH fallback.
 * Prevents 20s IPv6 blackhole timeouts and carrier/emulator DNS resolution failures on Android,
 * and distinguishes NXDOMAIN (deleted/invalid Supabase URL) from device offline errors.
 */
internal class ResilientSupabaseDns(
    private val systemDns: Dns = Dns.SYSTEM
) : Dns {

    private val dohClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(5, TimeUnit.SECONDS)
            .build()
    }

    override fun lookup(hostname: String): List<InetAddress> {
        val systemResults = runCatching { systemDns.lookup(hostname) }.getOrNull()
        if (!systemResults.isNullOrEmpty()) {
            return prioritizeIpv4(systemResults)
        }

        // System DNS failed -> query DoH to either resolve IPv4 or detect confirmed NXDOMAIN
        var confirmedNxDomain = false
        val dohResults = lookupViaDoh(hostname) { isNxDomain ->
            if (isNxDomain) confirmedNxDomain = true
        }
        if (dohResults.isNotEmpty()) {
            return dohResults
        }
        if (confirmedNxDomain) {
            throw InvalidSupabaseHostException(hostname)
        }

        // Final attempt with system DNS to preserve authentic UnknownHostException
        return prioritizeIpv4(systemDns.lookup(hostname))
    }

    private fun lookupViaDoh(
        hostname: String,
        onNxDomain: (Boolean) -> Unit = {}
    ): List<InetAddress> {
        val endpoints = listOf(
            "https://1.1.1.1/dns-query?name=$hostname&type=A",
            "https://8.8.8.8/resolve?name=$hostname&type=A"
        )
        for (url in endpoints) {
            val resolved = runCatching {
                val request = Request.Builder()
                    .url(url)
                    .header("Accept", "application/dns-json")
                    .build()
                dohClient.newCall(request).execute().use { resp ->
                    if (!resp.isSuccessful) return@use emptyList()
                    val body = resp.body?.string().orEmpty()
                    if (body.isBlank()) return@use emptyList()
                    val json = JSONObject(body)
                    if (json.optInt("Status", -1) == 3) {
                        onNxDomain(true)
                        return@use emptyList()
                    }
                    val answers = json.optJSONArray("Answer") ?: return@use emptyList()
                    val list = mutableListOf<InetAddress>()
                    for (i in 0 until answers.length()) {
                        val entry = answers.optJSONObject(i) ?: continue
                        if (entry.optInt("type") == 1) {
                            val ip = entry.optString("data").trim()
                            if (ip.isNotEmpty()) {
                                runCatching { InetAddress.getByName(ip) }.getOrNull()?.let { list.add(it) }
                            }
                        }
                    }
                    list
                }
            }.getOrNull()
            if (!resolved.isNullOrEmpty()) {
                return resolved
            }
        }
        return emptyList()
    }

    companion object {
        fun prioritizeIpv4(addresses: List<InetAddress>): List<InetAddress> {
            val v4 = addresses.filterIsInstance<Inet4Address>()
            val v6 = addresses.filterIsInstance<Inet6Address>()
            val other = addresses.filter { it !is Inet4Address && it !is Inet6Address }
            return v4 + other + v6
        }
    }
}

object SupabaseClientFactory {

    val moshi: Moshi by lazy {
        Moshi.Builder()
            .addLast(KotlinJsonAdapterFactory())
            .build()
    }

    private val okHttpClient: OkHttpClient by lazy {
        val logging = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BASIC
        }
        OkHttpClient.Builder()
            .dns(ResilientSupabaseDns())
            .connectionPool(ConnectionPool(5, 30, TimeUnit.SECONDS))
            .retryOnConnectionFailure(true)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .writeTimeout(25, TimeUnit.SECONDS)
            .addInterceptor(logging)
            .build()
    }

    private fun createRetrofit(): Retrofit {
        val baseUrl = if (SupabaseConfig.isConfigured) {
            "${SupabaseConfig.url}/"
        } else {
            "https://placeholder.supabase.co/"
        }
        return Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
    }

    val authApi: SupabaseAuthApi by lazy {
        createRetrofit().create(SupabaseAuthApi::class.java)
    }

    val restApi: SupabaseRestApi by lazy {
        createRetrofit().create(SupabaseRestApi::class.java)
    }

    suspend fun <T> executeWithRetry(
        maxAttempts: Int = 2,
        delayMs: Long = 350L,
        block: suspend () -> T
    ): T {
        var lastError: Throwable? = null
        repeat(maxAttempts.coerceAtLeast(1)) { attempt ->
            try {
                return block()
            } catch (ce: CancellationException) {
                throw ce
            } catch (invalidHost: InvalidSupabaseHostException) {
                throw invalidHost
            } catch (e: IOException) {
                lastError = e
                if (attempt < maxAttempts - 1) {
                    delay(delayMs * (attempt + 1))
                }
            }
        }
        throw lastError ?: IOException("Network request failed")
    }

    fun formatNetworkOrExceptionError(e: Throwable, fallbackContext: String = "সার্ভারের সাথে সংযোগ"): String {
        if (e is CancellationException) throw e
        val root = e.cause ?: e
        val invalidHost = (e as? InvalidSupabaseHostException) ?: (root as? InvalidSupabaseHostException)
        if (invalidHost != null) {
            return "সুপাবেজ সার্ভার (${invalidHost.host}) আর সক্রিয় নেই বা ভুল আছে (NXDOMAIN)। আপনার ইন্টারনেট ঠিক আছে — নতুন সক্রিয় Supabase প্রজেক্টের URL ও Anon Key নিয়ে AI Studio Secrets-এ SUPABASE_URL এবং SUPABASE_ANON_KEY আপডেট করুন।"
        }
        return when {
            e is JsonDataException || e is JsonEncodingException || root is JsonDataException || root is JsonEncodingException ->
                "সার্ভারের তথ্য পড়তে সমস্যা হয়েছে। অনুগ্রহ করে আবার চেষ্টা করুন।"
            e is SSLHandshakeException || root is SSLHandshakeException || e is SSLException || root is SSLException ->
                "নিরাপদ সংযোগ (SSL) ব্যর্থ হয়েছে। ফোনের তারিখ ও সময় সঠিক আছে কিনা দেখুন এবং আবার চেষ্টা করুন।"
            e is SocketTimeoutException || root is SocketTimeoutException ->
                "সার্ভার সাড়া দিতে বেশি সময় নিচ্ছে। অনুগ্রহ করে একটু পর আবার চেষ্টা করুন।"
            e is UnknownHostException || root is UnknownHostException ->
                "সার্ভারের ঠিকানা খুঁজে পাওয়া যায়নি। মোবাইল ডেটা/ওয়াই-ফাই বা VPN/প্রাইভেট DNS পরীক্ষা করে আবার চেষ্টা করুন।"
            e is ConnectException || root is ConnectException ->
                "সার্ভারের সাথে সংযোগ স্থাপন করা যায়নি। অনুগ্রহ করে একটু পর আবার চেষ্টা করুন।"
            e is IOException || root is IOException ->
                "নেটওয়ার্ক সংযোগ বিচ্ছিন্ন হয়েছে। অনুগ্রহ করে আবার চেষ্টা করুন।"
            else -> {
                val msg = e.localizedMessage?.take(80).orEmpty()
                if (msg.isNotBlank()) "$fallbackContext করতে সমস্যা হয়েছে: $msg" else "$fallbackContext করতে সমস্যা হয়েছে।"
            }
        }
    }

    fun readRawError(response: Response<*>): String {
        return try {
            response.errorBody()?.string().orEmpty()
        } catch (_: Exception) {
            ""
        }
    }

    fun parseBengaliError(response: Response<*>): String {
        return parseBengaliError(response.code(), readRawError(response))
    }

    fun parseBengaliError(statusCode: Int, raw: String): String {
        val parsed = if (raw.isNotBlank()) {
            try {
                moshi.adapter(SupabaseErrorDto::class.java).fromJson(raw)
            } catch (_: Exception) {
                null
            }
        } else null

        val rawCode = (parsed?.errorCode ?: "").trim()
        val rawMsg = (parsed?.msg ?: parsed?.message ?: parsed?.errorDescription ?: parsed?.error ?: raw).trim()
        val msg = "$rawCode $rawMsg".lowercase()
        return when {
            msg.contains("email not confirmed") || msg.contains("email_not_confirmed") ->
                "অ্যাকাউন্ট কনফার্ম করা হয়নি। Supabase → Authentication → Providers → Email থেকে 'Confirm email' বন্ধ করুন অথবা supabase_schema.sql চালান।"
            msg.contains("invalid login credentials") || msg.contains("invalid_grant") ->
                "আইডি/ফোন নম্বর বা পাসওয়ার্ড সঠিক নয়। অনুগ্রহ করে আবার যাচাই করুন।"
            msg.contains("unable to validate email") || msg.contains("invalid format") ->
                "সঠিক ফোন নম্বর বা ইমেইল লিখুন।"
            msg.contains("admin_already_exists") ->
                "অ্যাডমিন অ্যাকাউন্ট ইতিমধ্যেই সেট করা আছে। অনুগ্রহ করে অ্যাডমিন আইডি ও পাসওয়ার্ড দিয়ে লগইন করুন।"
            msg.contains("already registered") || msg.contains("already exists") || msg.contains("duplicate") || msg.contains("user_already_exists") ->
                "এই ফোন নম্বর দিয়ে ইতিমধ্যে অ্যাকাউন্ট খোলা আছে। অনুগ্রহ করে লগইন করুন।"
            msg.contains("password") && msg.contains("6") ->
                "পাসওয়ার্ড কমপক্ষে ৬ অক্ষরের হতে হবে।"
            msg.contains("rate_limit") || msg.contains("over_email_send_rate_limit") || statusCode == 429 ->
                "Supabase ইমেইল রেট-লিমিট পূর্ণ হয়েছে। সমাধানের জন্য supabase_schema.sql আবার Run করুন অথবা Authentication → Providers → Email থেকে 'Confirm email' বন্ধ করুন।"
            msg.contains("database error") ->
                "ডাটাবেসে তথ্য সংরক্ষণ করতে সমস্যা হয়েছে। Supabase SQL Editor-এ supabase_schema.sql চালানো আছে কিনা দেখুন।"
            msg.contains("signup_disabled") || msg.contains("signups not allowed") ->
                "Supabase সেটিংসে নতুন অ্যাকাউন্ট খোলা বন্ধ আছে। Email/Phone Auth চালু করুন।"
            msg.contains("phone") && msg.contains("disabled") ->
                "সুপাবেজ সেটিংসে ফোন বা ইমেইল লগইন চালু করুন।"
            msg.contains("jwt") || statusCode == 401 ->
                "সেশনের মেয়াদ শেষ হয়েছে। অনুগ্রহ করে আবার লগইন করুন।"
            statusCode in 500..504 ->
                "সার্ভার সাময়িকভাবে ব্যস্ত আছে ($statusCode)। একটু পর আবার চেষ্টা করুন।"
            statusCode == 403 -> {
                val hint = rawCode.ifBlank { rawMsg.take(60) }
                if (hint.isNotBlank()) {
                    "এই কাজটি করার অনুমতি নেই (403: $hint)। আপনার অ্যাকাউন্ট অনুমোদিত কিনা এবং supabase_schema.sql চালানো আছে কিনা যাচাই করুন।"
                } else {
                    "এই কাজটি করার অনুমতি নেই। আপনার অ্যাকাউন্ট অনুমোদিত কিনা যাচাই করুন।"
                }
            }
            else -> {
                val hint = rawCode.ifBlank { rawMsg.take(60) }
                if (hint.isNotBlank()) {
                    "সার্ভারের সাথে সংযোগ করতে সমস্যা হয়েছে ($statusCode: $hint)।"
                } else {
                    "সার্ভারের সাথে সংযোগ করতে সমস্যা হয়েছে ($statusCode)।"
                }
            }
        }
    }
}
