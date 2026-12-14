package com.example.ui.voice

import android.util.Log
import com.example.data.model.AccountingEntry
import com.example.data.model.FuelEntry
import com.example.ui.components.BengaliFormatters
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "VoiceAiEngine"
private const val PRIMARY_TIMEOUT_MS = 15_000L
private const val FALLBACK_TIMEOUT_MS = 25_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

object BengaliSpeechParser {
    private val digitMap = mapOf(
        '০' to '0', '১' to '1', '২' to '2', '৩' to '3', '৪' to '4',
        '৫' to '5', '৬' to '6', '৭' to '7', '৮' to '8', '৯' to '9'
    )

    private val wordNumbers = linkedMapOf(
        "দশ হাজার" to 10000.0,
        "নয় হাজার" to 9000.0, "নয় হাজার" to 9000.0,
        "আট হাজার" to 8000.0,
        "সাত হাজার" to 7000.0,
        "ছয় হাজার" to 6000.0, "ছয় হাজার" to 6000.0,
        "পাঁচ হাজার" to 5000.0, "পাচ হাজার" to 5000.0,
        "চার হাজার" to 4000.0,
        "তিন হাজার" to 3000.0,
        "দুই হাজার" to 2000.0, "দু হাজার" to 2000.0,
        "এক হাজার" to 1000.0,
        "নয়শো" to 900.0, "নয়শ" to 900.0, "নয়শো" to 900.0,
        "আটশো" to 800.0, "আটশ" to 800.0,
        "সাতশো" to 700.0, "সাতশ" to 700.0,
        "ছয়শো" to 600.0, "ছয়শ" to 600.0, "ছয়শো" to 600.0,
        "পাঁচশো" to 500.0, "পাঁচশ" to 500.0, "পাচশো" to 500.0, "পাচশ" to 500.0,
        "চারশো" to 400.0, "চারশ" to 400.0,
        "তিনশো" to 300.0, "তিনশ" to 300.0,
        "দুইশো" to 200.0, "দুইশ" to 200.0, "দুশো" to 200.0, "দুশ" to 200.0,
        "পনেরোশো" to 1500.0, "পনেরশো" to 1500.0, "পনেরোশ" to 1500.0,
        "একশো" to 100.0, "একশ" to 100.0,
        "নব্বই" to 90.0, "আশি" to 80.0, "সত্তর" to 70.0,
        "ষাট" to 60.0, "পঞ্চাশ" to 50.0, "চল্লিশ" to 40.0,
        "ত্রিশ" to 30.0, "পঁচিশ" to 25.0, "বিশ" to 20.0,
        "পনেরো" to 15.0, "পনের" to 15.0, "বারো" to 12.0,
        "এগারো" to 11.0, "দশ" to 10.0, "নয়" to 9.0, "নয়" to 9.0,
        "আট" to 8.0, "সাত" to 7.0, "ছয়" to 6.0, "ছয়" to 6.0,
        "পাঁচ" to 5.0, "পাচ" to 5.0, "চার" to 4.0,
        "তিন" to 3.0, "দুই" to 2.0, "দু" to 2.0, "এক" to 1.0,
        "আড়াই" to 2.5, "আড়াই" to 2.5, "দেড়" to 1.5, "দেড়" to 1.5, "অর্ধেক" to 0.5
    )

    private val stopWords = setOf(
        "আজ", "আজকে", "আজকের", "গতকাল", "গতকালের", "সকাল", "সকালের", "বিকাল", "বিকালের",
        "আমার", "আমাদের", "আপনার", "আপনাদের", "উনার", "ওনার", "তার", "তাদের", "এটার", "সেটার",
        "কাস্টমার", "মালিক", "মালিকের", "গ্রাহক", "গ্রাহকের", "জমি", "মাটি", "টাকা", "বিঘা", "কাঠা",
        "কোন", "কার", "কিসের", "সব", "সবার", "সকলের", "সবাই", "মোট", "ভয়েস", "একজন",
        "ওই", "এই", "নতুন", "ভাই", "দাদা", "চাচা", "মামা", "এখন", "তারপর", "এবং"
    )

