package com.example.utils

import com.example.data.model.SubscriptionStatus
import com.example.data.model.UpsertSubscriptionRequest
import com.example.data.model.UserProfile
import com.example.data.model.UserSubscription
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.ceil

data class SubscriptionSnapshot(
    val userId: String,
    val packageName: String,
    val packageDurationDays: Int,
    val startDateMillis: Long,
    val expiryDateMillis: Long,
    val renewalDateMillis: Long?,
    val status: SubscriptionStatus,
    val remainingDays: Int,
    val totalDays: Int,
    val progress: Float,
    val progressPercent: Int,
    val createdDateDisplay: String,
    val startDateDisplay: String,
    val expiryDateDisplay: String,
    val renewalDateDisplay: String,
    val remainingTimeLabel: String
) {
    val isExpired: Boolean get() = status == SubscriptionStatus.EXPIRED
    val isExpiringSoon: Boolean get() = status == SubscriptionStatus.EXPIRING_SOON
    val hasBeenRenewed: Boolean get() = renewalDateMillis != null
}

object SubscriptionCalculator {
    const val RENEWAL_CONTACT_PHONE = "01634391325"
    const val DEFAULT_PACKAGE_NAME = "বার্ষিক প্যাকেজ (১ বছর)"
    const val DEFAULT_PACKAGE_DAYS = 365
    const val EXPIRING_SOON_THRESHOLD_DAYS = 30L
    const val PENDING_RECHARGE_MESSAGE =
        "আপনার অ্যাকাউন্টটি পেন্ডিং অবস্থায় আছে। ১ বছরের জন্য ১০০০ টাকা রিচার্জ করে আপনার অ্যাকাউন্টটি চালু করুন।"
    const val EXPIRY_USER_MESSAGE =
        "আপনার অ্যাকাউন্টটির ১ বছরের মেয়াদ শেষ হয়ে গেছে। ১ বছরের জন্য ১০০০ টাকা রিচার্জ করে আপনার অ্যাকাউন্টটি আবার চালু করুন।"
    const val BLOCKED_MAIN_MESSAGE = "আপনার অ্যাকাউন্ট ব্লক করা হয়েছে।"
    const val BLOCKED_CONTACT_MESSAGE =
        "আপনার অ্যাকাউন্টটি চালু করার জন্য নিচের নম্বরে যোগাযোগ করুন।"

    private const val DAY_MS = 86_400_000L

    fun addOneYearMillis(baseMillis: Long): Long {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        cal.timeInMillis = baseMillis
        cal.add(Calendar.YEAR, 1)
        return cal.timeInMillis
    }

