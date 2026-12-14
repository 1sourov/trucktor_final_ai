package com.example.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.example.data.local.OfflineCacheStore
import com.example.data.local.SessionStore
import com.example.data.model.AccountStatus
import com.example.data.model.AccountingEntry
import com.example.data.model.AuthUpdateUserRequest
import com.example.data.model.CreateAccountingLegacyRequest
import com.example.data.model.CreateAccountingRequest
import com.example.data.model.CreateFuelLegacyRequest
import com.example.data.model.CreateFuelRequest
import com.example.data.model.CreateLandMeasurementRequest
import com.example.data.model.DeveloperProfile
import com.example.data.model.EmailLoginRequest
import com.example.data.model.EmailSignupRequest
import com.example.data.model.FuelEntry
import com.example.data.model.LandMeasurement
import com.example.data.model.PendingSyncItem
import com.example.data.model.PendingSyncType
import com.example.data.model.PhoneLoginRequest
import com.example.data.model.PhoneSignupRequest
import com.example.data.model.PortalRole
import com.example.data.model.RefreshTokenRequest
import com.example.data.model.RegisterTractorUserRequest
import com.example.data.model.RenewUserSubscriptionRpcRequest
import com.example.data.model.SetupInitialAdminRpcRequest
import com.example.data.model.TractorLocation
import com.example.data.model.UpdateAccountStatusRequest
import com.example.data.model.UpdateAccountingDueRequest
import com.example.data.model.UpdateAccountingEntryRequest
import com.example.data.model.UpdateAdminCredentialsRpcRequest
import com.example.data.model.UpdateProfileRequest
import com.example.data.model.UpdateSubscriptionStatusRequest
import com.example.data.model.UpsertDeveloperProfileRequest
import com.example.data.model.UpsertLocationRequest
import com.example.data.model.UserProfile
import com.example.data.model.UserSubscription
import com.example.data.remote.SupabaseClientFactory
import com.example.data.remote.SupabaseConfig
import com.example.ui.components.BengaliFormatters
import com.example.utils.SubscriptionCalculator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.UUID
import kotlin.math.abs

sealed class RepoResult<out T> {
    data class Success<T>(val data: T, val isOfflineSaved: Boolean = false) : RepoResult<T>()
    data class Error(val message: String) : RepoResult<Nothing>()
}