    fun normalizeDigitsAndWords(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            sb.append(digitMap[ch] ?: ch)
        }
        var result = sb.toString()
        for ((word, value) in wordNumbers) {
            val formatted = if (value % 1.0 == 0.0) value.toLong().toString() else value.toString()
            result = result.replace(
                Regex("(?<![\\p{L}\\p{M}\\p{N}])${Regex.escape(word)}(?![\\p{L}\\p{M}\\p{N}])"),
                formatted
            )
        }
        // Handle compound spoken forms like "1000 500" -> "1500" ("এক হাজার পাঁচশো"), "সাড়ে 3" -> "3.5"
        result = Regex("সাড়ে\\s+(\\d+(?:\\.\\d+)?)").replace(result) { match ->
            val base = match.groupValues[1].toDoubleOrNull() ?: 0.0
            (base + 0.5).toString()
        }
        result = Regex("\\b(\\d+000)\\s+(\\d{3})\\b").replace(result) { match ->
            val thousands = match.groupValues[1].toLongOrNull() ?: 0L
            val hundreds = match.groupValues[2].toLongOrNull() ?: 0L
            (thousands + hundreds).toString()
        }
        return result
    }

    fun extractAllNumbers(text: String): List<Double> {
        val normalized = normalizeDigitsAndWords(text)
        return Regex("\\d+(?:\\.\\d+)?")
            .findAll(normalized)
            .mapNotNull { it.value.toDoubleOrNull() }
            .toList()
    }

    fun extractAmountBeforeOrAfter(text: String, keywords: List<String>): Double? {
        val normalized = normalizeDigitsAndWords(text)
        for (kw in keywords) {
            val patternAfter = Regex("${Regex.escape(kw)}\\s*(?:হলো|হয়েছে|হবে|হইছে|আছে|দিয়েছে|দিছে|জমা|টাকা|:|-)*\\s*(\\d+(?:\\.\\d+)?)")
            patternAfter.find(normalized)?.groupValues?.getOrNull(1)?.toDoubleOrNull()?.let { return it }

            val patternBefore = Regex("(\\d+(?:\\.\\d+)?)\\s*(?:টাকা|৳)?\\s*${Regex.escape(kw)}")
            patternBefore.find(normalized)?.groupValues?.getOrNull(1)?.toDoubleOrNull()?.let { return it }
        }
        return null
    }

    private fun cleanLeadingStopWords(candidate: String): String {
        val tokens = candidate.trim().split(Regex("\\s+")).toMutableList()
        while (tokens.isNotEmpty() && stopWords.contains(tokens.first().lowercase())) {
            tokens.removeAt(0)
        }
        return tokens.joinToString(" ").trim()
    }

    fun matchCustomerName(
        text: String,
        knownCustomers: List<String>,
        lastReferencedCustomer: String?,
        allowContextualFallback: Boolean = true
    ): String? {
        val cleanedText = text.trim()
        // 1. Match known customers directly
        val sortedKnown = knownCustomers.distinct().sortedByDescending { it.length }
        for (customer in sortedKnown) {
            val base = customer.trim()
            if (base.isBlank()) continue
            if (cleanedText.contains(base, ignoreCase = true)) {
                return base
            }
        }

        val word = "[\\p{L}\\p{M}]+"
        val reluctantWord = "[\\p{L}\\p{M}]+?"

        // 2. Extract "<name>ের নামে ..." or "<name>ের ৫ বিঘা ..."
        val possessiveRegex = Regex(
            "(?:^|\\s)($word(?:\\s+$reluctantWord)?)(?:এর|ের|র)\\s+(?:নামে|[\\p{N}০-৯]+|আরও|আরো|জমি|মাটি|চাষ|হাল|বাকি|বাকী|হিসাব|টাকা|রিপোর্ট|ইনভয়েস|কত|কাছে)"
        )
        for (match in possessiveRegex.findAll(cleanedText)) {
            val fullPossessiveWord = match.value.trim().split(Regex("\\s+")).firstOrNull()?.lowercase().orEmpty()
            if (stopWords.contains(fullPossessiveWord)) continue
            val rawCandidate = match.groupValues.getOrNull(1)?.trim().orEmpty()
            val candidate = cleanLeadingStopWords(rawCandidate)
            if (candidate.length >= 2 && !stopWords.contains(candidate.lowercase())) {
                sortedKnown.firstOrNull { it.equals(candidate, ignoreCase = true) || it.startsWith(candidate, ignoreCase = true) }
                    ?.let { return it }
                return candidate
            }
        }

        // 3. Extract "<name> নামে"
        val nameNmaeRegex = Regex("(?:^|\\s)($word(?:\\s+$reluctantWord)?)\\s+(?:নামে|এর\\s+নামে|ের\\s+নামে|র\\s+নামে)")
        val rawNmae = nameNmaeRegex.find(cleanedText)?.groupValues?.getOrNull(1)?.trim()
        val nameBeforeNmae = rawNmae?.let { cleanLeadingStopWords(it) }
        if (!nameBeforeNmae.isNullOrBlank() && nameBeforeNmae.length >= 2 && !stopWords.contains(nameBeforeNmae.lowercase())) {
            sortedKnown.firstOrNull { it.equals(nameBeforeNmae, ignoreCase = true) }?.let { return it }
            return nameBeforeNmae
        }

        // 4. Contextual pronouns ("ওই কাস্টমারের", "উনার", "তার")
        if (allowContextualFallback && (
                cleanedText.contains("ওই কাস্টমার") || cleanedText.contains("এই কাস্টমার") ||
                    cleanedText.contains("উনার") || cleanedText.contains("ওনার") || cleanedText.contains("তার")
                )
        ) {
            return lastReferencedCustomer
        }

        return null
    }

    /**
     * Ultra-fast deterministic Bengali command parser (< 2ms).
     * Returns null when the message is open-ended or needs Gemini AI understanding.
     */
    fun tryParseFast(
        rawText: String,
        pendingDraft: PendingLandEntryDraft?,
        knownCustomers: List<String>,
        lastReferencedCustomer: String?
    ): VoiceIntentAction? {
        val text = rawText.trim()
        if (text.isBlank()) return null
        val normalized = normalizeDigitsAndWords(text).lowercase()

        // 0. Waiting for Cash/Due clarification on a pending land draft
        if (pendingDraft != null) {
            val isAllPaid = normalized.contains("সব নগদ") || normalized.contains("পুরো নগদ") ||
                normalized.contains("পুরোটাই নগদ") || normalized.contains("সব পরিশোধ") ||
                normalized.contains("পুরো টাকা")
            val isAllDue = normalized.contains("সব বাকি") || normalized.contains("পুরো বাকি") ||
                normalized.contains("পুরোটাই বাকি") || normalized.contains("নগদ নেই") ||
                normalized.contains("নগদ নাই")
            if (isAllPaid || isAllDue) {
                return VoiceIntentAction.ResolvePendingLandPayment(
                    paidAmount = null,
                    dueAmount = null,
                    allPaid = isAllPaid,
                    allDue = isAllDue
                )
            }
            val paid = extractAmountBeforeOrAfter(text, listOf("নগদ", "জমা", "পেইড", "দিয়েছে", "দিছে", "cash", "paid"))
            val due = extractAmountBeforeOrAfter(text, listOf("বাকি", "বাকী", "due"))
            if (paid != null || due != null) {
                return VoiceIntentAction.ResolvePendingLandPayment(paidAmount = paid, dueAmount = due)
            }
            val bareNums = extractAllNumbers(text)
            if (bareNums.size == 1 && !normalized.contains("বিঘা") && !normalized.contains("কাঠা") &&
                !normalized.contains("রিপোর্ট") && !normalized.contains("ইনভয়েস")
            ) {
                return VoiceIntentAction.ResolvePendingLandPayment(paidAmount = bareNums.first(), dueAmount = null)
            }
            if (bareNums.size == 2 && !normalized.contains("বিঘা") && !normalized.contains("কাঠা")) {
                return VoiceIntentAction.ResolvePendingLandPayment(
                    paidAmount = bareNums[0],
                    dueAmount = bareNums[1]
                )
            }
        }

        // 1. Change bigha rate: "বিঘা রেট ৬০০ টাকা সেট করে দাও"
        if ((normalized.contains("রেট") || normalized.contains("দর") || normalized.contains("দাম")) &&
            (normalized.contains("বিঘা") || normalized.contains("সেট"))
        ) {
            val rate = extractAllNumbers(text).lastOrNull()
            if (rate != null && rate >= 50.0) {
                return VoiceIntentAction.UpdateBighaRate(rate)
            }
        }

        // 2. Report / Invoice / Cash Memo request
        if (normalized.contains("রিপোর্ট") || normalized.contains("ইনভয়েস") ||
            normalized.contains("মেমো") || normalized.contains("ক্যাশ মেমো") ||
            normalized.contains("pdf") || normalized.contains("পিডিএফ")
        ) {
            val owner = matchCustomerName(
                text = text,
                knownCustomers = knownCustomers,
                lastReferencedCustomer = lastReferencedCustomer,
                allowContextualFallback = false
            )
            val todayOnly = normalized.contains("আজ") || normalized.contains("আজকের")
            return VoiceIntentAction.GenerateReportOrInvoice(
                ownerName = owner,
                todayOnly = todayOnly
            )
        }

        // 3. Query who owes due ("কার কার কত টাকা বাকি আছে", "কার কাছে কত বাকি", "<name> এর কত বাকি")
        val isDueQuestion = (normalized.contains("বাকি") || normalized.contains("বাকী") || normalized.contains("পাওনা")) &&
            (normalized.contains("কার কার") || normalized.contains("কার কাছে") ||
                normalized.contains("কত টাকা বাকি") || normalized.contains("কত বাকি") ||
                normalized.contains("তালিকা") || normalized.contains("লিস্ট") ||
                normalized.contains("দেখাও") || normalized.contains("বলো") ||
                normalized.contains("চেক") || normalized.contains("কে কে") ||
                normalized.contains("কার") || normalized.contains("জানতে"))
        if (isDueQuestion && !normalized.contains("জমা") && !normalized.contains("বিঘা") && !normalized.contains("কাঠা")) {
            val asksAll = normalized.contains("কার কার") || normalized.contains("কার কাছে") ||
                normalized.contains("সবাই") || normalized.contains("সবার") || normalized.contains("কে কে")
            val owner = if (asksAll) {
                null
            } else {
                matchCustomerName(
                    text = text,
                    knownCustomers = knownCustomers,
                    lastReferencedCustomer = lastReferencedCustomer,
                    allowContextualFallback = false
                )
            }
            return VoiceIntentAction.QueryCustomerDues(ownerName = owner)
        }

        // 4. Trade / Fuel entry ("আজকে ট্রেড এন্ট্রি হয়েছে ৫০০ টাকা", "আজকে তেল ৫০০ টাকা ১০ লিটার")
        if (normalized.contains("ট্রেড") || normalized.contains("তেল") ||
            normalized.contains("ডিজেল") || normalized.contains("জ্বালানি") ||
            normalized.contains("খরচ")
        ) {
            val liters = extractAmountBeforeOrAfter(text, listOf("লিটার", "liter")) ?: 0.0
            val amount = extractAmountBeforeOrAfter(text, listOf("টাকা", "হয়েছে", "এন্ট্রি", "খরচ", "ট্রেড"))
                ?: extractAllNumbers(text).firstOrNull { it != liters }
                ?: 0.0
            if (amount > 0.0 || liters > 0.0) {
                val label = when {
                    normalized.contains("তেল") || normalized.contains("ডিজেল") || liters > 0.0 -> "ভয়েস তেল এন্ট্রি"
                    normalized.contains("ট্রেড") -> "ট্রেড এন্ট্রি (ভয়েস)"
                    else -> "দৈনিক খরচ (ভয়েস)"
                }
                return VoiceIntentAction.CreateTradeOrFuelEntry(
                    amount = amount,
                    liters = liters,
                    note = label
                )
            }
        }

        // 5. Add more land to existing customer ("আরও ২ বিঘা জমি অ্যাড করে দাও")
        val bighaVal = extractAmountBeforeOrAfter(text, listOf("বিঘা")) ?: 0.0
        val kathaVal = extractAmountBeforeOrAfter(text, listOf("কাঠা")) ?: 0.0
        val hasLandUnit = bighaVal > 0.0 || kathaVal > 0.0
        if (hasLandUnit && (normalized.contains("আরও") || normalized.contains("আরো") ||
                normalized.contains("অ্যাড") || normalized.contains("বাড়াও") || normalized.contains("নতুন করে")) &&
            !normalized.contains("চাষ করা হয়েছে") && !normalized.contains("চাষ করছি")
        ) {
            val owner = matchCustomerName(text, knownCustomers, lastReferencedCustomer)
            val paid = extractAmountBeforeOrAfter(text, listOf("নগদ", "জমা", "পেইড")) ?: 0.0
            return VoiceIntentAction.AddLandToCustomer(
                ownerName = owner,
                addedBigha = bighaVal,
                addedKatha = kathaVal,
                paidAmount = paid
            )
        }

        // 6. Deposit / payment or add due charge for customer (without land units)
        if (!hasLandUnit) {
            val amount = extractAmountBeforeOrAfter(text, listOf("টাকা", "জমা", "যোগ", "দিয়েছে", "দিছে", "পরিশোধ", "বাকি"))
                ?: extractAllNumbers(text).firstOrNull()
            if (amount != null && amount > 0.0) {
                val owner = matchCustomerName(text, knownCustomers, lastReferencedCustomer)
                if (normalized.contains("বাকি যোগ") || normalized.contains("বিল যোগ") || normalized.contains("চার্জ যোগ")) {
                    return VoiceIntentAction.AddDueChargeToCustomer(ownerName = owner, amount = amount)
                }
                if (normalized.contains("জমা") || normalized.contains("পরিশোধ") ||
                    normalized.contains("দিয়েছে") || normalized.contains("দিছে") || normalized.contains("যোগ")
                ) {
                    return VoiceIntentAction.CollectCustomerPayment(ownerName = owner, amount = amount)
                }
            }
        }

        // 7. Create new land cultivation entry ("রুবেলের ৫ বিঘা মাটি চাষ করছি এন্ট্রি করে দাও")
        if (hasLandUnit) {
            val owner = matchCustomerName(text, knownCustomers, lastReferencedCustomer)
            if (!owner.isNullOrBlank()) {
                val paid = extractAmountBeforeOrAfter(text, listOf("নগদ", "জমা", "পেইড", "দিয়েছে", "দিছে", "cash", "paid"))
                val due = extractAmountBeforeOrAfter(text, listOf("বাকি", "বাকী", "due"))
                val totalOverride = extractAmountBeforeOrAfter(text, listOf("মোট", "বিল"))
                val isAllPaid = normalized.contains("সব নগদ") || normalized.contains("পুরো নগদ") ||
                    normalized.contains("সব পরিশোধ") || normalized.contains("পুরো পরিশোধ")
                val isAllDue = normalized.contains("সব বাকি") || normalized.contains("পুরো বাকি") ||
                    normalized.contains("নগদ নেই") || normalized.contains("নগদ নাই")

                return if (paid != null || due != null || isAllPaid || isAllDue) {
                    VoiceIntentAction.CreateLandEntry(
                        ownerName = owner,
                        bighaCount = bighaVal,
                        kathaCount = kathaVal,
                        paidAmount = if (isAllDue) 0.0 else paid,
                        dueAmount = if (isAllPaid) 0.0 else due,
                        totalOverride = totalOverride
                    )
                } else {
                    VoiceIntentAction.AskCashAndDueForLand(
                        ownerName = owner,
                        bighaCount = bighaVal,
                        kathaCount = kathaVal
                    )
                }
            }
        }

        return null
    }
}

