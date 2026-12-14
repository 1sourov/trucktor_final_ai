package com.example.ui.components

import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToLong

object BengaliFormatters {
    private val takaFormat = DecimalFormat("#,##0")
    private val decimalFormat = DecimalFormat("#,##0.##")

    fun formatTaka(amount: Double): String {
        return "৳${takaFormat.format(amount.roundToLong())}"
    }

    fun formatDecimal(value: Double): String {
        return decimalFormat.format(value)
    }

    fun formatBighaKatha(totalKatha: Double): String {
        val totalHundredths = (totalKatha.coerceAtLeast(0.0) * 100.0).roundToLong()
        val bigha = totalHundredths / 2000L
        val remKatha = (totalHundredths % 2000L) / 100.0
        return when {
            bigha > 0L && remKatha > 0.0 -> "$bigha বিঘা ${formatDecimal(remKatha)} কাঠা"
            bigha > 0L -> "$bigha বিঘা"
            else -> "${formatDecimal(remKatha)} কাঠা"
        }
    }

    fun bighaAndKathaParts(totalKatha: Double): Pair<String, String> {
        val totalHundredths = (totalKatha.coerceAtLeast(0.0) * 100.0).roundToLong()
        val bigha = totalHundredths / 2000L
        val remKatha = (totalHundredths % 2000L) / 100.0
        val bighaStr = if (bigha > 0L) bigha.toString() else ""
        val kathaStr = if (remKatha > 0.0) {
            if (remKatha % 1.0 == 0.0) remKatha.roundToLong().toString()
            else decimalFormat.format(remKatha).replace(",", "")
        } else ""
        return bighaStr to kathaStr
    }

    fun todayDateDdMmYyyy(): String {
        val sdf = SimpleDateFormat("dd-MM-yyyy", Locale.US)
        return sdf.format(Date())
    }

    fun yesterdayDateDdMmYyyy(): String {
        val sdf = SimpleDateFormat("dd-MM-yyyy", Locale.US)
        return sdf.format(Date(System.currentTimeMillis() - 86_400_000L))
    }