    fun formatIsoUtc(millis: Long): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return sdf.format(Date(millis))
    }

    fun parseIsoMillis(isoString: String?): Long? {
        if (isoString.isNullOrBlank()) return null
        val clean = isoString.trim()
        val formats = listOf(
            "yyyy-MM-dd'T'HH:mm:ss.SSSSSSXXX",
            "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
            "yyyy-MM-dd'T'HH:mm:ssXXX",
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd'T'HH:mm:ss",
            "yyyy-MM-dd HH:mm:ssXXX",
            "yyyy-MM-dd HH:mm:ss",
            "yyyy-MM-dd"
        )
        for (pattern in formats) {
            try {
                val parser = SimpleDateFormat(pattern, Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                    isLenient = false
                }
                val parsed = parser.parse(clean)
                if (parsed != null) return parsed.time
            } catch (_: Exception) {
            }
        }
        // Fallback: handle microsecond timestamps with numeric offset like "+00:00" on older Android SDF parsers
        val normalized = clean
            .replace(Regex("\\.(\\d{3})\\d+"), ".$1")
            .replace(Regex("([+-]\\d{2}):(\\d{2})$"), "$1$2")
        val fallbackFormats = listOf(
            "yyyy-MM-dd'T'HH:mm:ss.SSSZ",
            "yyyy-MM-dd'T'HH:mm:ssZ",
            "yyyy-MM-dd HH:mm:ss.SSSZ",
            "yyyy-MM-dd HH:mm:ssZ"
        )
        for (pattern in fallbackFormats) {
            try {
                val parser = SimpleDateFormat(pattern, Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                    isLenient = false
                }
                val parsed = parser.parse(normalized)
                if (parsed != null) return parsed.time
            } catch (_: Exception) {
            }
        }
        return null
    }

    fun formatReadableDate(millis: Long?): String {
        if (millis == null || millis <= 0L) return "তথ্য নেই"
        val sdf = SimpleDateFormat("dd MMMM yyyy", Locale.US)
        return sdf.format(Date(millis))
    }

    fun formatShortDate(millis: Long?): String {
        if (millis == null || millis <= 0L) return "তথ্য নেই"
        val sdf = SimpleDateFormat("dd MMM yyyy", Locale.US)
        return sdf.format(Date(millis))
    }

    fun computeStatusFromDates(expiryMillis: Long, nowMillis: Long): SubscriptionStatus {
        val remainingMillis = expiryMillis - nowMillis
        return when {
            remainingMillis <= 0L -> SubscriptionStatus.EXPIRED
            remainingMillis <= EXPIRING_SOON_THRESHOLD_DAYS * DAY_MS -> SubscriptionStatus.EXPIRING_SOON
            else -> SubscriptionStatus.ACTIVE
        }
    }

    fun buildDefaultSubscriptionRequest(
        userId: String,
        createdAtIso: String?,
        nowMillis: Long = System.currentTimeMillis()
    ): UpsertSubscriptionRequest {
        val startMillis = parseIsoMillis(createdAtIso) ?: nowMillis
        val expiryMillis = addOneYearMillis(startMillis)
        val durationDays = ((expiryMillis - startMillis) / DAY_MS).toInt().coerceAtLeast(DEFAULT_PACKAGE_DAYS)
        val status = computeStatusFromDates(expiryMillis, nowMillis)
        return UpsertSubscriptionRequest(
            userId = userId,
            packageName = DEFAULT_PACKAGE_NAME,
            packageDurationDays = durationDays,
            startDate = formatIsoUtc(startMillis),
            expiryDate = formatIsoUtc(expiryMillis),
            status = status.dbValue,
            renewalDate = null,
            updatedAt = formatIsoUtc(nowMillis)
        )
    }

    fun computeRenewalWindow(
        existing: UserSubscription?,
        profileCreatedAtIso: String?,
        userId: String,
        nowMillis: Long = System.currentTimeMillis()
    ): UpsertSubscriptionRequest {
        val fallbackStart = parseIsoMillis(profileCreatedAtIso) ?: nowMillis
        val currentExpiryMillis = parseIsoMillis(existing?.expiryDate) ?: addOneYearMillis(fallbackStart)

        val newStartMillis = nowMillis
        val newExpiryMillis = if (nowMillis >= currentExpiryMillis) {
            // Expired: start fresh from renewal date
            addOneYearMillis(nowMillis)
        } else {
            // Active / Expiring soon: preserve remaining paid days and extend existing expiry by 1 year
            addOneYearMillis(currentExpiryMillis)
        }
        val totalDays = ((newExpiryMillis - newStartMillis) / DAY_MS).toInt().coerceAtLeast(DEFAULT_PACKAGE_DAYS)

        return UpsertSubscriptionRequest(
            userId = userId,
            packageName = existing?.packageName?.takeIf { it.isNotBlank() } ?: DEFAULT_PACKAGE_NAME,
            packageDurationDays = totalDays,
            startDate = formatIsoUtc(newStartMillis),
            expiryDate = formatIsoUtc(newExpiryMillis),
            status = SubscriptionStatus.ACTIVE.dbValue,
            renewalDate = formatIsoUtc(nowMillis),
            updatedAt = formatIsoUtc(nowMillis)
        )
    }

    fun evaluate(profile: UserProfile, nowMillis: Long = System.currentTimeMillis()): SubscriptionSnapshot {
        val sub = profile.subscription
        val createdMillis = parseIsoMillis(profile.createdAt)
        val startMillis = parseIsoMillis(sub?.startDate) ?: createdMillis ?: nowMillis
        val expiryMillis = parseIsoMillis(sub?.expiryDate) ?: addOneYearMillis(startMillis)
        val renewalMillis = parseIsoMillis(sub?.renewalDate)

        val totalMillis = (expiryMillis - startMillis).coerceAtLeast(DAY_MS)
        val remainingMillis = (expiryMillis - nowMillis).coerceAtLeast(0L)
        val status = computeStatusFromDates(expiryMillis, nowMillis)

        val remainingDays = if (remainingMillis <= 0L) {
            0
        } else {
            ceil(remainingMillis.toDouble() / DAY_MS.toDouble()).toInt().coerceAtLeast(1)
        }
        val totalDays = ceil(totalMillis.toDouble() / DAY_MS.toDouble()).toInt().coerceAtLeast(1)
        val progress = if (remainingMillis <= 0L) {
            0f
        } else {
            (remainingMillis.toDouble() / totalMillis.toDouble()).toFloat().coerceIn(0f, 1f)
        }
        val progressPercent = (progress * 100f).toInt().coerceIn(0, 100)

        val remainingTimeLabel = when {
            status == SubscriptionStatus.EXPIRED -> "মেয়াদ শেষ"
            remainingDays >= 30 -> {
                val months = remainingDays / 30
                val remDays = remainingDays % 30
                if (remDays > 0) "$remainingDays দিন ($months মাস $remDays দিন বাকি)"
                else "$remainingDays দিন ($months মাস বাকি)"
            }
            else -> "$remainingDays দিন বাকি"
        }

        return SubscriptionSnapshot(
            userId = profile.id,
            packageName = sub?.packageName?.takeIf { it.isNotBlank() } ?: DEFAULT_PACKAGE_NAME,
            packageDurationDays = sub?.packageDurationDays?.takeIf { it > 0 } ?: DEFAULT_PACKAGE_DAYS,
            startDateMillis = startMillis,
            expiryDateMillis = expiryMillis,
            renewalDateMillis = renewalMillis,
            status = status,
            remainingDays = remainingDays,
            totalDays = totalDays,
            progress = progress,
            progressPercent = progressPercent,
            createdDateDisplay = formatReadableDate(createdMillis ?: startMillis),
            startDateDisplay = formatReadableDate(startMillis),
            expiryDateDisplay = formatReadableDate(expiryMillis),
            renewalDateDisplay = if (renewalMillis != null) formatReadableDate(renewalMillis) else "এখনও রিনিউ করা হয়নি",
            remainingTimeLabel = remainingTimeLabel
        )
    }
}