class VoiceAiEngine {

    private val intentSchema = Schema.obj(
        properties = mapOf(
            "action" to Schema.enumeration(
                values = listOf(
                    "create_land_entry",
                    "ask_cash_due",
                    "resolve_pending_payment",
                    "create_trade_or_fuel",
                    "collect_payment",
                    "add_due_charge",
                    "add_land_to_customer",
                    "query_dues",
                    "generate_report",
                    "update_bigha_rate",
                    "reply"
                ),
                description = "The action to execute in Tractor Bondhu"
            ),
            "owner_name" to Schema.string(description = "Customer / landowner name if mentioned for a specific customer; null for general or all-customer queries", nullable = true),
            "bigha" to Schema.double(description = "Land amount in bigha", nullable = true),
            "katha" to Schema.double(description = "Land amount in katha", nullable = true),
            "paid_amount" to Schema.double(description = "Cash / deposit amount in BDT", nullable = true),
            "due_amount" to Schema.double(description = "Due amount in BDT", nullable = true),
            "total_amount" to Schema.double(description = "Explicit total or trade amount in BDT", nullable = true),
            "liters" to Schema.double(description = "Fuel liters if fuel entry", nullable = true),
            "rate_per_bigha" to Schema.double(description = "New rate per bigha if user asked to change it", nullable = true),
            "today_only" to Schema.boolean(description = "True if report is for today only", nullable = true),
            "note" to Schema.string(description = "Short Bengali note for the entry", nullable = true),
            "reply_text" to Schema.string(description = "Friendly, clear Bengali reply suitable both for reading and speaking aloud")
        ),
        optionalProperties = listOf(
            "owner_name", "bigha", "katha", "paid_amount", "due_amount",
            "total_amount", "liters", "rate_per_bigha", "today_only", "note"
        )
    )