    fun formatDateMillis(millis: Long): String {
        val sdf = SimpleDateFormat("dd-MM-yyyy", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return sdf.format(Date(millis))
    }

    fun parseDateMillis(ddMmYyyy: String?): Long? {
        val normalized = normalizeDateDdMmYyyy(ddMmYyyy)
        if (normalized.isBlank()) return null
        return try {
            val sdf = SimpleDateFormat("dd-MM-yyyy", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
                isLenient = false
            }
            sdf.parse(normalized)?.time
        } catch (_: Exception) {
            null
        }
    }

    fun shiftDateDdMmYyyy(ddMmYyyy: String?, daysDelta: Int): String {
        val baseMillis = parseDateMillis(ddMmYyyy) ?: parseDateMillis(todayDateDdMmYyyy()) ?: return todayDateDdMmYyyy()
        return formatDateMillis(baseMillis + daysDelta * 86_400_000L)
    }

    private fun toAsciiDigits(text: String): String {
        val sb = StringBuilder(text.length)
        for (ch in text) {
            if (ch in '০'..'৯') {
                sb.append(('0'.code + (ch.code - '০'.code)).toChar())
            } else {
                sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun normalizeDateDdMmYyyy(raw: String?): String {
        val ascii = toAsciiDigits(raw?.trim().orEmpty())
        if (ascii.isBlank() || ascii.equals("null", ignoreCase = true)) return ""

        // First try named-month date formats (e.g., "26 Nov 2026", "26 November 2026", "Nov 26, 2026")
        val namedPatterns = listOf("dd MMM yyyy", "d MMM yyyy", "dd MMMM yyyy", "d MMMM yyyy", "MMM dd, yyyy", "MMMM dd, yyyy")
        for (pattern in namedPatterns) {
            try {
                val parser = SimpleDateFormat(pattern, Locale.US).apply { isLenient = false }
                val parsed = parser.parse(ascii)
                if (parsed != null) {
                    return SimpleDateFormat("dd-MM-yyyy", Locale.US).format(parsed)
                }
            } catch (_: Exception) {
            }
        }

        val clean = ascii
            .substringBefore('T')
            .substringBefore(' ')
            .trim()
        if (clean.isBlank()) return ""
        val normalized = clean.replace("/", "-").replace(".", "-")
        val parts = normalized.split("-")
        if (parts.size == 3) {
            if (parts[0].length == 4 && parts[0].all { it.isDigit() }) {
                // yyyy-MM-dd -> dd-MM-yyyy
                return "${parts[2].padStart(2, '0')}-${parts[1].padStart(2, '0')}-${parts[0]}"
            }
            if (parts[2].length == 4 && parts[2].all { it.isDigit() }) {
                // dd-MM-yyyy
                return "${parts[0].padStart(2, '0')}-${parts[1].padStart(2, '0')}-${parts[2]}"
            }
            if (parts[2].length == 2 && parts[2].all { it.isDigit() }) {
                // dd-MM-yy -> dd-MM-20yy
                return "${parts[0].padStart(2, '0')}-${parts[1].padStart(2, '0')}-20${parts[2]}"
            }
        }
        return normalized
    }

    fun extractDateDdMmYyyy(isoString: String?): String {
        if (isoString.isNullOrBlank()) return ""
        val clean = isoString.trim()
        val formats = listOf(
            "yyyy-MM-dd'T'HH:mm:ss.SSSSSSXXX",
            "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
            "yyyy-MM-dd'T'HH:mm:ssXXX",
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd'T'HH:mm:ss"
        )
        for (pattern in formats) {
            try {
                val parser = SimpleDateFormat(pattern, Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }
                val parsed = parser.parse(clean)
                if (parsed != null) {
                    return SimpleDateFormat("dd-MM-yyyy", Locale.US).format(parsed)
                }
            } catch (_: Exception) {
            }
        }
        return normalizeDateDdMmYyyy(clean)
    }

    fun isSameDate(first: String?, second: String?): Boolean {
        val a = normalizeDateDdMmYyyy(first)
        val b = normalizeDateDdMmYyyy(second)
        return a.isNotBlank() && a == b
    }

    fun nowTimeFormatted(): String {
        val sdf = SimpleDateFormat("hh:mm a", Locale.US)
        return sdf.format(Date())
    }

    fun formatHourMinute(hour24: Int, minute: Int): String {
        val cal = java.util.Calendar.getInstance().apply {
            set(java.util.Calendar.HOUR_OF_DAY, hour24)
            set(java.util.Calendar.MINUTE, minute)
        }
        return SimpleDateFormat("hh:mm a", Locale.US).format(cal.time)
    }

    fun nowIsoUtc(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
        sdf.timeZone = TimeZone.getTimeZone("UTC")
        return sdf.format(Date())
    }

    fun formatDurationSeconds(totalSeconds: Long): String {
        val safe = totalSeconds.coerceAtLeast(0L)
        val mins = safe / 60
        val secs = safe % 60
        return if (mins > 0) "$mins মি. $secs সে." else "$secs সেকেন্ড"
    }

    fun extractTimeLabel(entryTime: String?, isoString: String?): String {
        if (!entryTime.isNullOrBlank()) return entryTime.trim()
        if (isoString.isNullOrBlank()) return ""
        val clean = isoString.trim()
        val formats = listOf(
            "yyyy-MM-dd'T'HH:mm:ss.SSSSSSXXX",
            "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
            "yyyy-MM-dd'T'HH:mm:ssXXX",
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd'T'HH:mm:ss"
        )
        for (pattern in formats) {
            try {
                val parser = SimpleDateFormat(pattern, Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }
                val parsed = parser.parse(clean)
                if (parsed != null) {
                    return SimpleDateFormat("hh:mm a", Locale.US).format(parsed)
                }
            } catch (_: Exception) {
            }
        }
        return ""
    }

    fun formatIsoTimeShort(isoString: String?): String {
        if (isoString.isNullOrBlank()) return "এখনই"
        val clean = isoString.trim()
        val formats = listOf(
            "yyyy-MM-dd'T'HH:mm:ss.SSSSSSXXX",
            "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
            "yyyy-MM-dd'T'HH:mm:ssXXX",
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd'T'HH:mm:ss"
        )
        for (pattern in formats) {
            try {
                val parser = SimpleDateFormat(pattern, Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }
                val parsed = parser.parse(clean)
                if (parsed != null) {
                    val out = SimpleDateFormat("dd-MM-yyyy hh:mm a", Locale.US)
                    return out.format(parsed)
                }
            } catch (_: Exception) {
            }
        }
        return clean.take(16).replace("T", " ")
    }
}
