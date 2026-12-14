package com.example

import com.example.data.remote.ResilientSupabaseDns
import com.example.data.remote.SupabaseClientFactory
import com.example.data.repository.TractorRepository
import com.squareup.moshi.JsonDataException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLHandshakeException

class AuthNormalizationAndErrorTest {

    @Test
    fun phoneNormalizationHandlesBanglaDigitsSpacesAndPrefixes() {
        assertEquals("+8801712345678", TractorRepository.normalizePhoneForSupabaseStatic("01712345678"))
        assertEquals("+8801712345678", TractorRepository.normalizePhoneForSupabaseStatic("০১৭১২৩৪৫৬৭৮"))
        assertEquals("+8801712345678", TractorRepository.normalizePhoneForSupabaseStatic("01712-345 678"))
        assertEquals("+8801712345678", TractorRepository.normalizePhoneForSupabaseStatic("+8801712345678"))
        assertEquals("+8801712345678", TractorRepository.normalizePhoneForSupabaseStatic("8801712345678"))
        assertEquals("+8801712345678", TractorRepository.normalizePhoneForSupabaseStatic("008801712345678"))
        assertEquals("+8801712345678", TractorRepository.normalizePhoneForSupabaseStatic("1712345678"))
    }

    @Test
    fun internalEmailUsesAsciiDigitsOnly() {
        assertEquals(
            "tb.8801712345678@tractorbondhu.com",
            TractorRepository.phoneToInternalEmailStatic("০১৭১২-৩৪৫৬৭৮")
        )
        assertEquals(
            "driver@example.com",
            TractorRepository.phoneToInternalEmailStatic("  Driver@Example.com ")
        )
    }

    @Test
    fun nonNetworkExceptionsNeverFalselyBlameInternetConnection() {
        val jsonMsg = SupabaseClientFactory.formatNetworkOrExceptionError(
            JsonDataException("Expected non-null full_name"),
            "লগইন"
        )
        assertFalse(jsonMsg.contains("ইন্টারনেট"))
        assertTrue(jsonMsg.contains("তথ্য পড়তে সমস্যা"))

        val stateMsg = SupabaseClientFactory.formatNetworkOrExceptionError(
            IllegalStateException("Unexpected state"),
            "লগইন"
        )
        assertFalse(stateMsg.contains("ইন্টারনেট"))
        assertTrue(stateMsg.contains("Unexpected state"))
    }

    @Test
    fun networkExceptionsProvideSpecificDiagnostics() {
        val timeoutMsg = SupabaseClientFactory.formatNetworkOrExceptionError(
            SocketTimeoutException("timeout"),
            "লগইন"
        )
        assertTrue(timeoutMsg.contains("বেশি সময়"))

        val sslMsg = SupabaseClientFactory.formatNetworkOrExceptionError(
            SSLHandshakeException("cert error"),
            "লগইন"
        )
        assertTrue(sslMsg.contains("SSL"))

        val nxDomainMsg = SupabaseClientFactory.formatNetworkOrExceptionError(
            com.example.data.remote.InvalidSupabaseHostException("biavjmlkcfvyzoudfzmu.supabase.co"),
            "লগইন"
        )
        assertTrue(nxDomainMsg.contains("NXDOMAIN"))
        assertTrue(nxDomainMsg.contains("SUPABASE_URL"))

        val hostMsg = SupabaseClientFactory.formatNetworkOrExceptionError(
            UnknownHostException("host"),
            "লগইন"
        )
        assertTrue(hostMsg.contains("ঠিকানা"))
    }

    @Test
    fun resilientDnsPrioritizesIpv4BeforeIpv6() {
        val v6 = InetAddress.getByAddress("host", ByteArray(16) { if (it == 15) 1 else 0 })
        val v4 = InetAddress.getByAddress("host", byteArrayOf(104, 18, 1, 1))
        assertTrue(v6 is Inet6Address)
        assertTrue(v4 is Inet4Address)

        val ordered = ResilientSupabaseDns.prioritizeIpv4(listOf(v6, v4))
        assertEquals(2, ordered.size)
        assertTrue(ordered[0] is Inet4Address)
        assertTrue(ordered[1] is Inet6Address)
    }
}