    private fun buildSystemPrompt(
        ratePerBigha: Double,
        pendingDraft: PendingLandEntryDraft?,
        knownCustomers: List<String>,
        lastReferencedCustomer: String?,
        recentSummaries: String
    ) = content {
        text(
            """
            You are the ultra-fast Bengali voice assistant for "ট্রাক্টর বন্ধু" (Tractor Bondhu) agricultural tractor accounting app.
            Always respond in natural, clear Bengali inside JSON matching the schema. Keep reply_text clear for both screen display and Bengali voice playback.
            Current rate per bigha: ৳${ratePerBigha.toLong()} (20 কাঠা = 1 বিঘা).
            Known customers: ${knownCustomers.take(30).joinToString(", ").ifBlank { "none yet" }}
            Last referenced customer: ${lastReferencedCustomer ?: "none"}
            Pending land draft awaiting cash/due: ${pendingDraft?.let { "${it.ownerName}, ${it.bighaCount} বিঘা ${it.kathaCount} কাঠা, মোট ৳${it.totalAmount.toLong()}" } ?: "none"}
            Live accounting summary:
            $recentSummaries

            Rules:
            - When user says someone's land was cultivated (e.g. "রহিমের ৫ বিঘা মাটি চাষ করছি", "করিমের নামে ২ বিঘা") WITH cash/due/all paid/all due: use action="create_land_entry".
            - When user mentions land cultivation WITHOUT cash or due amount: use action="ask_cash_due" and politely ask for cash and due after mentioning the auto-calculated total.
            - If there IS a pending draft and user gives cash/due (e.g. "১০০০ নগদ", "সব বাকি", "নগদ ১৫০০ বাকি ৫০০"): use action="resolve_pending_payment".
            - If user logs daily trade/fuel/expense: use action="create_trade_or_fuel".
            - If user wants to collect/deposit money for a customer's due: use action="collect_payment".
            - If user explicitly adds extra charge/due without land: use action="add_due_charge".
            - If user adds extra land to an existing customer: use action="add_land_to_customer".
            - If user asks who owes money ("কার কার কত বাকি", "কার কাছে কত বাকি"): use action="query_dues" with owner_name=null! If asking about a specific customer ("রহিমের কত বাকি"), set owner_name to that customer.
            - If user asks for a report, invoice, or cash memo: use action="generate_report". Set owner_name ONLY if a specific customer was requested.
            - If user asks any general accounting question (e.g. today's total cash, total land cultivated, total due): use action="reply" and answer accurately in Bengali using the live accounting summary numbers.
            """.trimIndent()
        )
    }

