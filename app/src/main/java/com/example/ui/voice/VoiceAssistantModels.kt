package com.example.ui.voice

import com.example.data.model.AccountingEntry
import com.example.data.model.FuelEntry
import com.example.ui.components.BengaliFormatters
import java.util.UUID
import kotlin.math.roundToLong

enum class VoiceSender {
    USER,
    ASSISTANT
}

data class InvoiceDayGroup(
    val date: String,
    val entryCount: Int,
    val totalKatha: Double,
    val totalAmount: Double,
    val paidAmount: Double,
    val dueAmount: Double,
    val entries: List<AccountingEntry>
)

data class CashMemoReport(
    val id: String = UUID.randomUUID().toString(),
    val invoiceNumber: String,
    val title: String,
    val customerFilter: String? = null,
    val dateRangeLabel: String,
    val generatedAtLabel: String,
    val driverName: String,
    val driverCode: String,
    val ratePerBigha: Double,
    val dayGroups: List<InvoiceDayGroup>,
    val fuelEntries: List<FuelEntry> = emptyList(),
    val totalEntryCount: Int,
    val totalKatha: Double,
    val grandTotalAmount: Double,
    val totalPaidAmount: Double,
    val totalDueAmount: Double,
    val totalTradeOrFuelAmount: Double = 0.0
)

data class CustomerDueSummary(
    val ownerName: String,
    val entryCount: Int,
    val totalKatha: Double,
    val totalAmount: Double,
    val totalPaid: Double,
    val totalDue: Double
)

data class PendingLandEntryDraft(
    val ownerName: String,
    val bighaCount: Double,
    val kathaCount: Double,
    val ratePerBigha: Double,
    val totalAmount: Double,
    val paymentDate: String,
    val note: String = ""
) {
    val totalKatha: Double get() = (bighaCount * 20.0) + kathaCount
}

data class TopEntryNotificationBanner(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val subtitle: String,
    val report: CashMemoReport,
    val createdAtMs: Long = System.currentTimeMillis()
)

data class VoiceChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val sender: VoiceSender,
    val text: String,
    val timestampLabel: String = BengaliFormatters.nowTimeFormatted(),
    val report: CashMemoReport? = null,
    val isError: Boolean = false
)

sealed interface VoiceIntentAction {
    data class CreateLandEntry(
        val ownerName: String,
        val bighaCount: Double,
        val kathaCount: Double,
        val paidAmount: Double?,
        val dueAmount: Double?,
        val totalOverride: Double?,
        val note: String = "ভয়েস এন্ট্রি"
    ) : VoiceIntentAction

    data class AskCashAndDueForLand(
        val ownerName: String,
        val bighaCount: Double,
        val kathaCount: Double,
        val note: String = "ভয়েস এন্ট্রি"
    ) : VoiceIntentAction

    data class ResolvePendingLandPayment(
        val paidAmount: Double?,
        val dueAmount: Double?,
        val allPaid: Boolean = false,
        val allDue: Boolean = false
    ) : VoiceIntentAction

    data class CreateTradeOrFuelEntry(
        val amount: Double,
        val liters: Double = 0.0,
        val note: String
    ) : VoiceIntentAction

    data class CollectCustomerPayment(
        val ownerName: String?,
        val amount: Double
    ) : VoiceIntentAction

    data class AddDueChargeToCustomer(
        val ownerName: String?,
        val amount: Double
    ) : VoiceIntentAction

    data class AddLandToCustomer(
        val ownerName: String?,
        val addedBigha: Double,
        val addedKatha: Double,
        val paidAmount: Double = 0.0
    ) : VoiceIntentAction

    data class QueryCustomerDues(
        val ownerName: String? = null
    ) : VoiceIntentAction

    data class GenerateReportOrInvoice(
        val ownerName: String? = null,
        val todayOnly: Boolean = false
    ) : VoiceIntentAction

    data class UpdateBighaRate(
        val newRate: Double
    ) : VoiceIntentAction

    data class ConversationalReply(
        val replyText: String
    ) : VoiceIntentAction
}

object CashMemoReportBuilder {
    fun buildReport(
        title: String,
        entries: List<AccountingEntry>,
        fuelEntries: List<FuelEntry> = emptyList(),
        customerFilter: String? = null,
        dateRangeLabel: String = "সকল তারিখ",
        driverName: String,
        driverCode: String,
        ratePerBigha: Double
    ): CashMemoReport {
        val grouped = entries
            .groupBy { it.effectiveDate.ifBlank { BengaliFormatters.todayDateDdMmYyyy() } }
            .entries
            .sortedByDescending { BengaliFormatters.parseDateMillis(it.key) ?: 0L }
            .map { (date, dayEntries) ->
                InvoiceDayGroup(
                    date = date,
                    entryCount = dayEntries.size,
                    totalKatha = dayEntries.sumOf { it.kathaEquivalent },
                    totalAmount = dayEntries.sumOf { it.totalAmount },
                    paidAmount = dayEntries.sumOf { it.paidAmount },
                    dueAmount = dayEntries.sumOf { it.dueAmount },
                    entries = dayEntries
                )
            }

        val invoiceSuffix = (System.currentTimeMillis() % 10000L).toString().padStart(4, '0')
        val compactDate = BengaliFormatters.todayDateDdMmYyyy().replace("-", "")

        return CashMemoReport(
            invoiceNumber = "TB-$compactDate-$invoiceSuffix",
            title = title,
            customerFilter = customerFilter,
            dateRangeLabel = dateRangeLabel,
            generatedAtLabel = "${BengaliFormatters.todayDateDdMmYyyy()} • ${BengaliFormatters.nowTimeFormatted()}",
            driverName = driverName.ifBlank { "ড্রাইভার" },
            driverCode = driverCode.ifBlank { "TR-01" },
            ratePerBigha = ratePerBigha,
            dayGroups = grouped,
            fuelEntries = fuelEntries,
            totalEntryCount = entries.size,
            totalKatha = entries.sumOf { it.kathaEquivalent },
            grandTotalAmount = entries.sumOf { it.totalAmount },
            totalPaidAmount = entries.sumOf { it.paidAmount },
            totalDueAmount = entries.sumOf { it.dueAmount },
            totalTradeOrFuelAmount = fuelEntries.sumOf { it.costAmount }
        )
    }

    fun buildCustomerDueSummaries(entries: List<AccountingEntry>): List<CustomerDueSummary> {
        return entries
            .groupBy { it.ownerName.trim() }
            .filterKeys { it.isNotBlank() }
            .map { (name, list) ->
                CustomerDueSummary(
                    ownerName = name,
                    entryCount = list.size,
                    totalKatha = list.sumOf { it.kathaEquivalent },
                    totalAmount = list.sumOf { it.totalAmount },
                    totalPaid = list.sumOf { it.paidAmount },
                    totalDue = list.sumOf { it.dueAmount }
                )
            }
            .sortedByDescending { it.totalDue }
    }

    fun calculateAutoTotal(bighaCount: Double, kathaCount: Double, ratePerBigha: Double): Double {
        val totalKatha = (bighaCount.coerceAtLeast(0.0) * 20.0) + kathaCount.coerceAtLeast(0.0)
        val bighaEquivalent = totalKatha / 20.0
        return (bighaEquivalent * ratePerBigha).roundToLong().toDouble()
    }
}
