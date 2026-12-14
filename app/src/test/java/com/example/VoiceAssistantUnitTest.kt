package com.example

import com.example.data.model.AccountingEntry
import com.example.ui.voice.BengaliSpeechParser
import com.example.ui.voice.BengaliSpeechTextFormatter
import com.example.ui.voice.CashMemoReportBuilder
import com.example.ui.voice.PendingLandEntryDraft
import com.example.ui.voice.VoiceIntentAction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceAssistantUnitTest {

    @Test
    fun landCultivationWithoutCashOrDueAsksCashAndDueQuestion() {
        val action = BengaliSpeechParser.tryParseFast(
            rawText = "রুবেলের ৫ বিঘা মাটি চাষ করা হয়েছে, এন্ট্রি করে দাও",
            pendingDraft = null,
            knownCustomers = listOf("রুবেল"),
            lastReferencedCustomer = null
        )
        assertTrue(action is VoiceIntentAction.AskCashAndDueForLand)
        val ask = action as VoiceIntentAction.AskCashAndDueForLand
        assertEquals("রুবেল", ask.ownerName)
        assertEquals(5.0, ask.bighaCount, 0.001)
        val autoTotal = CashMemoReportBuilder.calculateAutoTotal(ask.bighaCount, ask.kathaCount, 500.0)
        assertEquals(2500.0, autoTotal, 0.001)
    }

    @Test
    fun followUpCashComputesRemainingDueAutomatically() {
        val draft = PendingLandEntryDraft(
            ownerName = "রুবেল",
            bighaCount = 5.0,
            kathaCount = 0.0,
            ratePerBigha = 500.0,
            totalAmount = 2500.0,
            paymentDate = "13-12-2026"
        )
        val action = BengaliSpeechParser.tryParseFast(
            rawText = "১৫০০ টাকা নগদ",
            pendingDraft = draft,
            knownCustomers = listOf("রুবেল"),
            lastReferencedCustomer = "রুবেল"
        )
        assertTrue(action is VoiceIntentAction.ResolvePendingLandPayment)
        val resolve = action as VoiceIntentAction.ResolvePendingLandPayment
        val paid = requireNotNull(resolve.paidAmount)
        assertEquals(1500.0, paid, 0.01)
        val computedDue = draft.totalAmount - paid
        assertEquals(1000.0, computedDue, 0.01)
    }

    @Test
    fun followUpDueComputesPaidAutomatically() {
        val draft = PendingLandEntryDraft(
            ownerName = "রুবেল",
            bighaCount = 5.0,
            kathaCount = 0.0,
            ratePerBigha = 500.0,
            totalAmount = 2500.0,
            paymentDate = "13-12-2026"
        )
        val action = BengaliSpeechParser.tryParseFast(
            rawText = "বাকি ৫০০",
            pendingDraft = draft,
            knownCustomers = listOf("রুবেল"),
            lastReferencedCustomer = "রুবেল"
        )
        assertTrue(action is VoiceIntentAction.ResolvePendingLandPayment)
        val resolve = action as VoiceIntentAction.ResolvePendingLandPayment
        val due = requireNotNull(resolve.dueAmount)
        assertEquals(500.0, due, 0.01)
        assertEquals(2000.0, draft.totalAmount - due, 0.01)
    }

    @Test
    fun dailyTradeEntryParsesCorrectly() {
        val action = BengaliSpeechParser.tryParseFast(
            rawText = "আজকে ট্রেড এন্ট্রি হয়েছে ৫০০ টাকা",
            pendingDraft = null,
            knownCustomers = emptyList(),
            lastReferencedCustomer = null
        )
        assertTrue(action is VoiceIntentAction.CreateTradeOrFuelEntry)
        val trade = action as VoiceIntentAction.CreateTradeOrFuelEntry
        assertEquals(500.0, trade.amount, 0.01)
    }

    @Test
    fun queryCustomerDuesParsesCorrectly() {
        val action = BengaliSpeechParser.tryParseFast(
            rawText = "কার কার কত টাকা বাকি আছে?",
            pendingDraft = null,
            knownCustomers = listOf("রুবেল", "কামাল"),
            lastReferencedCustomer = null
        )
        assertTrue(action is VoiceIntentAction.QueryCustomerDues)
    }

    @Test
    fun collectCustomerPaymentParsesCorrectly() {
        val action = BengaliSpeechParser.tryParseFast(
            rawText = "রুবেলের নামে ৩০০ টাকা জমা করে দাও",
            pendingDraft = null,
            knownCustomers = listOf("রুবেল"),
            lastReferencedCustomer = "রুবেল"
        )
        assertTrue(action is VoiceIntentAction.CollectCustomerPayment)
        val pay = action as VoiceIntentAction.CollectCustomerPayment
        assertEquals("রুবেল", pay.ownerName)
        assertEquals(300.0, pay.amount, 0.01)
    }

    @Test
    fun addExtraLandToLastReferencedCustomerParsesCorrectly() {
        val action = BengaliSpeechParser.tryParseFast(
            rawText = "ওই কাস্টমারের আরও ২ বিঘা জমি অ্যাড করে দাও",
            pendingDraft = null,
            knownCustomers = listOf("রুবেল"),
            lastReferencedCustomer = "রুবেল"
        )
        assertTrue(action is VoiceIntentAction.AddLandToCustomer)
        val add = action as VoiceIntentAction.AddLandToCustomer
        assertEquals("রুবেল", add.ownerName)
        assertEquals(2.0, add.addedBigha, 0.01)
    }

    @Test
    fun todayReportCommandGeneratesTodayReportAction() {
        val action = BengaliSpeechParser.tryParseFast(
            rawText = "আজকের রিপোর্ট বানায় দাও",
            pendingDraft = null,
            knownCustomers = listOf("রুবেল"),
            lastReferencedCustomer = null
        )
        assertTrue(action is VoiceIntentAction.GenerateReportOrInvoice)
        val report = action as VoiceIntentAction.GenerateReportOrInvoice
        assertTrue(report.todayOnly)
    }

    @Test
    fun cashMemoReportGroupsByDateAndSumsTotals() {
        val entries = listOf(
            AccountingEntry(
                id = "1",
                ownerName = "রুবেল",
                landAmount = 5.0,
                landUnit = "বিঘা",
                bighaEquivalent = 5.0,
                ratePerBigha = 500.0,
                totalAmount = 2500.0,
                paidAmount = 2300.0,
                dueAmount = 200.0,
                paymentStatus = "বাকি",
                paymentDate = "12-12-2026"
            ),
            AccountingEntry(
                id = "2",
                ownerName = "কামাল",
                landAmount = 2.0,
                landUnit = "বিঘা",
                bighaEquivalent = 2.0,
                ratePerBigha = 500.0,
                totalAmount = 1000.0,
                paidAmount = 1000.0,
                dueAmount = 0.0,
                paymentStatus = "পরিশোধ",
                paymentDate = "12-12-2026"
            ),
            AccountingEntry(
                id = "3",
                ownerName = "রুবেল",
                landAmount = 2.0,
                landUnit = "বিঘা",
                bighaEquivalent = 2.0,
                ratePerBigha = 500.0,
                totalAmount = 1000.0,
                paidAmount = 500.0,
                dueAmount = 500.0,
                paymentStatus = "বাকি",
                paymentDate = "11-12-2026"
            )
        )

        val report = CashMemoReportBuilder.buildReport(
            title = "সকল হিসাব রিপোর্ট",
            entries = entries,
            driverName = "রহিম",
            driverCode = "TR-01",
            ratePerBigha = 500.0
        )
        assertEquals(3, report.totalEntryCount)
        assertEquals(4500.0, report.grandTotalAmount, 0.01)
        assertEquals(3800.0, report.totalPaidAmount, 0.01)
        assertEquals(700.0, report.totalDueAmount, 0.01)
        assertEquals(2, report.dayGroups.size)

        val day12 = report.dayGroups.find { it.date == "12-12-2026" }
        assertNotNull(day12)
        assertEquals(2, day12!!.entryCount)
        assertEquals(3500.0, day12.totalAmount, 0.01)

        val dues = CashMemoReportBuilder.buildCustomerDueSummaries(entries)
        assertEquals(1, dues.count { it.ownerName == "রুবেল" })
        assertEquals(700.0, dues.first { it.ownerName == "রুবেল" }.totalDue, 0.01)
    }

    @Test
    fun multiWordNameLandCultivationWithCashAndDueParsesAccurately() {
        val action = BengaliSpeechParser.tryParseFast(
            rawText = "আব্দুল করিমের নামে ৩ বিঘা মাটি চাষ করছি, নগদ ১০০০ টাকা বাকি ৫০০ টাকা",
            pendingDraft = null,
            knownCustomers = listOf("রুবেল"),
            lastReferencedCustomer = "রুবেল"
        )
        assertTrue(action is VoiceIntentAction.CreateLandEntry)
        val entry = action as VoiceIntentAction.CreateLandEntry
        assertEquals("আব্দুল করিম", entry.ownerName)
        assertEquals(3.0, entry.bighaCount, 0.01)
        assertEquals(1000.0, requireNotNull(entry.paidAmount), 0.01)
        assertEquals(500.0, requireNotNull(entry.dueAmount), 0.01)
    }

    @Test
    fun allCustomerDueQueryDoesNotLeakLastReferencedCustomer() {
        val action = BengaliSpeechParser.tryParseFast(
            rawText = "কার কাছে কত বাকি আছে?",
            pendingDraft = null,
            knownCustomers = listOf("রুবেল", "করিম"),
            lastReferencedCustomer = "রুবেল"
        )
        assertTrue(action is VoiceIntentAction.QueryCustomerDues)
        val query = action as VoiceIntentAction.QueryCustomerDues
        assertNull(query.ownerName)
    }

    @Test
    fun todayReportDoesNotLeakLastReferencedCustomer() {
        val action = BengaliSpeechParser.tryParseFast(
            rawText = "আজকের রিপোর্ট দেখাও",
            pendingDraft = null,
            knownCustomers = listOf("রুবেল"),
            lastReferencedCustomer = "রুবেল"
        )
        assertTrue(action is VoiceIntentAction.GenerateReportOrInvoice)
        val report = action as VoiceIntentAction.GenerateReportOrInvoice
        assertTrue(report.todayOnly)
        assertNull(report.ownerName)
    }

    @Test
    fun compoundBengaliNumbersAndSareNormalizeCorrectly() {
        val numbers = BengaliSpeechParser.extractAllNumbers("সাড়ে তিন বিঘা, নগদ এক হাজার পাঁচশো টাকা")
        assertEquals(listOf(3.5, 1500.0), numbers)
    }

    @Test
    fun speechTextFormatterStripsSymbolsForCleanTts() {
        val formatted = BengaliSpeechTextFormatter.formatForSpeech("মোট: ৳১,৫০০ • নগদ: ৳৫০০ | বাকি: ৳১,০০০")
        assertEquals("মোট: ১৫০০ টাকা , নগদ: ৫০০ টাকা , বাকি: ১০০০ টাকা", formatted)
    }
}