    private fun createIntentModel(
        modelName: String,
        level: ThinkingLevel,
        systemInstructionText: String
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            responseMimeType = "application/json"
            responseSchema = intentSchema
            maxOutputTokens = 1024
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        },
        systemInstruction = content { text(systemInstructionText) }
    )

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary voice model timed out after ${PRIMARY_TIMEOUT_MS}ms; failing over", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary voice model hit transient failure; failing over", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun interpretTextWithGemini(
        userText: String,
        ratePerBigha: Double,
        pendingDraft: PendingLandEntryDraft?,
        entries: List<AccountingEntry>,
        fuelEntries: List<FuelEntry> = emptyList(),
        todayDate: String = BengaliFormatters.todayDateDdMmYyyy(),
        lastReferencedCustomer: String?,
        chatHistory: List<VoiceChatMessage>
    ): VoiceIntentAction {
        val knownCustomers = entries.map { it.ownerName.trim() }.filter { it.isNotBlank() }.distinct()
        val systemText = buildSystemPrompt(
            ratePerBigha = ratePerBigha,
            pendingDraft = pendingDraft,
            knownCustomers = knownCustomers,
            lastReferencedCustomer = lastReferencedCustomer,
            recentSummaries = buildCompactContextSummary(entries, fuelEntries, todayDate)
        ).parts.joinToString("\n") { (it as? com.google.firebase.ai.type.TextPart)?.text.orEmpty() }

        val primary = createIntentModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, systemText)
        val fallback = createIntentModel("gemini-4-hydrogen", ThinkingLevel.LOW, systemText)

        val recentChatText = chatHistory.takeLast(4).joinToString("\n") {
            val who = if (it.sender == VoiceSender.USER) "User" else "Assistant"
            "$who: ${it.text}"
        }
        val prompt = buildString {
            if (recentChatText.isNotBlank()) {
                append("Recent conversation:\n").append(recentChatText).append("\n\n")
            }
            append("Current user command: ").append(userText)
        }

        val jsonText = runWithFallback(primary, fallback) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        return parseIntentJson(jsonText, lastReferencedCustomer)
    }

    suspend fun interpretAudioWithGemini(
        audioBytes: ByteArray,
        mimeType: String = "audio/mp4",
        ratePerBigha: Double,
        pendingDraft: PendingLandEntryDraft?,
        entries: List<AccountingEntry>,
        fuelEntries: List<FuelEntry> = emptyList(),
        todayDate: String = BengaliFormatters.todayDateDdMmYyyy(),
        lastReferencedCustomer: String?,
        chatHistory: List<VoiceChatMessage> = emptyList()
    ): Pair<String, VoiceIntentAction> {
        val knownCustomers = entries.map { it.ownerName.trim() }.filter { it.isNotBlank() }.distinct()
        val audioSchema = Schema.obj(
            properties = mapOf(
                "transcript" to Schema.string(description = "Exact Bengali transcription of what the user spoke in the audio"),
                "action" to Schema.enumeration(
                    values = listOf(
                        "create_land_entry", "ask_cash_due", "resolve_pending_payment",
                        "create_trade_or_fuel", "collect_payment", "add_due_charge",
                        "add_land_to_customer", "query_dues", "generate_report",
                        "update_bigha_rate", "reply"
                    )
                ),
                "owner_name" to Schema.string(nullable = true),
                "bigha" to Schema.double(nullable = true),
                "katha" to Schema.double(nullable = true),
                "paid_amount" to Schema.double(nullable = true),
                "due_amount" to Schema.double(nullable = true),
                "total_amount" to Schema.double(nullable = true),
                "liters" to Schema.double(nullable = true),
                "rate_per_bigha" to Schema.double(nullable = true),
                "today_only" to Schema.boolean(nullable = true),
                "note" to Schema.string(nullable = true),
                "reply_text" to Schema.string()
            ),
            optionalProperties = listOf(
                "owner_name", "bigha", "katha", "paid_amount", "due_amount",
                "total_amount", "liters", "rate_per_bigha", "today_only", "note"
            )
        )

        val sysPrompt = buildSystemPrompt(
            ratePerBigha = ratePerBigha,
            pendingDraft = pendingDraft,
            knownCustomers = knownCustomers,
            lastReferencedCustomer = lastReferencedCustomer,
            recentSummaries = buildCompactContextSummary(entries, fuelEntries, todayDate)
        )

        fun audioModel(name: String, level: ThinkingLevel) = Firebase.ai.generativeModel(
            modelName = name,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = audioSchema
                maxOutputTokens = 1024
                thinkingConfig = thinkingConfig { thinkingLevel = level }
            },
            systemInstruction = sysPrompt
        )

        val primary = audioModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
        val fallback = audioModel("gemini-4-hydrogen", ThinkingLevel.LOW)

        val recentChatText = chatHistory.takeLast(4).joinToString("\n") {
            val who = if (it.sender == VoiceSender.USER) "User" else "Assistant"
            "$who: ${it.text}"
        }

        val inputContent = content {
            inlineData(audioBytes, mimeType)
            text(
                buildString {
                    if (recentChatText.isNotBlank()) {
                        append("Recent conversation context:\n").append(recentChatText).append("\n\n")
                    }
                    append("Listen carefully to the Bengali audio, transcribe it faithfully into Bengali script in 'transcript', and output the exact JSON action.")
                }
            )
        }

        val jsonText = runWithFallback(primary, fallback) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(inputContent).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        val json = JSONObject(jsonText)
        val transcript = json.optString("transcript").ifBlank { "ভয়েস কমান্ড" }
        var action = parseIntentJson(jsonText, lastReferencedCustomer)

        // Safety net: if Gemini returned generic reply despite transcript matching a structured command, rescue locally
        if (action is VoiceIntentAction.ConversationalReply && transcript.isNotBlank()) {
            val rescued = BengaliSpeechParser.tryParseFast(
                rawText = transcript,
                pendingDraft = pendingDraft,
                knownCustomers = knownCustomers,
                lastReferencedCustomer = lastReferencedCustomer
            )
            if (rescued != null) {
                action = rescued
            }
        }
        return transcript to action
    }

    private fun parseIntentJson(jsonText: String, lastReferencedCustomer: String?): VoiceIntentAction {
        val json = JSONObject(jsonText)
        val action = json.optString("action", "reply")
        val explicitOwner = json.optString("owner_name").takeIf { it.isNotBlank() && it != "null" }
        val contextualOwner = explicitOwner ?: lastReferencedCustomer
        val bigha = if (json.has("bigha") && !json.isNull("bigha")) json.optDouble("bigha", 0.0) else 0.0
        val katha = if (json.has("katha") && !json.isNull("katha")) json.optDouble("katha", 0.0) else 0.0
        val paid = if (json.has("paid_amount") && !json.isNull("paid_amount")) json.optDouble("paid_amount") else null
        val due = if (json.has("due_amount") && !json.isNull("due_amount")) json.optDouble("due_amount") else null
        val total = if (json.has("total_amount") && !json.isNull("total_amount")) json.optDouble("total_amount") else null
        val liters = if (json.has("liters") && !json.isNull("liters")) json.optDouble("liters", 0.0) else 0.0
        val rate = if (json.has("rate_per_bigha") && !json.isNull("rate_per_bigha")) json.optDouble("rate_per_bigha", 0.0) else 0.0
        val todayOnly = json.optBoolean("today_only", false)
        val note = json.optString("note").takeIf { it.isNotBlank() && it != "null" } ?: "ভয়েস এন্ট্রি"
        val replyText = json.optString("reply_text").ifBlank { "আপনার অনুরোধটি প্রক্রিয়া করা হয়েছে।" }

        return when (action) {
            "create_land_entry" -> {
                if (!explicitOwner.isNullOrBlank() && (bigha > 0.0 || katha > 0.0)) {
                    VoiceIntentAction.CreateLandEntry(
                        ownerName = explicitOwner,
                        bighaCount = bigha,
                        kathaCount = katha,
                        paidAmount = paid,
                        dueAmount = due,
                        totalOverride = total,
                        note = note
                    )
                } else {
                    VoiceIntentAction.ConversationalReply(replyText)
                }
            }
            "ask_cash_due" -> {
                if (!explicitOwner.isNullOrBlank() && (bigha > 0.0 || katha > 0.0)) {
                    VoiceIntentAction.AskCashAndDueForLand(
                        ownerName = explicitOwner,
                        bighaCount = bigha,
                        kathaCount = katha,
                        note = note
                    )
                } else {
                    VoiceIntentAction.ConversationalReply(replyText)
                }
            }
            "resolve_pending_payment" -> VoiceIntentAction.ResolvePendingLandPayment(
                paidAmount = paid,
                dueAmount = due
            )
            "create_trade_or_fuel" -> VoiceIntentAction.CreateTradeOrFuelEntry(
                amount = total ?: paid ?: 0.0,
                liters = liters,
                note = note
            )
            "collect_payment" -> VoiceIntentAction.CollectCustomerPayment(
                ownerName = contextualOwner,
                amount = paid ?: total ?: 0.0
            )
            "add_due_charge" -> VoiceIntentAction.AddDueChargeToCustomer(
                ownerName = contextualOwner,
                amount = due ?: total ?: 0.0
            )
            "add_land_to_customer" -> VoiceIntentAction.AddLandToCustomer(
                ownerName = contextualOwner,
                addedBigha = bigha,
                addedKatha = katha,
                paidAmount = paid ?: 0.0
            )
            // Keep explicitOwner ONLY (never pollute all-customer due checks with lastReferencedCustomer)
            "query_dues" -> VoiceIntentAction.QueryCustomerDues(ownerName = explicitOwner)
            "generate_report" -> VoiceIntentAction.GenerateReportOrInvoice(
                ownerName = explicitOwner,
                todayOnly = todayOnly
            )
            "update_bigha_rate" -> {
                if (rate > 0.0) VoiceIntentAction.UpdateBighaRate(rate)
                else VoiceIntentAction.ConversationalReply(replyText)
            }
            else -> VoiceIntentAction.ConversationalReply(replyText)
        }
    }

    private fun buildCompactContextSummary(
        entries: List<AccountingEntry>,
        fuelEntries: List<FuelEntry>,
        todayDate: String
    ): String {
        val todayEntries = entries.filter { BengaliFormatters.isSameDate(it.effectiveDate, todayDate) }
        val todayFuel = fuelEntries.filter { BengaliFormatters.isSameDate(it.effectiveDate, todayDate) }
        val totalAllAmount = entries.sumOf { it.totalAmount }.toLong()
        val totalAllPaid = entries.sumOf { it.paidAmount }.toLong()
        val totalAllDue = entries.sumOf { it.dueAmount }.toLong()
        val todayAmount = todayEntries.sumOf { it.totalAmount }.toLong()
        val todayPaid = todayEntries.sumOf { it.paidAmount }.toLong()
        val todayDue = todayEntries.sumOf { it.dueAmount }.toLong()
        val todayFuelCost = todayFuel.sumOf { it.costAmount }.toLong()

        val customerLines = if (entries.isEmpty()) {
            "No accounting entries yet."
        } else {
            CashMemoReportBuilder.buildCustomerDueSummaries(entries)
                .take(25)
                .joinToString("\n") {
                    "- ${it.ownerName}: জমি ${BengaliFormatters.formatBighaKatha(it.totalKatha)}, মোট ৳${it.totalAmount.toLong()}, নগদ ৳${it.totalPaid.toLong()}, বাকি ৳${it.totalDue.toLong()}"
                }
        }

        return buildString {
            append("Today ($todayDate): ${todayEntries.size}টি এন্ট্রি, মোট বিল ৳$todayAmount, নগদ ৳$todayPaid, বাকি ৳$todayDue, তেল/ট্রেড খরচ ৳$todayFuelCost\n")
            append("Overall: মোট ${entries.size}টি এন্ট্রি, সর্বমোট বিল ৳$totalAllAmount, মোট নগদ ৳$totalAllPaid, মোট বাকি ৳$totalAllDue\n")
            append("Customers:\n").append(customerLines)
        }
    }
}
