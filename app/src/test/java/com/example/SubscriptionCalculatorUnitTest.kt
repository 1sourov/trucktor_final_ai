package com.example

import com.example.data.model.SubscriptionStatus
import com.example.data.model.UserProfile
import com.example.data.model.UserSubscription
import com.example.utils.SubscriptionCalculator
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SubscriptionCalculatorUnitTest {

    private val moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    @Test
    fun defaultOneYearPackageCalculatesExactNextYearExpiry() {
        val startIso = "2026-11-28T06:00:00Z"
        val startMillis = SubscriptionCalculator.parseIsoMillis(startIso)!!
        val req = SubscriptionCalculator.buildDefaultSubscriptionRequest(
            userId = "user-1",
            createdAtIso = startIso,
            nowMillis = startMillis
        )

        assertEquals("2026-11-28T06:00:00Z", req.startDate)
        assertEquals("2027-11-28T06:00:00Z", req.expiryDate)
        assertEquals(SubscriptionStatus.ACTIVE.dbValue, req.status)
    }

    @Test
    fun evaluateReflectsActiveExpiringSoonAndExpiredStatesWithRealProgress() {
        val startIso = "2026-11-28T00:00:00Z"
        val expiryIso = "2027-11-28T00:00:00Z"
        val profile = UserProfile(
            id = "u-1",
            fullName = "করিম ড্রাইভার",
            phone = "01711111111",
            accountStatus = "approved",
            createdAt = startIso,
            subscription = UserSubscription(
                userId = "u-1",
                startDate = startIso,
                expiryDate = expiryIso,
                status = "active"
            )
        )

        val startMs = SubscriptionCalculator.parseIsoMillis(startIso)!!
        val expiryMs = SubscriptionCalculator.parseIsoMillis(expiryIso)!!
        val dayMs = 86_400_000L

        // At start -> ACTIVE, 100% progress
        val atStart = SubscriptionCalculator.evaluate(profile, startMs)
        assertEquals(SubscriptionStatus.ACTIVE, atStart.status)
        assertEquals(1.0f, atStart.progress, 0.001f)
        assertEquals(100, atStart.progressPercent)
        assertFalse(atStart.isExpired)

        // Midway -> ACTIVE, ~50% progress
        val midMs = startMs + ((expiryMs - startMs) / 2L)
        val atMid = SubscriptionCalculator.evaluate(profile, midMs)
        assertEquals(SubscriptionStatus.ACTIVE, atMid.status)
        assertEquals(0.5f, atMid.progress, 0.01f)

        // 15 days left -> EXPIRING_SOON
        val soonMs = expiryMs - (15L * dayMs)
        val atSoon = SubscriptionCalculator.evaluate(profile, soonMs)
        assertEquals(SubscriptionStatus.EXPIRING_SOON, atSoon.status)
        assertEquals(15, atSoon.remainingDays)
        assertTrue(atSoon.isExpiringSoon)

        // At/after expiry -> EXPIRED, empty 0% bar
        val afterExpiryMs = expiryMs + 1000L
        val atExpired = SubscriptionCalculator.evaluate(profile, afterExpiryMs)
        assertEquals(SubscriptionStatus.EXPIRED, atExpired.status)
        assertEquals(0, atExpired.remainingDays)
        assertEquals(0f, atExpired.progress, 0.0001f)
        assertEquals(0, atExpired.progressPercent)
        assertTrue(atExpired.isExpired)
    }

    @Test
    fun renewalResetsExpiredUsersFromNowAndExtendsActiveUsersFromExistingExpiry() {
        // Case 1: Expired user renews -> starts fresh from renewal time + 1 year
        val expiredSub = UserSubscription(
            userId = "u-exp",
            startDate = "2025-01-01T00:00:00Z",
            expiryDate = "2026-01-01T00:00:00Z",
            status = "expired"
        )
        val renewNowMs = SubscriptionCalculator.parseIsoMillis("2026-11-28T12:00:00Z")!!
        val renewedExpired = SubscriptionCalculator.computeRenewalWindow(
            existing = expiredSub,
            profileCreatedAtIso = "2025-01-01T00:00:00Z",
            userId = "u-exp",
            nowMillis = renewNowMs
        )
        assertEquals("2026-11-28T12:00:00Z", renewedExpired.startDate)
        assertEquals("2027-11-28T12:00:00Z", renewedExpired.expiryDate)
        assertEquals(SubscriptionStatus.ACTIVE.dbValue, renewedExpired.status)
        assertEquals("2026-11-28T12:00:00Z", renewedExpired.renewalDate)

        // Case 2: Early renewal (still 10 days left) -> adds 1 year onto existing expiry
        val activeSub = UserSubscription(
            userId = "u-act",
            startDate = "2025-12-08T00:00:00Z",
            expiryDate = "2026-12-08T00:00:00Z",
            status = "expiring_soon"
        )
        val renewedEarly = SubscriptionCalculator.computeRenewalWindow(
            existing = activeSub,
            profileCreatedAtIso = "2025-12-08T00:00:00Z",
            userId = "u-act",
            nowMillis = renewNowMs
        )
        assertEquals("2026-11-28T12:00:00Z", renewedEarly.startDate)
        assertEquals("2027-12-08T00:00:00Z", renewedEarly.expiryDate)
        assertEquals(SubscriptionStatus.ACTIVE.dbValue, renewedEarly.status)
    }

    @Test
    fun parsesPostgresMicrosecondTimestampsAndSerializesProfileWithSubscription() {
        val pgTimestamp = "2026-11-28T10:15:30.654321+00:00"
        val parsed = SubscriptionCalculator.parseIsoMillis(pgTimestamp)
        assertNotNull(parsed)

        val adapter = moshi.adapter(UserProfile::class.java)
        val original = UserProfile(
            id = "u-cache",
            fullName = "সাবস্ক্রিপশন টেস্ট",
            phone = "01800000000",
            accountStatus = "approved",
            createdAt = "2026-11-28T10:15:30Z",
            subscription = UserSubscription(
                userId = "u-cache",
                startDate = "2026-11-28T10:15:30Z",
                expiryDate = "2027-11-28T10:15:30Z",
                status = "active",
                renewalDate = null
            )
        )
        val json = adapter.toJson(original)
        val restored = adapter.fromJson(json)
        assertNotNull(restored)
        assertEquals(original.id, restored?.id)
        assertEquals("2027-11-28T10:15:30Z", restored?.subscription?.expiryDate)
    }

    @Test
    fun rechargeAndExpiryMessagesAndPhoneMatchExactSpec() {
        assertEquals(
            "আপনার অ্যাকাউন্টটি পেন্ডিং অবস্থায় আছে। ১ বছরের জন্য ১০০০ টাকা রিচার্জ করে আপনার অ্যাকাউন্টটি চালু করুন।",
            SubscriptionCalculator.PENDING_RECHARGE_MESSAGE
        )
        assertEquals(
            "আপনার অ্যাকাউন্টটির ১ বছরের মেয়াদ শেষ হয়ে গেছে। ১ বছরের জন্য ১০০০ টাকা রিচার্জ করে আপনার অ্যাকাউন্টটি আবার চালু করুন।",
            SubscriptionCalculator.EXPIRY_USER_MESSAGE
        )
        assertEquals(
            "আপনার অ্যাকাউন্ট ব্লক করা হয়েছে।",
            SubscriptionCalculator.BLOCKED_MAIN_MESSAGE
        )
        assertEquals(
            "আপনার অ্যাকাউন্টটি চালু করার জন্য নিচের নম্বরে যোগাযোগ করুন।",
            SubscriptionCalculator.BLOCKED_CONTACT_MESSAGE
        )
        assertEquals("01634391325", SubscriptionCalculator.RENEWAL_CONTACT_PHONE)
    }
}
