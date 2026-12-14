package com.example.utils

import com.example.data.local.OfflineCacheStore
import com.example.data.model.AccountingEntry
import com.example.data.repository.TractorRepository

data class CustomerDirectoryItem(
    val customerKey: String,
    val ownerName: String,
    val phone: String?,
    val entryCount: Int,
    val totalKatha: Double,
    val totalAmount: Double,
    val totalPaid: Double,
    val totalDue: Double,
    val latestDate: String
) {
    val hasDue: Boolean get() = totalDue > 0.0
    val isCashPaid: Boolean get() = totalDue <= 0.0
}

object CustomerDirectoryBuilder {
    fun buildCustomers(
        entries: List<AccountingEntry>,
        customerPhones: Map<String, String> = emptyMap()
    ): List<CustomerDirectoryItem> {
        return entries
            .groupBy { OfflineCacheStore.normalizeCustomerKey(it.ownerName) }
            .filterKeys { it.isNotBlank() }
            .map { (key, list) ->
                val displayName = list.firstOrNull { it.ownerName.isNotBlank() }?.ownerName?.trim().orEmpty()
                val resolvedPhone = list
                    .mapNotNull { entry ->
                        TractorRepository.sanitizeDialablePhone(entry.ownerPhone).takeIf { it.isNotBlank() }
                    }
                    .firstOrNull()
                    ?: TractorRepository.sanitizeDialablePhone(customerPhones[key]).takeIf { it.isNotBlank() }

                val totalDue = list.sumOf { it.dueAmount }.coerceAtLeast(0.0)
                CustomerDirectoryItem(
                    customerKey = key,
                    ownerName = displayName,
                    phone = resolvedPhone,
                    entryCount = list.size,
                    totalKatha = list.sumOf { it.kathaEquivalent },
                    totalAmount = list.sumOf { it.totalAmount },
                    totalPaid = list.sumOf { it.paidAmount },
                    totalDue = totalDue,
                    latestDate = list.firstOrNull()?.effectiveDate.orEmpty()
                )
            }
            .sortedWith(
                compareByDescending<CustomerDirectoryItem> { it.hasDue }
                    .thenByDescending { it.totalDue }
                    .thenByDescending { it.totalAmount }
            )
    }

    fun buildDialTelUriString(rawPhone: String?): String? {
        val clean = TractorRepository.sanitizeDialablePhone(rawPhone)
        return if (clean.isNotBlank()) "tel:$clean" else null
    }
}