class TractorRepository(
    private val sessionStore: SessionStore,
    private val offlineCache: OfflineCacheStore
) {

    companion object {
        fun convertIndicDigitsToAscii(input: String): String {
            val sb = StringBuilder(input.length)
            for (ch in input) {
                when (ch) {
                    in '০'..'৯' -> sb.append(('0'.code + (ch.code - '০'.code)).toChar())
                    in '\u0660'..'\u0669' -> sb.append(('0'.code + (ch.code - '\u0660'.code)).toChar())
                    else -> sb.append(ch)
                }
            }
            return sb.toString()
        }

        fun normalizePhoneForSupabaseStatic(rawPhone: String): String {
            val ascii = convertIndicDigitsToAscii(rawPhone).trim()
            val cleaned = ascii.replace(Regex("[\\s\\-()]+"), "")
            val digitsOnly = cleaned.filter { it in '0'..'9' }
            return when {
                cleaned.startsWith("+") && digitsOnly.isNotEmpty() -> "+$digitsOnly"
                digitsOnly.startsWith("00880") && digitsOnly.length >= 14 -> "+${digitsOnly.drop(2)}"
                digitsOnly.startsWith("880") && digitsOnly.length >= 13 -> "+$digitsOnly"
                digitsOnly.startsWith("01") -> "+88$digitsOnly"
                digitsOnly.startsWith("1") && digitsOnly.length == 10 -> "+880$digitsOnly"
                digitsOnly.isNotEmpty() -> "+880$digitsOnly"
                else -> cleaned
            }
        }

        fun phoneToInternalEmailStatic(rawPhone: String): String {
            val ascii = convertIndicDigitsToAscii(rawPhone).trim()
            if (ascii.contains("@")) return ascii.lowercase()
            val digits = normalizePhoneForSupabaseStatic(ascii).filter { it in '0'..'9' }
            return "tb.$digits@tractorbondhu.com"
        }

        fun normalizeAdminIdToEmail(rawId: String): String {
            val trimmed = rawId.trim().lowercase()
            if (trimmed.isEmpty()) return ""
            if (trimmed.contains("@")) return trimmed
            val sanitized = trimmed.replace(Regex("[^a-z0-9._-]"), "")
            if (sanitized.isEmpty()) return ""
            return "admin.$sanitized@tractorbondhu.com"
        }

        fun sanitizeDialablePhone(rawPhone: String?): String {
            if (rawPhone.isNullOrBlank()) return ""
            val ascii = convertIndicDigitsToAscii(rawPhone).trim()
            val hasLeadingPlus = ascii.startsWith("+")
            val digits = ascii.filter { it in '0'..'9' }
            if (digits.length < 3) return ""
            return if (hasLeadingPlus) "+$digits" else digits
        }
    }

    private val authApi = SupabaseClientFactory.authApi
    private val restApi = SupabaseClientFactory.restApi
    private val syncMutex = Mutex()

    fun isBackendConfigured(): Boolean = SupabaseConfig.isConfigured

    private fun bearer(token: String): String = "Bearer $token"

    private fun isNetworkFailure(t: Throwable): Boolean =
        t is IOException || t.cause is IOException

    private fun isTransientGatewayError(code: Int): Boolean =
        code == 408 || code in 502..504

    private fun isValidUuid(value: String?): Boolean {
        if (value.isNullOrBlank()) return false
        return runCatching { UUID.fromString(value); true }.getOrDefault(false)
    }

    fun getPendingSyncCount(userId: String): Int = offlineCache.getPendingQueue(userId).size

    fun getCachedAccountingEntries(userId: String): List<AccountingEntry> {
        val phones = offlineCache.getCustomerPhones(userId)
        return offlineCache.getCachedAccounting(userId).map { entry ->
            enrichEntryPhone(entry, phones)
        }
    }

    fun getCustomerPhones(userId: String): Map<String, String> =
        offlineCache.getCustomerPhones(userId)

    fun saveCustomerPhone(userId: String, ownerName: String, phone: String?) {
        val clean = sanitizeDialablePhone(phone)
        if (clean.isNotBlank()) {
            offlineCache.saveCustomerPhone(userId, ownerName, clean)
        }
    }

    fun setCustomerPhoneExplicit(userId: String, ownerName: String, phone: String?) {
        val clean = sanitizeDialablePhone(phone)
        offlineCache.setCustomerPhoneExplicit(userId, ownerName, clean)
    }

    suspend fun updateCustomerPhoneForEntries(
        userId: String,
        ownerName: String,
        rawPhone: String,
        latestSyncedEntry: AccountingEntry?
    ): String {
        val clean = sanitizeDialablePhone(rawPhone)
        offlineCache.setCustomerPhoneExplicit(userId, ownerName, clean)
        val customerKey = OfflineCacheStore.normalizeCustomerKey(ownerName)
        if (customerKey.isNotBlank()) {
            val updatedCache = offlineCache.getCachedAccounting(userId).map { entry ->
                if (OfflineCacheStore.normalizeCustomerKey(entry.ownerName) == customerKey) {
                    entry.copy(ownerPhone = clean.ifBlank { null })
                } else entry
            }
            offlineCache.saveCachedAccounting(userId, updatedCache)
        }
        val target = latestSyncedEntry
        if (target != null && !target.isPendingSync) {
            val req = UpdateAccountingEntryRequest(
                ownerName = target.ownerName,
                ownerPhone = clean,
                landAmount = target.landAmount,
                landUnit = target.landUnit,
                legacyLandColumn = target.landShotok ?: target.kathaEquivalent,
                bighaEquivalent = target.bighaEquivalent,
                ratePerBigha = target.ratePerBigha,
                totalAmount = target.totalAmount,
                paidAmount = target.paidAmount,
                dueAmount = target.dueAmount,
                paymentStatus = target.paymentStatus,
                paymentDate = target.effectiveDate,
                note = target.note.orEmpty()
            )
            runCatching { updateAccountingEntry(target, req) }
        }
        return clean
    }

    private fun enrichEntryPhone(
        entry: AccountingEntry,
        phoneMap: Map<String, String>
    ): AccountingEntry {
        val ownPhone = sanitizeDialablePhone(entry.ownerPhone)
        if (ownPhone.isNotBlank()) {
            return if (ownPhone == entry.ownerPhone) entry else entry.copy(ownerPhone = ownPhone)
        }
        val mapped = phoneMap[OfflineCacheStore.normalizeCustomerKey(entry.ownerName)].orEmpty()
        return if (mapped.isNotBlank()) entry.copy(ownerPhone = mapped) else entry
    }

    fun getCachedFuelEntries(userId: String): List<FuelEntry> =
        offlineCache.getCachedFuel(userId)

    fun getCachedLocations(userId: String): List<TractorLocation> =
        offlineCache.getCachedLocations(userId)

    fun getCachedLandMeasurements(userId: String): List<LandMeasurement> =
        offlineCache.getCachedMeasurements(userId)

    fun getLinkedMeasurementIds(userId: String): Set<String> =
        offlineCache.getLinkedMeasurementIds(userId)

    fun markMeasurementLinked(userId: String, measurementId: String) =
        offlineCache.markMeasurementLinked(userId, measurementId)

    fun getCachedDeveloperProfile(): DeveloperProfile = offlineCache.getCachedDeveloperProfile()

    fun normalizePhoneForSupabase(rawPhone: String): String =
        normalizePhoneForSupabaseStatic(rawPhone)

    suspend fun restoreSession(): RepoResult<UserProfile?> {
        if (!SupabaseConfig.isConfigured) {
            return RepoResult.Success(null)
        }
        val stored = sessionStore.getSession()
        if (stored.accessToken.isBlank() || stored.userId.isBlank()) {
            return RepoResult.Success(null)
        }
        return try {
            val apiKey = SupabaseConfig.anonKey
            val userResp = SupabaseClientFactory.executeWithRetry {
                authApi.getCurrentUser(apiKey, bearer(stored.accessToken))
            }
            var activeToken = stored.accessToken
            var activeUserId = stored.userId

            if (!userResp.isSuccessful) {
                if (stored.refreshToken.isNotBlank()) {
                    val refreshResp = SupabaseClientFactory.executeWithRetry {
                        authApi.refreshSession(
                            apiKey,
                            RefreshTokenRequest(stored.refreshToken)
                        )
                    }
                    val refreshed = refreshResp.body()
                    if (refreshResp.isSuccessful && refreshed?.accessToken != null && refreshed.user != null) {
                        activeToken = refreshed.accessToken
                        activeUserId = refreshed.user.id
                        sessionStore.saveSession(
                            accessToken = activeToken,
                            refreshToken = refreshed.refreshToken ?: stored.refreshToken,
                            userId = activeUserId,
                            portalRole = stored.portalRole
                        )
                    } else {
                        sessionStore.clearSession()
                        offlineCache.clearUserDataCaches(stored.userId, preservePendingOffline = true)
                        return RepoResult.Success(null)
                    }
                } else {
                    sessionStore.clearSession()
                    offlineCache.clearUserDataCaches(stored.userId, preservePendingOffline = true)
                    return RepoResult.Success(null)
                }
            }

            fetchProfile(activeUserId, activeToken)
        } catch (e: Exception) {
            val cached = offlineCache.getCachedUserProfile(stored.userId)
            if (isNetworkFailure(e) && cached != null) {
                RepoResult.Success(cached)
            } else {
                RepoResult.Error(SupabaseClientFactory.formatNetworkOrExceptionError(e, "সেশন যাচাই"))
            }
        }
    }

    private fun phoneToInternalEmail(rawPhone: String): String =
        phoneToInternalEmailStatic(rawPhone)

    private fun shouldFallbackToEmailSignup(rawError: String): Boolean {
        val lower = rawError.lowercase()
        val isDuplicateOrWeakPassword = lower.contains("already") ||
            lower.contains("duplicate") ||
            (lower.contains("password") && lower.contains("6"))
        return !isDuplicateOrWeakPassword && (
            lower.contains("phone") ||
                lower.contains("sms") ||
                lower.contains("otp") ||
                lower.contains("provider") ||
                lower.contains("disabled") ||
                lower.contains("unsupported") ||
                lower.contains("twilio")
            )
    }

    suspend fun signUpDriverOrOwner(
        fullName: String,
        rawPhone: String,
        password: String,
        role: PortalRole
    ): RepoResult<UserProfile> {
        if (!SupabaseConfig.isConfigured) {
            return RepoResult.Error("সুপাবেজ সেটআপ সম্পূর্ণ নয়। AI Studio Secrets-এ SUPABASE_URL এবং SUPABASE_ANON_KEY যোগ করুন।")
        }
        val asciiPhoneInput = convertIndicDigitsToAscii(rawPhone).trim()
        val normalizedPhone = normalizePhoneForSupabase(asciiPhoneInput)
        val generatedDriverCode = if (role == PortalRole.DRIVER) {
            val suffix = (abs(normalizedPhone.hashCode()) % 90 + 10)
            "TR-$suffix"
        } else {
            ""
        }
        val metadata = mapOf(
            "full_name" to fullName.trim(),
            "phone" to asciiPhoneInput,
            "role" to role.dbValue,
            "driver_code" to generatedDriverCode,
            "account_status" to AccountStatus.PENDING.dbValue
        )

        val internalEmail = phoneToInternalEmail(asciiPhoneInput)

        return try {
            val anonBearer = if (SupabaseConfig.anonKey.startsWith("eyJ")) {
                bearer(SupabaseConfig.anonKey)
            } else {
                null
            }
            val rpcResp = SupabaseClientFactory.executeWithRetry {
                restApi.registerTractorUser(
                    apiKey = SupabaseConfig.anonKey,
                    bearerToken = anonBearer,
                    request = RegisterTractorUserRequest(
                        fullName = fullName.trim(),
                        phone = asciiPhoneInput,
                        internalEmail = internalEmail,
                        password = password,
                        role = role.dbValue,
                        driverCode = generatedDriverCode
                    )
                )
            }

            if (rpcResp.isSuccessful) {
                val loginResp = SupabaseClientFactory.executeWithRetry {
                    authApi.signInWithEmail(
                        apiKey = SupabaseConfig.anonKey,
                        request = EmailLoginRequest(email = internalEmail, password = password)
                    )
                }
                if (!loginResp.isSuccessful) {
                    return RepoResult.Error(SupabaseClientFactory.parseBengaliError(loginResp))
                }
                val session = loginResp.body()
                val token = session?.accessToken.orEmpty()
                val userId = session?.user?.id.orEmpty()
                if (token.isBlank() || userId.isBlank()) {
                    return RepoResult.Error("অ্যাকাউন্ট তৈরি হয়েছে, অনুগ্রহ করে লগইন করুন।")
                }
                sessionStore.saveSession(
                    accessToken = token,
                    refreshToken = session?.refreshToken.orEmpty(),
                    userId = userId,
                    portalRole = role.dbValue
                )
                return fetchProfile(userId, token)
            }

            val rpcRawErr = SupabaseClientFactory.readRawError(rpcResp)
            if (rpcResp.code() != 404 && !rpcRawErr.contains("PGRST202")) {
                return RepoResult.Error(SupabaseClientFactory.parseBengaliError(rpcResp.code(), rpcRawErr))
            }

            val emailResp = SupabaseClientFactory.executeWithRetry {
                authApi.signUpWithEmail(
                    apiKey = SupabaseConfig.anonKey,
                    request = EmailSignupRequest(
                        email = internalEmail,
                        password = password,
                        data = metadata
                    )
                )
            }

            val activeSession = if (emailResp.isSuccessful) {
                val emailBody = emailResp.body()
                if (emailBody?.accessToken.isNullOrBlank()) {
                    val loginResp = SupabaseClientFactory.executeWithRetry {
                        authApi.signInWithEmail(
                            apiKey = SupabaseConfig.anonKey,
                            request = EmailLoginRequest(email = internalEmail, password = password)
                        )
                    }
                    if (!loginResp.isSuccessful || loginResp.body()?.accessToken.isNullOrBlank()) {
                        return RepoResult.Error(
                            "অ্যাকাউন্ট তৈরি হয়েছে! সরাসরি লগইনের জন্য Supabase → Authentication → Providers → Email থেকে 'Confirm email' বন্ধ করুন।"
                        )
                    }
                    loginResp.body()!!
                } else {
                    emailBody!!
                }
            } else {
                val emailRawErr = SupabaseClientFactory.readRawError(emailResp)
                if (shouldFallbackToEmailSignup(emailRawErr)) {
                    val phoneResp = SupabaseClientFactory.executeWithRetry {
                        authApi.signUpWithPhone(
                            apiKey = SupabaseConfig.anonKey,
                            request = PhoneSignupRequest(
                                phone = normalizedPhone,
                                password = password,
                                data = metadata
                            )
                        )
                    }
                    if (!phoneResp.isSuccessful || phoneResp.body()?.accessToken.isNullOrBlank()) {
                        return RepoResult.Error(SupabaseClientFactory.parseBengaliError(phoneResp))
                    }
                    phoneResp.body()!!
                } else {
                    return RepoResult.Error(SupabaseClientFactory.parseBengaliError(emailResp.code(), emailRawErr))
                }
            }

            val token = activeSession.accessToken.orEmpty()
            val userId = activeSession.user?.id.orEmpty()
            if (token.isBlank() || userId.isBlank()) {
                return RepoResult.Error("অ্যাকাউন্ট তৈরি করা যায়নি।")
            }
            sessionStore.saveSession(
                accessToken = token,
                refreshToken = activeSession.refreshToken.orEmpty(),
                userId = userId,
                portalRole = role.dbValue
            )
            fetchProfile(userId, token)
        } catch (e: Exception) {
            RepoResult.Error(SupabaseClientFactory.formatNetworkOrExceptionError(e, "অ্যাকাউন্ট তৈরি"))
        }
    }

    suspend fun signInDriverOrOwner(
        rawPhone: String,
        password: String,
        expectedRole: PortalRole
    ): RepoResult<UserProfile> {
        if (!SupabaseConfig.isConfigured) {
            return RepoResult.Error("সুপাবেজ সেটআপ সম্পূর্ণ নয়। AI Studio Secrets-এ SUPABASE_URL এবং SUPABASE_ANON_KEY যোগ করুন।")
        }
        val asciiInput = convertIndicDigitsToAscii(rawPhone).trim()
        val normalizedPhone = normalizePhoneForSupabase(asciiInput)
        val internalEmail = phoneToInternalEmail(asciiInput)
        return try {
            // Try mapped email login first (used by register_tractor_user & zero-OTP signup)
            val emailResp = SupabaseClientFactory.executeWithRetry {
                authApi.signInWithEmail(
                    apiKey = SupabaseConfig.anonKey,
                    request = EmailLoginRequest(email = internalEmail, password = password)
                )
            }

            val session = if (emailResp.isSuccessful && !emailResp.body()?.accessToken.isNullOrBlank()) {
                emailResp.body()!!
            } else {
                val emailErrRaw = if (!emailResp.isSuccessful) {
                    SupabaseClientFactory.readRawError(emailResp)
                } else ""
                val lowerEmailErr = emailErrRaw.lowercase()
                if (lowerEmailErr.contains("email not confirmed") || lowerEmailErr.contains("email_not_confirmed")) {
                    return RepoResult.Error(SupabaseClientFactory.parseBengaliError(emailResp.code(), emailErrRaw))
                }
                if (asciiInput.contains("@")) {
                    return RepoResult.Error(SupabaseClientFactory.parseBengaliError(emailResp.code(), emailErrRaw))
                }

                // Fallback to native Supabase phone login if user was originally registered via phone auth
                val phoneResp = SupabaseClientFactory.executeWithRetry {
                    authApi.signInWithPhone(
                        apiKey = SupabaseConfig.anonKey,
                        request = PhoneLoginRequest(phone = normalizedPhone, password = password)
                    )
                }
                if (phoneResp.isSuccessful && !phoneResp.body()?.accessToken.isNullOrBlank()) {
                    phoneResp.body()!!
                } else {
                    val phoneErrRaw = if (!phoneResp.isSuccessful) {
                        SupabaseClientFactory.readRawError(phoneResp)
                    } else ""
                    val lowerPhoneErr = phoneErrRaw.lowercase()
                    val preferredError = if (
                        lowerEmailErr.contains("invalid") ||
                        lowerPhoneErr.contains("phone") ||
                        lowerPhoneErr.contains("disabled")
                    ) {
                        SupabaseClientFactory.parseBengaliError(emailResp.code(), emailErrRaw)
                    } else {
                        SupabaseClientFactory.parseBengaliError(phoneResp.code(), phoneErrRaw)
                    }
                    return RepoResult.Error(preferredError)
                }
            }

            val token = session.accessToken
            val userId = session.user?.id
            if (token.isNullOrBlank() || userId.isNullOrBlank()) {
                return RepoResult.Error("লগইন তথ্য সঠিক নয়।")
            }
            val profileResult = fetchProfile(userId, token)
            if (profileResult is RepoResult.Success) {
                val profile = profileResult.data
                if (profile.portalRole != expectedRole) {
                    return RepoResult.Error("এই অ্যাকাউন্টটি ${profile.portalRole.bengaliTitle} পোর্টালের জন্য নিবন্ধিত। সঠিক পোর্টাল নির্বাচন করুন।")
                }
                sessionStore.saveSession(
                    accessToken = token,
                    refreshToken = session.refreshToken.orEmpty(),
                    userId = userId,
                    portalRole = profile.role
                )
            }
            profileResult
        } catch (e: Exception) {
            RepoResult.Error(SupabaseClientFactory.formatNetworkOrExceptionError(e, "লগইন"))
        }
    }

    suspend fun hasAdminAccount(): Boolean? {
        if (!SupabaseConfig.isConfigured) return null
        return try {
            val anonBearer = if (SupabaseConfig.anonKey.startsWith("eyJ")) {
                bearer(SupabaseConfig.anonKey)
            } else {
                null
            }
            val resp = SupabaseClientFactory.executeWithRetry {
                restApi.hasAdminAccountRpc(SupabaseConfig.anonKey, anonBearer)
            }
            if (resp.isSuccessful) resp.body() else null
        } catch (_: Exception) {
            null
        }
    }

    suspend fun setupInitialAdmin(
        adminId: String,
        password: String,
        fullName: String
    ): RepoResult<UserProfile> {
        if (!SupabaseConfig.isConfigured) {
            return RepoResult.Error("সুপাবেজ সেটআপ সম্পূর্ণ নয়। AI Studio Secrets-এ SUPABASE_URL এবং SUPABASE_ANON_KEY যোগ করুন।")
        }
        val resolvedEmail = normalizeAdminIdToEmail(adminId)
        if (resolvedEmail.isBlank()) {
            return RepoResult.Error("সঠিক অ্যাডমিন আইডি বা ইমেইল লিখুন।")
        }
        return try {
            val anonBearer = if (SupabaseConfig.anonKey.startsWith("eyJ")) {
                bearer(SupabaseConfig.anonKey)
            } else {
                null
            }
            val resp = SupabaseClientFactory.executeWithRetry {
                restApi.setupInitialAdminRpc(
                    apiKey = SupabaseConfig.anonKey,
                    bearerToken = anonBearer,
                    request = SetupInitialAdminRpcRequest(
                        email = resolvedEmail,
                        password = password,
                        fullName = fullName.trim().ifBlank { "অ্যাডমিন" }
                    )
                )
            }
            if (!resp.isSuccessful) {
                return RepoResult.Error(SupabaseClientFactory.parseBengaliError(resp))
            }
            signInAdmin(adminId, password)
        } catch (e: Exception) {
            RepoResult.Error(SupabaseClientFactory.formatNetworkOrExceptionError(e, "অ্যাডমিন সেটআপ"))
        }
    }

    suspend fun signInAdmin(adminId: String, password: String): RepoResult<UserProfile> {
        if (!SupabaseConfig.isConfigured) {
            return RepoResult.Error("সুপাবেজ সেটআপ সম্পূর্ণ নয়। AI Studio Secrets-এ SUPABASE_URL এবং SUPABASE_ANON_KEY যোগ করুন।")
        }
        val resolvedEmail = normalizeAdminIdToEmail(adminId)
        if (resolvedEmail.isBlank()) {
            return RepoResult.Error("সঠিক অ্যাডমিন আইডি বা ইমেইল লিখুন।")
        }
        return try {
            val resp = SupabaseClientFactory.executeWithRetry {
                authApi.signInWithEmail(
                    apiKey = SupabaseConfig.anonKey,
                    request = EmailLoginRequest(email = resolvedEmail, password = password)
                )
            }
            if (!resp.isSuccessful) {
                return RepoResult.Error(SupabaseClientFactory.parseBengaliError(resp))
            }
            val body = resp.body()
            val token = body?.accessToken
            val userId = body?.user?.id
            if (token.isNullOrBlank() || userId.isNullOrBlank()) {
                return RepoResult.Error("অ্যাডমিন লগইন তথ্য সঠিক নয়।")
            }
            val profileResult = fetchProfile(userId, token)
            if (profileResult is RepoResult.Success) {
                val profile = profileResult.data
                if (profile.portalRole != PortalRole.ADMIN || profile.statusEnum != AccountStatus.APPROVED) {
                    return RepoResult.Error("এই অ্যাকাউন্টটি অ্যাডমিন প্যানেল অ্যাক্সেসের জন্য অনুমোদিত নয়।")
                }
                sessionStore.saveSession(
                    accessToken = token,
                    refreshToken = body.refreshToken.orEmpty(),
                    userId = userId,
                    portalRole = PortalRole.ADMIN.dbValue
                )
            }
            profileResult
        } catch (e: Exception) {
            RepoResult.Error(SupabaseClientFactory.formatNetworkOrExceptionError(e, "অ্যাডমিন লগইন"))
        }
    }

    suspend fun refreshCurrentProfile(): RepoResult<UserProfile> {
        val stored = sessionStore.getSession()
        if (stored.accessToken.isBlank() || stored.userId.isBlank()) {
            return RepoResult.Error("সেশন পাওয়া যায়নি।")
        }
        val initialResult = fetchProfile(stored.userId, stored.accessToken)
        if (initialResult is RepoResult.Success || stored.refreshToken.isBlank() || !SupabaseConfig.isConfigured) {
            return initialResult
        }
        return try {
            val probeResp = restApi.getProfileById(
                apiKey = SupabaseConfig.anonKey,
                bearerToken = bearer(stored.accessToken),
                idFilter = "eq.${stored.userId}"
            )
            if (probeResp.code() == 401) {
                val refreshResp = authApi.refreshSession(
                    SupabaseConfig.anonKey,
                    RefreshTokenRequest(stored.refreshToken)
                )
                val refreshed = refreshResp.body()
                if (refreshResp.isSuccessful && refreshed?.accessToken != null && refreshed.user != null) {
                    sessionStore.saveSession(
                        accessToken = refreshed.accessToken,
                        refreshToken = refreshed.refreshToken ?: stored.refreshToken,
                        userId = refreshed.user.id,
                        portalRole = stored.portalRole
                    )
                    return fetchProfile(refreshed.user.id, refreshed.accessToken)
                }
            }
            initialResult
        } catch (_: Exception) {
            initialResult
        }
    }

    private suspend fun fetchProfile(userId: String, token: String): RepoResult<UserProfile> {
        return try {
            val resp = SupabaseClientFactory.executeWithRetry {
                restApi.getProfileById(
                    apiKey = SupabaseConfig.anonKey,
                    bearerToken = bearer(token),
                    idFilter = "eq.$userId"
                )
            }
            if (!resp.isSuccessful) {
                return RepoResult.Error(SupabaseClientFactory.parseBengaliError(resp))
            }
            val rawProfile = resp.body()?.firstOrNull()
                ?: return RepoResult.Error("প্রোফাইল ডাটাবেসে পাওয়া যায়নি। সুপাবেজ স্কিমা SQL চালানো আছে কিনা দেখুন।")

            val subscription = if (rawProfile.portalRole != PortalRole.ADMIN) {
                val subResp = runCatching {
                    restApi.getSubscriptionByUserId(
                        apiKey = SupabaseConfig.anonKey,
                        bearerToken = bearer(token),
                        userIdFilter = "eq.$userId"
                    )
                }.getOrNull()
                if (subResp != null && subResp.isSuccessful) {
                    subResp.body()?.firstOrNull()
                } else {
                    offlineCache.getCachedUserProfile(userId)?.subscription
                }
            } else {
                null
            }

            val profile = rawProfile.copy(subscription = subscription)
            offlineCache.saveCachedUserProfile(userId, profile)
            RepoResult.Success(profile)
        } catch (e: Exception) {
            val cached = offlineCache.getCachedUserProfile(userId)
            if (isNetworkFailure(e) && cached != null && cached.id == userId) {
                RepoResult.Success(cached)
            } else {
                RepoResult.Error(SupabaseClientFactory.formatNetworkOrExceptionError(e, "প্রোফাইল লোড"))
            }
        }
    }

    suspend fun signOut() {
        val stored = sessionStore.getSession()
        try {
            if (SupabaseConfig.isConfigured && stored.accessToken.isNotBlank()) {
                authApi.signOut(SupabaseConfig.anonKey, bearer(stored.accessToken))
            }
        } catch (_: Exception) {
        } finally {
            sessionStore.clearSession()
            if (stored.userId.isNotBlank()) {
                // Keep any pending offline entries isolated safely under stored.userId while clearing synced caches
                offlineCache.clearUserDataCaches(stored.userId, preservePendingOffline = true)
            }
        }
    }

    suspend fun syncPendingQueue(): Int = syncMutex.withLock {
        val session = sessionStore.getSession()
        val token = session.accessToken
        val userId = session.userId
        if (token.isBlank() || userId.isBlank() || !SupabaseConfig.isConfigured) return@withLock 0

        val queue = offlineCache.getPendingQueue(userId)
        if (queue.isEmpty()) return@withLock 0

        var syncedCount = 0
        val idReplacements = mutableMapOf<String, String>()

        for (item in queue) {
            // Never sync items belonging to another user
            if (item.userId.isNotBlank() && item.userId != userId) {
                continue
            }

            try {
                val ok = when (item.type) {
                    PendingSyncType.CREATE_ACCOUNTING -> {
                        val rawReq = item.accountingRequest
                        if (rawReq == null) true else {
                            val reqUuid = rawReq.id?.takeIf { isValidUuid(it) }
                                ?: item.localRecordId.removePrefix("local_").takeIf { isValidUuid(it) }
                                ?: UUID.randomUUID().toString()
                            val scopedReq = rawReq.copy(id = reqUuid, driverId = userId)
                            val res = createAccountingRemote(token, userId, scopedReq)
                            if (res != null) {
                                idReplacements[item.localRecordId] = res.id
                                val enriched = res.copy(
                                    ownerPhone = sanitizeDialablePhone(res.ownerPhone).ifBlank { sanitizeDialablePhone(scopedReq.ownerPhone) }.ifBlank { null },
                                    entryTime = res.entryTime?.takeIf { it.isNotBlank() } ?: scopedReq.entryTime,
                                    landShotok = res.landShotok ?: scopedReq.legacyLandColumn
                                )
                                enriched.ownerPhone?.let { saveCustomerPhone(userId, enriched.ownerName, it) }
                                val cached = offlineCache.getCachedAccounting(userId)
                                    .map { if (it.id == item.localRecordId) enriched else it }
                                    .distinctBy { it.id }
                                offlineCache.saveCachedAccounting(userId, cached)
                                offlineCache.remapPendingTargetIds(userId, item.localRecordId, res.id)
                                true
                            } else false
                        }
                    }

                    PendingSyncType.UPDATE_ACCOUNTING -> {
                        val rawId = item.targetEntryId
                        val targetId = if (rawId != null) idReplacements[rawId] ?: rawId else null
                        val req = item.updateAccountingRequest
                        if (targetId.isNullOrBlank() || req == null) true
                        else if (targetId.startsWith("local_")) false
                        else {
                            val updated = updateAccountingRemote(token, userId, targetId, req)
                            if (updated != null) {
                                val enriched = updated.copy(
                                    ownerPhone = sanitizeDialablePhone(updated.ownerPhone).ifBlank { sanitizeDialablePhone(req.ownerPhone) }.ifBlank { null }
                                )
                                enriched.ownerPhone?.let { saveCustomerPhone(userId, enriched.ownerName, it) }
                                val cached = offlineCache.getCachedAccounting(userId)
                                    .map { if (it.id == targetId) enriched else it }
                                    .distinctBy { it.id }
                                offlineCache.saveCachedAccounting(userId, cached)
                                true
                            } else false
                        }
                    }

                    PendingSyncType.DELETE_ACCOUNTING -> {
                        val rawId = item.targetEntryId
                        val targetId = if (rawId != null) idReplacements[rawId] ?: rawId else null
                        if (targetId.isNullOrBlank() || targetId.startsWith("local_")) true
                        else {
                            val resp = restApi.deleteAccountingEntry(
                                apiKey = SupabaseConfig.anonKey,
                                bearerToken = bearer(token),
                                idFilter = "eq.$targetId",
                                driverIdFilter = "eq.$userId"
                            )
                            resp.isSuccessful || resp.code() == 404
                        }
                    }

                    PendingSyncType.SETTLE_DUE -> {
                        val rawId = item.settleEntryId
                        val targetId = if (rawId != null) idReplacements[rawId] ?: rawId else null
                        val req = item.settleRequest
                        if (targetId.isNullOrBlank() || req == null) true
                        else if (targetId.startsWith("local_")) false
                        else {
                            val resp = restApi.updateAccountingDue(
                                apiKey = SupabaseConfig.anonKey,
                                bearerToken = bearer(token),
                                idFilter = "eq.$targetId",
                                driverIdFilter = "eq.$userId",
                                body = req
                            )
                            if (resp.isSuccessful) {
                                val updated = resp.body()?.firstOrNull()
                                if (updated != null) {
                                    val cached = offlineCache.getCachedAccounting(userId)
                                        .map { if (it.id == targetId) updated else it }
                                    offlineCache.saveCachedAccounting(userId, cached)
                                }
                                true
                            } else false
                        }
                    }

                    PendingSyncType.CREATE_FUEL -> {
                        val rawReq = item.fuelRequest
                        if (rawReq == null) true else {
                            val reqUuid = rawReq.id?.takeIf { isValidUuid(it) }
                                ?: item.localRecordId.removePrefix("local_").takeIf { isValidUuid(it) }
                                ?: UUID.randomUUID().toString()
                            val scopedReq = rawReq.copy(id = reqUuid, driverId = userId)
                            val res = createFuelRemote(token, userId, scopedReq)
                            if (res != null) {
                                idReplacements[item.localRecordId] = res.id
                                val enriched = res.copy(
                                    entryTime = res.entryTime?.takeIf { it.isNotBlank() } ?: scopedReq.entryTime
                                )
                                val cached = offlineCache.getCachedFuel(userId)
                                    .map { if (it.id == item.localRecordId) enriched else it }
                                    .distinctBy { it.id }
                                offlineCache.saveCachedFuel(userId, cached)
                                offlineCache.remapPendingTargetIds(userId, item.localRecordId, res.id)
                                true
                            } else false
                        }
                    }

                    PendingSyncType.DELETE_FUEL -> {
                        val rawId = item.targetEntryId
                        val targetId = if (rawId != null) idReplacements[rawId] ?: rawId else null
                        if (targetId.isNullOrBlank() || targetId.startsWith("local_")) true
                        else {
                            val resp = restApi.deleteFuelEntry(
                                apiKey = SupabaseConfig.anonKey,
                                bearerToken = bearer(token),
                                idFilter = "eq.$targetId",
                                driverIdFilter = "eq.$userId"
                            )
                            resp.isSuccessful || resp.code() == 404
                        }
                    }

                    PendingSyncType.CREATE_LAND_MEASUREMENT -> {
                        val rawReq = item.measurementRequest
                        if (rawReq == null) true else {
                            val reqUuid = rawReq.id?.takeIf { isValidUuid(it) }
                                ?: item.localRecordId.removePrefix("local_").takeIf { isValidUuid(it) }
                                ?: UUID.randomUUID().toString()
                            val scopedReq = rawReq.copy(id = reqUuid, driverId = userId)
                            val created = createLandMeasurementRemote(token, userId, scopedReq)
                            if (created != null) {
                                idReplacements[item.localRecordId] = created.id
                                offlineCache.remapLinkedMeasurementId(userId, item.localRecordId, created.id)
                                val cached = offlineCache.getCachedMeasurements(userId)
                                    .map { if (it.id == item.localRecordId) created else it }
                                    .distinctBy { it.id }
                                offlineCache.saveCachedMeasurements(userId, cached)
                                offlineCache.remapPendingTargetIds(userId, item.localRecordId, created.id)
                                true
                            } else false
                        }
                    }

                    PendingSyncType.DELETE_LAND_MEASUREMENT -> {
                        val rawId = item.targetEntryId
                        val targetId = if (rawId != null) idReplacements[rawId] ?: rawId else null
                        if (targetId.isNullOrBlank() || targetId.startsWith("local_")) true
                        else {
                            val resp = restApi.deleteLandMeasurement(
                                apiKey = SupabaseConfig.anonKey,
                                bearerToken = bearer(token),
                                idFilter = "eq.$targetId",
                                driverIdFilter = "eq.$userId"
                            )
                            resp.isSuccessful || resp.code() == 404
                        }
                    }

                    PendingSyncType.UPSERT_LOCATION -> {
                        val rawReq = item.locationRequest
                        if (rawReq == null) true else {
                            val scopedReq = rawReq.copy(driverId = userId)
                            val resp = restApi.upsertTractorLocation(
                                apiKey = SupabaseConfig.anonKey,
                                bearerToken = bearer(token),
                                body = scopedReq
                            )
                            resp.isSuccessful
                        }
                    }
                }
                if (ok) {
                    syncedCount++
                    // Remove only after backend confirms success so partial failures never duplicate or drop unsynced data
                    offlineCache.removePendingByQueueId(userId, item.queueId)
                } else {
                    break
                }
            } catch (_: Exception) {
                break
            }
        }
        return@withLock syncedCount
    }

    private suspend fun createAccountingRemote(
        token: String,
        userId: String,
        request: CreateAccountingRequest
    ): AccountingEntry? {
        val resp = restApi.createAccountingEntry(
            apiKey = SupabaseConfig.anonKey,
            bearerToken = bearer(token),
            body = request
        )
        if (resp.isSuccessful) {
            return resp.body()?.firstOrNull()
        }
        if (resp.code() == 409 && !request.id.isNullOrBlank()) {
            val existing = restApi.getAccountingEntryById(
                apiKey = SupabaseConfig.anonKey,
                bearerToken = bearer(token),
                idFilter = "eq.${request.id}",
                driverIdFilter = "eq.$userId"
            )
            if (existing.isSuccessful) {
                existing.body()?.firstOrNull()?.let { return it }
            }
        }
        if (isTransientGatewayError(resp.code())) {
            throw IOException("Transient error ${resp.code()}")
        }
        val rawErr = SupabaseClientFactory.readRawError(resp)
        if (resp.code() == 400 && rawErr.contains("PGRST204")) {
            val legacyResp = restApi.createAccountingEntryLegacy(
                apiKey = SupabaseConfig.anonKey,
                bearerToken = bearer(token),
                body = CreateAccountingLegacyRequest(
                    id = request.id,
                    driverId = userId,
                    driverName = request.driverName,
                    driverCode = request.driverCode,
                    ownerName = request.ownerName,
                    landAmount = request.landAmount,
                    landUnit = request.landUnit,
                    bighaEquivalent = request.bighaEquivalent,
                    ratePerBigha = request.ratePerBigha,
                    totalAmount = request.totalAmount,
                    paidAmount = request.paidAmount,
                    dueAmount = request.dueAmount,
                    paymentStatus = request.paymentStatus,
                    paymentDate = request.paymentDate,
                    note = request.note
                )
            )
            if (legacyResp.isSuccessful) {
                return legacyResp.body()?.firstOrNull()?.copy(
                    ownerPhone = request.ownerPhone.ifBlank { null },
                    landShotok = request.legacyLandColumn,
                    entryTime = request.entryTime
                )
            }
            if (legacyResp.code() == 409 && !request.id.isNullOrBlank()) {
                val existing = restApi.getAccountingEntryById(
                    apiKey = SupabaseConfig.anonKey,
                    bearerToken = bearer(token),
                    idFilter = "eq.${request.id}",
                    driverIdFilter = "eq.$userId"
                )
                if (existing.isSuccessful) {
                    existing.body()?.firstOrNull()?.let { return it }
                }
            }
        }
        return null
    }

    private suspend fun updateAccountingRemote(
        token: String,
        userId: String,
        targetId: String,
        request: UpdateAccountingEntryRequest
    ): AccountingEntry? {
        val resp = restApi.updateAccountingEntry(
            apiKey = SupabaseConfig.anonKey,
            bearerToken = bearer(token),
            idFilter = "eq.$targetId",
            driverIdFilter = "eq.$userId",
            body = request
        )
        if (resp.isSuccessful) {
            return resp.body()?.firstOrNull()
        }
        if (isTransientGatewayError(resp.code())) {
            throw IOException("Transient error ${resp.code()}")
        }
        val rawErr = SupabaseClientFactory.readRawError(resp)
        if (resp.code() == 400 && rawErr.contains("PGRST204")) {
            val legacyResp = restApi.updateAccountingEntryLegacy(
                apiKey = SupabaseConfig.anonKey,
                bearerToken = bearer(token),
                idFilter = "eq.$targetId",
                driverIdFilter = "eq.$userId",
                body = com.example.data.model.UpdateAccountingEntryLegacyRequest(
                    ownerName = request.ownerName,
                    landAmount = request.landAmount,
                    landUnit = request.landUnit,
                    bighaEquivalent = request.bighaEquivalent,
                    ratePerBigha = request.ratePerBigha,
                    totalAmount = request.totalAmount,
                    paidAmount = request.paidAmount,
                    dueAmount = request.dueAmount,
                    paymentStatus = request.paymentStatus,
                    paymentDate = request.paymentDate,
                    note = request.note
                )
            )
            if (legacyResp.isSuccessful) {
                return legacyResp.body()?.firstOrNull()?.copy(
                    ownerPhone = request.ownerPhone.ifBlank { null },
                    landShotok = request.legacyLandColumn
                )
            }
        }
        return null
    }

    private suspend fun createFuelRemote(
        token: String,
        userId: String,
        request: CreateFuelRequest
    ): FuelEntry? {
        val resp = restApi.createFuelEntry(
            apiKey = SupabaseConfig.anonKey,
            bearerToken = bearer(token),
            body = request
        )
        if (resp.isSuccessful) {
            return resp.body()?.firstOrNull()
        }
        if (resp.code() == 409 && !request.id.isNullOrBlank()) {
            val existing = restApi.getFuelEntryById(
                apiKey = SupabaseConfig.anonKey,
                bearerToken = bearer(token),
                idFilter = "eq.${request.id}",
                driverIdFilter = "eq.$userId"
            )
            if (existing.isSuccessful) {
                existing.body()?.firstOrNull()?.let { return it }
            }
        }
        if (isTransientGatewayError(resp.code())) {
            throw IOException("Transient error ${resp.code()}")
        }
        val rawErr = SupabaseClientFactory.readRawError(resp)
        if (resp.code() == 400 && rawErr.contains("PGRST204")) {
            val legacyResp = restApi.createFuelEntryLegacy(
                apiKey = SupabaseConfig.anonKey,
                bearerToken = bearer(token),
                body = CreateFuelLegacyRequest(
                    id = request.id,
                    driverId = userId,
                    driverName = request.driverName,
                    liters = request.liters,
                    costAmount = request.costAmount,
                    entryDate = request.entryDate,
                    note = request.note
                )
            )
            if (legacyResp.isSuccessful) {
                return legacyResp.body()?.firstOrNull()?.copy(
                    entryTime = request.entryTime
                )
            }
            if (legacyResp.code() == 409 && !request.id.isNullOrBlank()) {
                val existing = restApi.getFuelEntryById(
                    apiKey = SupabaseConfig.anonKey,
                    bearerToken = bearer(token),
                    idFilter = "eq.${request.id}",
                    driverIdFilter = "eq.$userId"
                )
                if (existing.isSuccessful) {
                    existing.body()?.firstOrNull()?.let { return it }
                }
            }
        }
        return null
    }

    private suspend fun createLandMeasurementRemote(
        token: String,
        userId: String,
        request: CreateLandMeasurementRequest
    ): LandMeasurement? {
        val resp = restApi.createLandMeasurement(
            apiKey = SupabaseConfig.anonKey,
            bearerToken = bearer(token),
            body = request
        )
        if (resp.isSuccessful) {
            return resp.body()?.firstOrNull()
        }
        if (resp.code() == 409 && !request.id.isNullOrBlank()) {
            val existing = restApi.getLandMeasurementById(
                apiKey = SupabaseConfig.anonKey,
                bearerToken = bearer(token),
                idFilter = "eq.${request.id}",
                driverIdFilter = "eq.$userId"
            )
            if (existing.isSuccessful) {
                existing.body()?.firstOrNull()?.let { return it }
            }
        }
        if (isTransientGatewayError(resp.code())) {
            throw IOException("Transient error ${resp.code()}")
        }
        return null
    }

    suspend fun getAccountingEntries(): RepoResult<List<AccountingEntry>> {
        val session = sessionStore.getSession()
        val token = session.accessToken
        val userId = session.userId
        if (token.isBlank() || userId.isBlank()) return RepoResult.Error("লগইন প্রয়োজন।")
        return try {
            val resp = restApi.getAccountingEntries(
                apiKey = SupabaseConfig.anonKey,
                bearerToken = bearer(token),
                driverIdFilter = "eq.$userId"
            )
            if (resp.isSuccessful) {
                val remote = resp.body().orEmpty().filter { it.driverId.isNullOrBlank() || it.driverId == userId }
                remote.forEach { item ->
                    val cleanPhone = sanitizeDialablePhone(item.ownerPhone)
                    if (cleanPhone.isNotBlank()) {
                        offlineCache.saveCustomerPhone(userId, item.ownerName, cleanPhone)
                    }
                }
                val phoneMap = offlineCache.getCustomerPhones(userId)
                val deletedIds = offlineCache.getPendingQueue(userId)
                    .filter { it.type == PendingSyncType.DELETE_ACCOUNTING && !it.targetEntryId.isNullOrBlank() }
                    .mapNotNull { it.targetEntryId }
                    .toSet()
                val pendingLocal = offlineCache.getCachedAccounting(userId).filter { it.isPendingSync }
                val merged = (pendingLocal + remote.filterNot { deletedIds.contains(it.id) })
                    .distinctBy { it.id }
                    .map { enrichEntryPhone(it, phoneMap) }
                offlineCache.saveCachedAccounting(userId, merged)
                RepoResult.Success(merged)
            } else {
                RepoResult.Error(SupabaseClientFactory.parseBengaliError(resp))
            }
        } catch (e: Exception) {
            val cached = offlineCache.getCachedAccounting(userId)
            if (isNetworkFailure(e)) {
                RepoResult.Success(cached, isOfflineSaved = true)
            } else {
                RepoResult.Error("হিসাব তালিকা লোড করা যায়নি।")
            }
        }
    }

    suspend fun createAccountingEntry(request: CreateAccountingRequest): RepoResult<AccountingEntry> {
        val session = sessionStore.getSession()
        val token = session.accessToken
        val userId = session.userId
        if (token.isBlank() || userId.isBlank()) return RepoResult.Error("লগইন প্রয়োজন।")

        val cleanPhone = sanitizeDialablePhone(request.ownerPhone)
        val remoteUuid = request.id?.takeIf { isValidUuid(it) } ?: UUID.randomUUID().toString()
        val scopedRequest = request.copy(
            id = remoteUuid,
            driverId = userId,
            ownerPhone = cleanPhone
        )
        if (cleanPhone.isNotBlank()) {
            offlineCache.saveCustomerPhone(userId, scopedRequest.ownerName, cleanPhone)
        }

        return try {
            val created = createAccountingRemote(token, userId, scopedRequest)
            if (created != null) {
                val phoneMap = offlineCache.getCustomerPhones(userId)
                val resolvedPhone = cleanPhone.ifBlank {
                    sanitizeDialablePhone(created.ownerPhone).ifBlank {
                        phoneMap[OfflineCacheStore.normalizeCustomerKey(scopedRequest.ownerName)].orEmpty()
                    }
                }
                val enriched = created.copy(
                    driverId = userId,
                    ownerPhone = resolvedPhone.ifBlank { null },
                    entryTime = created.entryTime?.takeIf { it.isNotBlank() } ?: scopedRequest.entryTime,
                    landShotok = created.landShotok ?: scopedRequest.legacyLandColumn
                )
                offlineCache.saveCachedAccounting(
                    userId,
                    (listOf(enriched) + offlineCache.getCachedAccounting(userId)).distinctBy { it.id }
                )
                RepoResult.Success(enriched)
            } else {
                RepoResult.Error("হিসাব সংরক্ষণ করা যায়নি।")
            }
        } catch (e: Exception) {
            if (isNetworkFailure(e)) {
                val localId = "local_$remoteUuid"
                val fallbackPhone = cleanPhone.ifBlank {
                    offlineCache.getCustomerPhones(userId)[OfflineCacheStore.normalizeCustomerKey(scopedRequest.ownerName)].orEmpty()
                }
                val localEntry = AccountingEntry(
                    id = localId,
                    driverId = userId,
                    driverName = scopedRequest.driverName,
                    driverCode = scopedRequest.driverCode,
                    ownerName = scopedRequest.ownerName,
                    ownerPhone = fallbackPhone.ifBlank { null },
                    landAmount = scopedRequest.landAmount,
                    landUnit = scopedRequest.landUnit,
                    landShotok = scopedRequest.legacyLandColumn,
                    bighaEquivalent = scopedRequest.bighaEquivalent,
                    ratePerBigha = scopedRequest.ratePerBigha,
                    totalAmount = scopedRequest.totalAmount,
                    paidAmount = scopedRequest.paidAmount,
                    dueAmount = scopedRequest.dueAmount,
                    paymentStatus = scopedRequest.paymentStatus,
                    paymentDate = scopedRequest.paymentDate,
                    entryTime = scopedRequest.entryTime,
                    note = scopedRequest.note,
                    createdAt = BengaliFormatters.nowIsoUtc()
                )
                offlineCache.saveCachedAccounting(
                    userId,
                    (listOf(localEntry) + offlineCache.getCachedAccounting(userId)).distinctBy { it.id }
                )
                offlineCache.enqueuePending(
                    userId,
                    PendingSyncItem(
                        queueId = UUID.randomUUID().toString(),
                        userId = userId,
                        type = PendingSyncType.CREATE_ACCOUNTING,
                        localRecordId = localId,
                        accountingRequest = scopedRequest
                    )
                )
                RepoResult.Success(localEntry, isOfflineSaved = true)
            } else {
                RepoResult.Error("হিসাব সংরক্ষণ করা যায়নি।")
            }
        }
    }

    suspend fun settleDuePayment(
        entry: AccountingEntry,
        additionalPayment: Double
    ): RepoResult<AccountingEntry> {
        val session = sessionStore.getSession()
        val token = session.accessToken
        val userId = session.userId
        if (token.isBlank() || userId.isBlank()) return RepoResult.Error("লগইন প্রয়োজন।")
        if (!entry.driverId.isNullOrBlank() && entry.driverId != userId) {
            return RepoResult.Error("এই হিসাবটি পরিবর্তন করার অনুমতি নেই।")
        }

        val newPaid = (entry.paidAmount + additionalPayment).coerceAtMost(entry.totalAmount)
        val newDue = (entry.totalAmount - newPaid).coerceAtLeast(0.0)
        val newStatus = if (newDue <= 0.0) "পরিশোধ" else "বাকি"
        val body = UpdateAccountingDueRequest(
            paidAmount = newPaid,
            dueAmount = newDue,
            paymentStatus = newStatus
        )

        if (entry.isPendingSync) {
            val updatedLocal = entry.copy(paidAmount = newPaid, dueAmount = newDue, paymentStatus = newStatus)
            offlineCache.saveCachedAccounting(
                userId,
                offlineCache.getCachedAccounting(userId).map { if (it.id == entry.id) updatedLocal else it }
            )
            offlineCache.enqueuePending(
                userId,
                PendingSyncItem(
                    queueId = UUID.randomUUID().toString(),
                    userId = userId,
                    type = PendingSyncType.SETTLE_DUE,
                    settleEntryId = entry.id,
                    settleRequest = body
                )
            )
            return RepoResult.Success(updatedLocal, isOfflineSaved = true)
        }

        return try {
            val resp = restApi.updateAccountingDue(
                apiKey = SupabaseConfig.anonKey,
                bearerToken = bearer(token),
                idFilter = "eq.${entry.id}",
                driverIdFilter = "eq.$userId",
                body = body
            )
            if (isTransientGatewayError(resp.code())) {
                throw IOException("Transient error ${resp.code()}")
            }
            val updated = resp.body()?.firstOrNull()
            if (resp.isSuccessful && updated != null) {
                offlineCache.saveCachedAccounting(
                    userId,
                    offlineCache.getCachedAccounting(userId).map { if (it.id == entry.id) updated else it }
                )
                RepoResult.Success(updated)
            } else {
                RepoResult.Error(SupabaseClientFactory.parseBengaliError(resp))
            }
        } catch (e: Exception) {
            if (isNetworkFailure(e)) {
                val updatedLocal = entry.copy(paidAmount = newPaid, dueAmount = newDue, paymentStatus = newStatus)
                offlineCache.saveCachedAccounting(
                    userId,
                    offlineCache.getCachedAccounting(userId).map { if (it.id == entry.id) updatedLocal else it }
                )
                offlineCache.enqueuePending(
                    userId,
                    PendingSyncItem(
                        queueId = UUID.randomUUID().toString(),
                        userId = userId,
                        type = PendingSyncType.SETTLE_DUE,
                        settleEntryId = entry.id,
                        settleRequest = body
                    )
                )
                RepoResult.Success(updatedLocal, isOfflineSaved = true)
            } else {
                RepoResult.Error("বাকি টাকা আপডেট করা যায়নি।")
            }
        }
    }

    suspend fun updateAccountingEntry(
        entry: AccountingEntry,
        request: UpdateAccountingEntryRequest
    ): RepoResult<AccountingEntry> {
        val session = sessionStore.getSession()
        val token = session.accessToken
        val userId = session.userId
        if (token.isBlank() || userId.isBlank()) return RepoResult.Error("লগইন প্রয়োজন।")
        if (!entry.driverId.isNullOrBlank() && entry.driverId != userId) {
            return RepoResult.Error("এই হিসাবটি সম্পাদনা করার অনুমতি নেই।")
        }

        val cleanPhone = sanitizeDialablePhone(request.ownerPhone)
        val sanitizedReq = request.copy(ownerPhone = cleanPhone)
        offlineCache.setCustomerPhoneExplicit(userId, sanitizedReq.ownerName, cleanPhone)

        val updatedLocal = entry.copy(
            ownerName = sanitizedReq.ownerName,
            ownerPhone = cleanPhone.ifBlank { null },
            landAmount = sanitizedReq.landAmount,
            landUnit = sanitizedReq.landUnit,
            landShotok = sanitizedReq.legacyLandColumn,
            bighaEquivalent = sanitizedReq.bighaEquivalent,
            ratePerBigha = sanitizedReq.ratePerBigha,
            totalAmount = sanitizedReq.totalAmount,
            paidAmount = sanitizedReq.paidAmount,
            dueAmount = sanitizedReq.dueAmount,
            paymentStatus = sanitizedReq.paymentStatus,
            paymentDate = sanitizedReq.paymentDate,
            note = sanitizedReq.note
        )

        if (entry.isPendingSync) {
            offlineCache.saveCachedAccounting(
                userId,
                offlineCache.getCachedAccounting(userId).map { if (it.id == entry.id) updatedLocal else it }
            )
            val updatedQueue = offlineCache.getPendingQueue(userId).map { item ->
                if (item.type == PendingSyncType.CREATE_ACCOUNTING && item.localRecordId == entry.id && item.accountingRequest != null) {
                    item.copy(
                        accountingRequest = item.accountingRequest.copy(
                            ownerName = sanitizedReq.ownerName,
                            ownerPhone = cleanPhone,
                            landAmount = sanitizedReq.landAmount,
                            landUnit = sanitizedReq.landUnit,
                            legacyLandColumn = sanitizedReq.legacyLandColumn,
                            bighaEquivalent = sanitizedReq.bighaEquivalent,
                            ratePerBigha = sanitizedReq.ratePerBigha,
                            totalAmount = sanitizedReq.totalAmount,
                            paidAmount = sanitizedReq.paidAmount,
                            dueAmount = sanitizedReq.dueAmount,
                            paymentStatus = sanitizedReq.paymentStatus,
                            paymentDate = sanitizedReq.paymentDate,
                            note = sanitizedReq.note
                        )
                    )
                } else item
            }
            offlineCache.savePendingQueue(userId, updatedQueue)
            return RepoResult.Success(updatedLocal, isOfflineSaved = true)
        }

        return try {
            val updated = updateAccountingRemote(token, userId, entry.id, sanitizedReq)
            if (updated != null) {
                val merged = updated.copy(
                    ownerPhone = cleanPhone.ifBlank { sanitizeDialablePhone(updated.ownerPhone) }.ifBlank { null },
                    entryTime = updated.entryTime?.takeIf { it.isNotBlank() } ?: entry.entryTime,
                    landShotok = updated.landShotok ?: sanitizedReq.legacyLandColumn
                )
                offlineCache.saveCachedAccounting(
                    userId,
                    offlineCache.getCachedAccounting(userId).map { if (it.id == entry.id) merged else it }
                )
                RepoResult.Success(merged)
            } else {
                RepoResult.Error("হিসাব আপডেট করা যায়নি।")
            }
        } catch (e: Exception) {
            if (isNetworkFailure(e)) {
                offlineCache.saveCachedAccounting(
                    userId,
                    offlineCache.getCachedAccounting(userId).map { if (it.id == entry.id) updatedLocal else it }
                )
                offlineCache.enqueuePending(
                    userId,
                    PendingSyncItem(
                        queueId = UUID.randomUUID().toString(),
                        userId = userId,
                        type = PendingSyncType.UPDATE_ACCOUNTING,
                        targetEntryId = entry.id,
                        updateAccountingRequest = sanitizedReq
                    )
                )
                RepoResult.Success(updatedLocal, isOfflineSaved = true)
            } else {
                RepoResult.Error("হিসাব আপডেট করা যায়নি।")
            }
        }
    }

    suspend fun deleteAccountingEntry(entry: AccountingEntry): RepoResult<Unit> {
        val session = sessionStore.getSession()
        val token = session.accessToken
        val userId = session.userId
        if (token.isBlank() || userId.isBlank()) return RepoResult.Error("লগইন প্রয়োজন।")
        if (!entry.driverId.isNullOrBlank() && entry.driverId != userId) {
            return RepoResult.Error("এই হিসাবটি মুছে ফেলার অনুমতি নেই।")
        }

        offlineCache.saveCachedAccounting(
            userId,
            offlineCache.getCachedAccounting(userId).filterNot { it.id == entry.id }
        )

        if (entry.isPendingSync) {
            offlineCache.removePendingForLocalRecord(userId, entry.id)
            return RepoResult.Success(Unit, isOfflineSaved = true)
        }

        return try {
            val resp = restApi.deleteAccountingEntry(
                apiKey = SupabaseConfig.anonKey,
                bearerToken = bearer(token),
                idFilter = "eq.${entry.id}",
                driverIdFilter = "eq.$userId"
            )
            if (isTransientGatewayError(resp.code())) {
                throw IOException("Transient error ${resp.code()}")
            }
            if (resp.isSuccessful || resp.code() == 404) {
                RepoResult.Success(Unit)
            } else {
                RepoResult.Error(SupabaseClientFactory.parseBengaliError(resp))
            }
        } catch (e: Exception) {
            if (isNetworkFailure(e)) {
                offlineCache.enqueuePending(
                    userId,
                    PendingSyncItem(
                        queueId = UUID.randomUUID().toString(),
                        userId = userId,
                        type = PendingSyncType.DELETE_ACCOUNTING,
                        targetEntryId = entry.id
                    )
                )
                RepoResult.Success(Unit, isOfflineSaved = true)
            } else {
                RepoResult.Error("হিসাব মুছে ফেলা যায়নি।")
            }
        }
    }

    suspend fun deleteFuelEntry(fuel: FuelEntry): RepoResult<Unit> {
        val session = sessionStore.getSession()
        val token = session.accessToken
        val userId = session.userId
        if (token.isBlank() || userId.isBlank()) return RepoResult.Error("লগইন প্রয়োজন।")
        if (!fuel.driverId.isNullOrBlank() && fuel.driverId != userId) {
            return RepoResult.Error("এই তথ্য মুছে ফেলার অনুমতি নেই।")
        }

        offlineCache.saveCachedFuel(
            userId,
            offlineCache.getCachedFuel(userId).filterNot { it.id == fuel.id }
        )

        if (fuel.isPendingSync) {
            offlineCache.removePendingForLocalRecord(userId, fuel.id)
            return RepoResult.Success(Unit, isOfflineSaved = true)
        }

        return try {
            val resp = restApi.deleteFuelEntry(
                apiKey = SupabaseConfig.anonKey,
                bearerToken = bearer(token),
                idFilter = "eq.${fuel.id}",
                driverIdFilter = "eq.$userId"
            )
            if (isTransientGatewayError(resp.code())) {
                throw IOException("Transient error ${resp.code()}")
            }
            if (resp.isSuccessful || resp.code() == 404) {
                RepoResult.Success(Unit)
            } else {
                RepoResult.Error(SupabaseClientFactory.parseBengaliError(resp))
            }
        } catch (e: Exception) {
            if (isNetworkFailure(e)) {
                offlineCache.enqueuePending(
                    userId,
                    PendingSyncItem(
                        queueId = UUID.randomUUID().toString(),
                        userId = userId,
                        type = PendingSyncType.DELETE_FUEL,
                        targetEntryId = fuel.id
                    )
                )
                RepoResult.Success(Unit, isOfflineSaved = true)
            } else {
                RepoResult.Error("তেলের হিসাব মুছে ফেলা যায়নি।")
            }
        }
    }

    suspend fun getFuelEntries(): RepoResult<List<FuelEntry>> {
        val session = sessionStore.getSession()
        val token = session.accessToken
        val userId = session.userId
        if (token.isBlank() || userId.isBlank()) return RepoResult.Error("লগইন প্রয়োজন।")
        return try {
            val resp = restApi.getFuelEntries(
                apiKey = SupabaseConfig.anonKey,
                bearerToken = bearer(token),
                driverIdFilter = "eq.$userId"
            )
            if (resp.isSuccessful) {
                val remote = resp.body().orEmpty().filter { it.driverId.isNullOrBlank() || it.driverId == userId }
                val deletedIds = offlineCache.getPendingQueue(userId)
                    .filter { it.type == PendingSyncType.DELETE_FUEL && !it.targetEntryId.isNullOrBlank() }
                    .mapNotNull { it.targetEntryId }
                    .toSet()
                val pendingLocal = offlineCache.getCachedFuel(userId).filter { it.isPendingSync }
                val merged = (pendingLocal + remote.filterNot { deletedIds.contains(it.id) })
                    .distinctBy { it.id }
                offlineCache.saveCachedFuel(userId, merged)
                RepoResult.Success(merged)
            } else {
                RepoResult.Error(SupabaseClientFactory.parseBengaliError(resp))
            }
        } catch (e: Exception) {
            val cached = offlineCache.getCachedFuel(userId)
            if (isNetworkFailure(e)) {
                RepoResult.Success(cached, isOfflineSaved = true)
            } else {
                RepoResult.Error("তেলের হিসাব লোড করা যায়নি।")
            }
        }
    }

    suspend fun createFuelEntry(request: CreateFuelRequest): RepoResult<FuelEntry> {
        val session = sessionStore.getSession()
        val token = session.accessToken
        val userId = session.userId
        if (token.isBlank() || userId.isBlank()) return RepoResult.Error("লগইন প্রয়োজন।")

        val remoteUuid = request.id?.takeIf { isValidUuid(it) } ?: UUID.randomUUID().toString()
        val scopedRequest = request.copy(id = remoteUuid, driverId = userId)

        return try {
            val created = createFuelRemote(token, userId, scopedRequest)
            if (created != null) {
                val enriched = created.copy(
                    driverId = userId,
                    entryTime = created.entryTime?.takeIf { it.isNotBlank() } ?: scopedRequest.entryTime
                )
                offlineCache.saveCachedFuel(
                    userId,
                    (listOf(enriched) + offlineCache.getCachedFuel(userId)).distinctBy { it.id }
                )
                RepoResult.Success(enriched)
            } else {
                RepoResult.Error("তেলের হিসাব সংরক্ষণ করা যায়নি।")
            }
        } catch (e: Exception) {
            if (isNetworkFailure(e)) {
                val localId = "local_$remoteUuid"
                val localEntry = FuelEntry(
                    id = localId,
                    driverId = userId,
                    driverName = scopedRequest.driverName,
                    liters = scopedRequest.liters,
                    costAmount = scopedRequest.costAmount,
                    entryDate = scopedRequest.entryDate,
                    entryTime = scopedRequest.entryTime,
                    note = scopedRequest.note,
                    createdAt = BengaliFormatters.nowIsoUtc()
                )
                offlineCache.saveCachedFuel(
                    userId,
                    (listOf(localEntry) + offlineCache.getCachedFuel(userId)).distinctBy { it.id }
                )
                offlineCache.enqueuePending(
                    userId,
                    PendingSyncItem(
                        queueId = UUID.randomUUID().toString(),
                        userId = userId,
                        type = PendingSyncType.CREATE_FUEL,
                        localRecordId = localId,
                        fuelRequest = scopedRequest
                    )
                )
                RepoResult.Success(localEntry, isOfflineSaved = true)
            } else {
                RepoResult.Error("তেলের হিসাব সংরক্ষণ করা যায়নি।")
            }
        }
    }

    suspend fun getLandMeasurements(): RepoResult<List<LandMeasurement>> {
        val session = sessionStore.getSession()
        val token = session.accessToken
        val userId = session.userId
        if (token.isBlank() || userId.isBlank()) return RepoResult.Error("লগইন প্রয়োজন।")
        return try {
            val resp = restApi.getLandMeasurements(
                apiKey = SupabaseConfig.anonKey,
                bearerToken = bearer(token),
                driverIdFilter = "eq.$userId"
            )
            if (resp.isSuccessful) {
                val remote = resp.body().orEmpty().filter { it.driverId.isNullOrBlank() || it.driverId == userId }
                val deletedIds = offlineCache.getPendingQueue(userId)
                    .filter { it.type == PendingSyncType.DELETE_LAND_MEASUREMENT && !it.targetEntryId.isNullOrBlank() }
                    .mapNotNull { it.targetEntryId }
                    .toSet()
                val pendingLocal = offlineCache.getCachedMeasurements(userId).filter { it.isPendingSync }
                val merged = (pendingLocal + remote.filterNot { deletedIds.contains(it.id) })
                    .distinctBy { it.id }
                offlineCache.saveCachedMeasurements(userId, merged)
                RepoResult.Success(merged)
            } else {
                val cached = offlineCache.getCachedMeasurements(userId)
                RepoResult.Success(cached)
            }
        } catch (_: Exception) {
            RepoResult.Success(offlineCache.getCachedMeasurements(userId), isOfflineSaved = true)
        }
    }

    suspend fun createLandMeasurement(request: CreateLandMeasurementRequest): RepoResult<LandMeasurement> {
        val session = sessionStore.getSession()
        val token = session.accessToken
        val userId = session.userId
        if (token.isBlank() || userId.isBlank()) return RepoResult.Error("লগইন প্রয়োজন।")

        val remoteUuid = request.id?.takeIf { isValidUuid(it) } ?: UUID.randomUUID().toString()
        val scopedRequest = request.copy(id = remoteUuid, driverId = userId)

        val saveLocalAndEnqueue = {
            val localId = "local_$remoteUuid"
            val localItem = LandMeasurement(
                id = localId,
                driverId = userId,
                driverName = scopedRequest.driverName,
                driverCode = scopedRequest.driverCode,
                rawMeasuredAmount = scopedRequest.rawMeasuredAmount,
                areaSqMeters = scopedRequest.areaSqMeters,
                perimeterMeters = scopedRequest.perimeterMeters,
                pointCount = scopedRequest.pointCount,
                boundaryPoints = scopedRequest.boundaryPoints,
                startedAt = scopedRequest.startedAt,
                endedAt = scopedRequest.endedAt,
                measuredDate = scopedRequest.measuredDate,
                note = scopedRequest.note,
                createdAt = BengaliFormatters.nowIsoUtc()
            )
            offlineCache.saveCachedMeasurements(
                userId,
                (listOf(localItem) + offlineCache.getCachedMeasurements(userId)).distinctBy { it.id }
            )
            offlineCache.enqueuePending(
                userId,
                PendingSyncItem(
                    queueId = UUID.randomUUID().toString(),
                    userId = userId,
                    type = PendingSyncType.CREATE_LAND_MEASUREMENT,
                    localRecordId = localId,
                    measurementRequest = scopedRequest
                )
            )
            localItem
        }

        return try {
            val created = createLandMeasurementRemote(token, userId, scopedRequest)
            if (created != null) {
                val enriched = created.copy(driverId = userId)
                offlineCache.saveCachedMeasurements(
                    userId,
                    (listOf(enriched) + offlineCache.getCachedMeasurements(userId)).distinctBy { it.id }
                )
                RepoResult.Success(enriched)
            } else {
                // Check if table is unavailable; fallback cleanly if needed
                val checkResp = restApi.createLandMeasurement(
                    apiKey = SupabaseConfig.anonKey,
                    bearerToken = bearer(token),
                    body = scopedRequest
                )
                val rawErr = SupabaseClientFactory.readRawError(checkResp)
                if (checkResp.code() == 404 || rawErr.contains("PGRST205") || rawErr.contains("land_measurements")) {
                    RepoResult.Success(saveLocalAndEnqueue(), isOfflineSaved = true)
                } else {
                    RepoResult.Error(SupabaseClientFactory.parseBengaliError(checkResp.code(), rawErr))
                }
            }
        } catch (e: Exception) {
            if (isNetworkFailure(e)) {
                RepoResult.Success(saveLocalAndEnqueue(), isOfflineSaved = true)
            } else {
                RepoResult.Error("জমির পরিমাপ সংরক্ষণ করা যায়নি।")
            }
        }
    }

    suspend fun deleteLandMeasurement(measurement: LandMeasurement): RepoResult<Unit> {
        val session = sessionStore.getSession()
        val token = session.accessToken
        val userId = session.userId
        if (token.isBlank() || userId.isBlank()) return RepoResult.Error("লগইন প্রয়োজন।")
        if (!measurement.driverId.isNullOrBlank() && measurement.driverId != userId) {
            return RepoResult.Error("এই পরিমাপ মুছে ফেলার অনুমতি নেই।")
        }

        offlineCache.saveCachedMeasurements(
            userId,
            offlineCache.getCachedMeasurements(userId).filterNot { it.id == measurement.id }
        )

        if (measurement.isPendingSync) {
            offlineCache.removePendingForLocalRecord(userId, measurement.id)
            return RepoResult.Success(Unit, isOfflineSaved = true)
        }

        return try {
            val resp = restApi.deleteLandMeasurement(
                apiKey = SupabaseConfig.anonKey,
                bearerToken = bearer(token),
                idFilter = "eq.${measurement.id}",
                driverIdFilter = "eq.$userId"
            )
            if (isTransientGatewayError(resp.code())) {
                throw IOException("Transient error ${resp.code()}")
            }
            if (resp.isSuccessful || resp.code() == 404) {
                RepoResult.Success(Unit)
            } else {
                RepoResult.Error(SupabaseClientFactory.parseBengaliError(resp))
            }
        } catch (e: Exception) {
            if (isNetworkFailure(e)) {
                offlineCache.enqueuePending(
                    userId,
                    PendingSyncItem(
                        queueId = UUID.randomUUID().toString(),
                        userId = userId,
                        type = PendingSyncType.DELETE_LAND_MEASUREMENT,
                        targetEntryId = measurement.id
                    )
                )
                RepoResult.Success(Unit, isOfflineSaved = true)
            } else {
                RepoResult.Error("জমির পরিমাপ মুছে ফেলা যায়নি।")
            }
        }
    }

    suspend fun getDeveloperProfile(): DeveloperProfile {
        if (!SupabaseConfig.isConfigured) return offlineCache.getCachedDeveloperProfile()
        return try {
            val token = sessionStore.getSession().accessToken
            val authHeader = when {
                token.isNotBlank() -> bearer(token)
                SupabaseConfig.anonKey.startsWith("eyJ") -> bearer(SupabaseConfig.anonKey)
                else -> null
            }
            val resp = restApi.getDeveloperProfile(SupabaseConfig.anonKey, authHeader)
            val remote = if (resp.isSuccessful) resp.body()?.firstOrNull() else null
            if (remote != null) {
                val normalized = if (remote.fullName.isBlank() || remote.fullName.contains("Saurav", ignoreCase = true)) {
                    remote.copy(fullName = "Sourov Khan")
                } else remote
                offlineCache.saveCachedDeveloperProfile(normalized)
                normalized
            } else {
                offlineCache.getCachedDeveloperProfile()
            }
        } catch (_: Exception) {
            offlineCache.getCachedDeveloperProfile()
        }
    }

    suspend fun uploadDeveloperPhoto(context: Context, imageUri: Uri): RepoResult<DeveloperProfile> {
        val token = sessionStore.getSession().accessToken
        if (token.isBlank()) return RepoResult.Error("অ্যাডমিন লগইন প্রয়োজন।")
        if (!SupabaseConfig.isConfigured) return RepoResult.Error("সুপাবেজ সংযোগ করা নেই।")

        return try {
            val jpegBytes = withContext(Dispatchers.IO) {
                compressUriToJpeg(context, imageUri)
            } ?: return RepoResult.Error("ছবি প্রসেস করা যায়নি। অনুগ্রহ করে অন্য একটি ছবি নির্বাচন করুন।")

            val fileName = "developer_photo_${System.currentTimeMillis()}.jpg"
            val body = jpegBytes.toRequestBody("image/jpeg".toMediaType())

            val uploadResp = restApi.uploadDeveloperAsset(
                apiKey = SupabaseConfig.anonKey,
                bearerToken = bearer(token),
                fileName = fileName,
                body = body
            )
            if (!uploadResp.isSuccessful) {
                return RepoResult.Error(SupabaseClientFactory.parseBengaliError(uploadResp))
            }

            val publicPhotoUrl = "${SupabaseConfig.url}/storage/v1/object/public/developer-assets/$fileName"
            val upsertResp = restApi.upsertDeveloperProfile(
                apiKey = SupabaseConfig.anonKey,
                bearerToken = bearer(token),
                body = UpsertDeveloperProfileRequest(
                    photoUrl = publicPhotoUrl,
                    updatedAt = BengaliFormatters.nowIsoUtc()
                )
            )
            val updated = upsertResp.body()?.firstOrNull()
            if (upsertResp.isSuccessful && updated != null) {
                offlineCache.saveCachedDeveloperProfile(updated)
                RepoResult.Success(updated)
            } else {
                RepoResult.Error(SupabaseClientFactory.parseBengaliError(upsertResp))
            }
        } catch (_: Exception) {
            RepoResult.Error("ডেভেলপারের ছবি আপলোড করা যায়নি।")
        }
    }

    private fun compressUriToJpeg(context: Context, uri: Uri): ByteArray? {
        val inputStream = context.contentResolver.openInputStream(uri) ?: return null
        val original = inputStream.use { BitmapFactory.decodeStream(it) } ?: return null
        val maxDim = 900
        val width = original.width
        val height = original.height
        val scaled = if (width > maxDim || height > maxDim) {
            val ratio = maxDim.toFloat() / maxOf(width, height).toFloat()
            Bitmap.createScaledBitmap(
                original,
                (width * ratio).toInt().coerceAtLeast(1),
                (height * ratio).toInt().coerceAtLeast(1),
                true
            )
        } else {
            original
        }
        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 85, out)
        if (scaled !== original) original.recycle()
        return out.toByteArray()
    }

    suspend fun getTractorLocations(): RepoResult<List<TractorLocation>> {
        val session = sessionStore.getSession()
        val token = session.accessToken
        val userId = session.userId
        if (token.isBlank() || userId.isBlank()) return RepoResult.Error("লগইন প্রয়োজন।")
        return try {
            val resp = restApi.getTractorLocations(
                apiKey = SupabaseConfig.anonKey,
                bearerToken = bearer(token),
                driverIdFilter = "eq.$userId"
            )
            if (resp.isSuccessful) {
                val items = resp.body().orEmpty().filter { it.driverId.isNullOrBlank() || it.driverId == userId }
                offlineCache.saveCachedLocations(userId, items)
                RepoResult.Success(items)
            } else {
                RepoResult.Error(SupabaseClientFactory.parseBengaliError(resp))
            }
        } catch (e: Exception) {
            val cached = offlineCache.getCachedLocations(userId)
            if (isNetworkFailure(e)) {
                RepoResult.Success(cached, isOfflineSaved = true)
            } else {
                RepoResult.Error("ট্রাক্টরের অবস্থান লোড করা যায়নি।")
            }
        }
    }

    suspend fun updateMyTractorLocation(
        profile: UserProfile,
        latitude: Double,
        longitude: Double,
        placeLabel: String
    ): RepoResult<TractorLocation> {
        val session = sessionStore.getSession()
        val token = session.accessToken
        val userId = session.userId
        if (token.isBlank() || userId.isBlank()) return RepoResult.Error("লগইন প্রয়োজন।")

        val req = UpsertLocationRequest(
            driverId = userId,
            driverName = profile.fullName,
            driverCode = profile.driverCode ?: "TR-01",
            latitude = latitude,
            longitude = longitude,
            placeLabel = placeLabel,
            isActive = true,
            updatedAt = BengaliFormatters.nowIsoUtc()
        )
        return try {
            val resp = restApi.upsertTractorLocation(
                apiKey = SupabaseConfig.anonKey,
                bearerToken = bearer(token),
                body = req
            )
            if (isTransientGatewayError(resp.code())) {
                throw IOException("Transient error ${resp.code()}")
            }
            val updated = resp.body()?.firstOrNull()
            if (resp.isSuccessful && updated != null) {
                offlineCache.saveCachedLocations(userId, listOf(updated))
                RepoResult.Success(updated)
            } else {
                RepoResult.Error(SupabaseClientFactory.parseBengaliError(resp))
            }
        } catch (e: Exception) {
            if (isNetworkFailure(e)) {
                val localLoc = TractorLocation(
                    id = "local_$userId",
                    driverId = userId,
                    driverName = profile.fullName,
                    driverCode = profile.driverCode ?: "TR-01",
                    latitude = latitude,
                    longitude = longitude,
                    placeLabel = placeLabel,
                    isActive = true,
                    updatedAt = req.updatedAt
                )
                offlineCache.saveCachedLocations(userId, listOf(localLoc))
                // Replace any older location upsert in the queue instead of piling duplicates
                val remaining = offlineCache.getPendingQueue(userId)
                    .filterNot { it.type == PendingSyncType.UPSERT_LOCATION }
                offlineCache.savePendingQueue(
                    userId,
                    remaining + PendingSyncItem(
                        queueId = UUID.randomUUID().toString(),
                        userId = userId,
                        type = PendingSyncType.UPSERT_LOCATION,
                        locationRequest = req
                    )
                )
                RepoResult.Success(localLoc, isOfflineSaved = true)
            } else {
                RepoResult.Error("লোকেশন আপডেট করা যায়নি।")
            }
        }
    }

    suspend fun updateProfilePreferences(
        userId: String,
        driverCode: String? = null,
        isOnline: Boolean? = null
    ): RepoResult<UserProfile> {
        val token = sessionStore.getSession().accessToken
        if (token.isBlank()) return RepoResult.Error("লগইন প্রয়োজন।")
        return try {
            val resp = restApi.updateProfile(
                apiKey = SupabaseConfig.anonKey,
                bearerToken = bearer(token),
                idFilter = "eq.$userId",
                body = UpdateProfileRequest(driverCode = driverCode, isOnline = isOnline)
            )
            val updated = resp.body()?.firstOrNull()
            if (resp.isSuccessful && updated != null) {
                val existingSub = offlineCache.getCachedUserProfile(userId)?.subscription
                val merged = updated.copy(subscription = existingSub)
                offlineCache.saveCachedUserProfile(userId, merged)
                RepoResult.Success(merged)
            } else {
                RepoResult.Error(SupabaseClientFactory.parseBengaliError(resp))
            }
        } catch (_: Exception) {
            RepoResult.Error("প্রোফাইল আপডেট করা যায়নি।")
        }
    }

    // --- Admin Panel Operations ---

    suspend fun getManageableAccounts(): RepoResult<List<UserProfile>> {
        val token = sessionStore.getSession().accessToken
        if (token.isBlank()) return RepoResult.Error("অ্যাডমিন লগইন প্রয়োজন।")
        return try {
            val resp = restApi.getAllManageableProfiles(SupabaseConfig.anonKey, bearer(token))
            if (!resp.isSuccessful) {
                return RepoResult.Error(SupabaseClientFactory.parseBengaliError(resp))
            }
            val profiles = resp.body().orEmpty()

            // Sync DB stored status against real current server time and fetch all user subscriptions
            runCatching {
                restApi.syncExpiredSubscriptionsRpc(SupabaseConfig.anonKey, bearer(token))
            }

            val subsResp = runCatching {
                restApi.getAllSubscriptions(SupabaseConfig.anonKey, bearer(token))
            }.getOrNull()

            if (subsResp == null || !subsResp.isSuccessful) {
                val rawSubErr = subsResp?.let { SupabaseClientFactory.readRawError(it) }.orEmpty()
                if (subsResp != null && (subsResp.code() == 404 || rawSubErr.contains("PGRST205") || rawSubErr.contains("user_subscriptions"))) {
                    // Subscription table not migrated yet — still derive dates read-only from created_at so admin UI stays functional
                    return RepoResult.Success(profiles)
                }
                return RepoResult.Success(profiles)
            }

            val subMap = subsResp.body().orEmpty().associateBy { it.userId }.toMutableMap()
            val nowMillis = System.currentTimeMillis()
            val nowIso = SubscriptionCalculator.formatIsoUtc(nowMillis)

            val enrichedProfiles = profiles.map { profile ->
                var sub = subMap[profile.id]
                if (sub == null) {
                    // Automatically persist real 1-year subscription row for any legacy profile missing a row
                    val defaultReq = SubscriptionCalculator.buildDefaultSubscriptionRequest(
                        userId = profile.id,
                        createdAtIso = profile.createdAt,
                        nowMillis = nowMillis
                    )
                    val createResp = runCatching {
                        restApi.upsertSubscription(
                            apiKey = SupabaseConfig.anonKey,
                            bearerToken = bearer(token),
                            body = defaultReq
                        )
                    }.getOrNull()
                    if (createResp != null && createResp.isSuccessful) {
                        sub = createResp.body()?.firstOrNull()
                    }
                } else {
                    val liveStatus = SubscriptionCalculator.evaluate(
                        profile.copy(subscription = sub),
                        nowMillis
                    ).status
                    if (sub.statusEnum != liveStatus) {
                        val patchResp = runCatching {
                            restApi.updateSubscriptionStatus(
                                apiKey = SupabaseConfig.anonKey,
                                bearerToken = bearer(token),
                                userIdFilter = "eq.${profile.id}",
                                body = UpdateSubscriptionStatusRequest(
                                    status = liveStatus.dbValue,
                                    updatedAt = nowIso
                                )
                            )
                        }.getOrNull()
                        if (patchResp != null && patchResp.isSuccessful) {
                            sub = patchResp.body()?.firstOrNull() ?: sub.copy(status = liveStatus.dbValue, updatedAt = nowIso)
                        }
                    }
                }
                profile.copy(subscription = sub)
            }

            RepoResult.Success(enrichedProfiles)
        } catch (_: Exception) {
            RepoResult.Error("অ্যাকাউন্ট তালিকা লোড করা যায়নি।")
        }
    }

    suspend fun renewUserSubscription(profile: UserProfile): RepoResult<UserProfile> {
        val token = sessionStore.getSession().accessToken
        if (token.isBlank()) return RepoResult.Error("অ্যাডমিন লগইন প্রয়োজন।")
        if (!SupabaseConfig.isConfigured) return RepoResult.Error("সুপাবেজ সংযোগ করা নেই।")

        return try {
            val rpcResp = restApi.renewUserSubscriptionRpc(
                apiKey = SupabaseConfig.anonKey,
                bearerToken = bearer(token),
                request = RenewUserSubscriptionRpcRequest(userId = profile.id)
            )
            if (rpcResp.isSuccessful) {
                val renewed = rpcResp.body()?.firstOrNull()
                if (renewed != null) {
                    val resolvedStatus = if (profile.statusEnum == AccountStatus.PENDING) {
                        AccountStatus.APPROVED.dbValue
                    } else {
                        profile.accountStatus
                    }
                    return RepoResult.Success(
                        profile.copy(
                            accountStatus = resolvedStatus,
                            subscription = renewed
                        )
                    )
                }
            }

            val rawErr = SupabaseClientFactory.readRawError(rpcResp)
            if (rpcResp.code() == 404 || rawErr.contains("PGRST202")) {
                // Fallback if RPC isn't created yet: write directly to user_subscriptions table with exact renewal date rules
                val req = SubscriptionCalculator.computeRenewalWindow(
                    existing = profile.subscription,
                    profileCreatedAtIso = profile.createdAt,
                    userId = profile.id
                )
                val upsertResp = restApi.upsertSubscription(
                    apiKey = SupabaseConfig.anonKey,
                    bearerToken = bearer(token),
                    body = req
                )
                if (upsertResp.isSuccessful) {
                    if (profile.statusEnum == AccountStatus.PENDING) {
                        runCatching {
                            restApi.updateAccountStatus(
                                apiKey = SupabaseConfig.anonKey,
                                bearerToken = bearer(token),
                                idFilter = "eq.${profile.id}",
                                body = UpdateAccountStatusRequest(accountStatus = AccountStatus.APPROVED.dbValue)
                            )
                        }
                    }
                    val saved = upsertResp.body()?.firstOrNull() ?: UserSubscription(
                        userId = req.userId,
                        packageName = req.packageName,
                        packageDurationDays = req.packageDurationDays,
                        startDate = req.startDate,
                        expiryDate = req.expiryDate,
                        status = req.status,
                        renewalDate = req.renewalDate,
                        updatedAt = req.updatedAt
                    )
                    val resolvedStatus = if (profile.statusEnum == AccountStatus.PENDING) {
                        AccountStatus.APPROVED.dbValue
                    } else {
                        profile.accountStatus
                    }
                    return RepoResult.Success(
                        profile.copy(
                            accountStatus = resolvedStatus,
                            subscription = saved
                        )
                    )
                }
                val upsertRaw = SupabaseClientFactory.readRawError(upsertResp)
                return if (upsertResp.code() == 404 || upsertRaw.contains("PGRST205") || upsertRaw.contains("user_subscriptions")) {
                    RepoResult.Error("রিনিউ সিস্টেম চালুর জন্য Supabase SQL Editor-এ আপডেটেড supabase_schema.sql চালান।")
                } else {
                    RepoResult.Error(SupabaseClientFactory.parseBengaliError(upsertResp.code(), upsertRaw))
                }
            }

            RepoResult.Error(SupabaseClientFactory.parseBengaliError(rpcResp.code(), rawErr))
        } catch (e: Exception) {
            RepoResult.Error(SupabaseClientFactory.formatNetworkOrExceptionError(e, "সাবস্ক্রিপশন রিনিউ"))
        }
    }

    suspend fun updateAccountStatus(
        userId: String,
        status: AccountStatus,
        startFreshIfPending: Boolean = false
    ): RepoResult<UserProfile> {
        val token = sessionStore.getSession().accessToken
        if (token.isBlank()) return RepoResult.Error("অ্যাডমিন লগইন প্রয়োজন।")
        return try {
            val resp = restApi.updateAccountStatus(
                apiKey = SupabaseConfig.anonKey,
                bearerToken = bearer(token),
                idFilter = "eq.$userId",
                body = UpdateAccountStatusRequest(accountStatus = status.dbValue)
            )
            val updated = resp.body()?.firstOrNull()
            if (resp.isSuccessful && updated != null) {
                val freshSub = if (status == AccountStatus.APPROVED) {
                    val nowMs = System.currentTimeMillis()
                    val fetched = runCatching {
                        restApi.getSubscriptionByUserId(
                            apiKey = SupabaseConfig.anonKey,
                            bearerToken = bearer(token),
                            userIdFilter = "eq.$userId"
                        )
                    }.getOrNull()?.body()?.firstOrNull()
                    val fetchedStartMs = SubscriptionCalculator.parseIsoMillis(fetched?.startDate) ?: 0L
                    val needsFreshActivation = fetched == null ||
                        (startFreshIfPending && fetched.renewalDate == null && (nowMs - fetchedStartMs) > 60_000L)
                    if (!needsFreshActivation) {
                        fetched
                    } else {
                        val defaultReq = SubscriptionCalculator.buildDefaultSubscriptionRequest(
                            userId = userId,
                            createdAtIso = SubscriptionCalculator.formatIsoUtc(nowMs),
                            nowMillis = nowMs
                        )
                        runCatching {
                            restApi.upsertSubscription(
                                apiKey = SupabaseConfig.anonKey,
                                bearerToken = bearer(token),
                                body = defaultReq
                            )
                        }.getOrNull()?.body()?.firstOrNull() ?: fetched
                    }
                } else {
                    null
                }
                RepoResult.Success(updated.copy(subscription = freshSub))
            } else {
                RepoResult.Error(SupabaseClientFactory.parseBengaliError(resp))
            }
        } catch (_: Exception) {
            RepoResult.Error("স্ট্যাটাস পরিবর্তন করা যায়নি।")
        }
    }

    suspend fun updateAdminCredentials(
        newEmail: String?,
        newPassword: String?
    ): RepoResult<UserProfile> {
        val stored = sessionStore.getSession()
        if (stored.accessToken.isBlank() || stored.userId.isBlank()) {
            return RepoResult.Error("অ্যাডমিন লগইন প্রয়োজন।")
        }
        val cleanEmail = newEmail?.trim()?.takeIf { it.isNotBlank() }?.let {
            normalizeAdminIdToEmail(it).takeIf { normalized -> normalized.isNotBlank() }
        }
        val cleanPassword = newPassword?.takeIf { it.isNotBlank() }

        return try {
            val rpcResp = restApi.updateAdminCredentialsRpc(
                apiKey = SupabaseConfig.anonKey,
                bearerToken = bearer(stored.accessToken),
                request = UpdateAdminCredentialsRpcRequest(
                    newEmail = cleanEmail,
                    newPassword = cleanPassword
                )
            )
            if (rpcResp.isSuccessful) {
                return fetchProfile(stored.userId, stored.accessToken)
            }
            val rawErr = SupabaseClientFactory.readRawError(rpcResp)
            if (rpcResp.code() != 404 && !rawErr.contains("PGRST202")) {
                return RepoResult.Error(SupabaseClientFactory.parseBengaliError(rpcResp.code(), rawErr))
            }

            val authResp = authApi.updateCurrentUser(
                apiKey = SupabaseConfig.anonKey,
                bearerToken = bearer(stored.accessToken),
                request = AuthUpdateUserRequest(
                    email = cleanEmail,
                    password = cleanPassword
                )
            )
            if (!authResp.isSuccessful) {
                return RepoResult.Error(SupabaseClientFactory.parseBengaliError(authResp))
            }
            fetchProfile(stored.userId, stored.accessToken)
        } catch (_: Exception) {
            RepoResult.Error("অ্যাডমিন তথ্য আপডেট করা যায়নি।")
        }
    }

    fun getCachedAllVerification(): Boolean = offlineCache.getCachedAllVerification()

    suspend fun getAllVerificationEnabled(): Boolean {
        if (!SupabaseConfig.isConfigured) return offlineCache.getCachedAllVerification()
        return try {
            val token = sessionStore.getSession().accessToken
            val authHeader = when {
                token.isNotBlank() -> bearer(token)
                SupabaseConfig.anonKey.startsWith("eyJ") -> bearer(SupabaseConfig.anonKey)
                else -> null
            }
            val resp = restApi.getAppSettings(SupabaseConfig.anonKey, authHeader)
            val remote = if (resp.isSuccessful) resp.body()?.firstOrNull() else null
            if (remote != null) {
                offlineCache.saveCachedAllVerification(remote.allVerificationEnabled)
                remote.allVerificationEnabled
            } else {
                offlineCache.getCachedAllVerification()
            }
        } catch (_: Exception) {
            offlineCache.getCachedAllVerification()
        }
    }

    suspend fun setAllVerificationEnabled(enabled: Boolean): RepoResult<Boolean> {
        val token = sessionStore.getSession().accessToken
        if (token.isBlank()) return RepoResult.Error("অ্যাডমিন লগইন প্রয়োজন।")
        if (!SupabaseConfig.isConfigured) return RepoResult.Error("সুপাবেজ সংযোগ করা নেই।")
        return try {
            val resp = restApi.upsertAppSettings(
                apiKey = SupabaseConfig.anonKey,
                bearerToken = bearer(token),
                body = com.example.data.model.UpsertAppSettingsRequest(
                    allVerificationEnabled = enabled,
                    updatedAt = BengaliFormatters.nowIsoUtc()
                )
            )
            if (resp.isSuccessful) {
                val value = resp.body()?.firstOrNull()?.allVerificationEnabled ?: enabled
                offlineCache.saveCachedAllVerification(value)
                RepoResult.Success(value)
            } else {
                val rawErr = SupabaseClientFactory.readRawError(resp)
                if (resp.code() == 404 || rawErr.contains("PGRST205") || rawErr.contains("app_settings")) {
                    RepoResult.Error("অল ভেরিফিকেশন সেটিং চালুর জন্য Supabase SQL Editor-এ নতুন supabase_schema.sql স্ক্রিপ্ট রান করুন।")
                } else {
                    RepoResult.Error(SupabaseClientFactory.parseBengaliError(resp.code(), rawErr))
                }
            }
        } catch (_: Exception) {
            RepoResult.Error("ভেরিফিকেশন সেটিং পরিবর্তন করা যায়নি।")
        }
    }

    suspend fun getSavedRatePerBigha(userId: String): Double = sessionStore.getRatePerBigha(userId)

    suspend fun saveRatePerBigha(userId: String, rate: Double) = sessionStore.saveRatePerBigha(userId, rate)
}
