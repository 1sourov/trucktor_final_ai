package com.example

import com.example.data.local.OfflineCacheStore
import com.example.data.model.AccountingEntry
import com.example.data.repository.TractorRepository
import com.example.utils.CustomerDirectoryBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CustomerDirectoryUnitTest {

    @Test
    fun `buildCustomers groups entries, marks due vs cash-paid, and sorts dues first`() {
        val entries = listOf(
            AccountingEntry(
                id = "1",
                ownerName = "রহিম মিয়া",
                ownerPhone = "০১৭১১-২২৩৩৪৪",
                landAmount = 2.0,
                landUnit = "বিঘা",
                totalAmount = 1000.0,
                paidAmount = 1000.0,
                dueAmount = 0.0,
                paymentStatus = "পরিশোধ",
                paymentDate = "10-12-2026"
            ),
            AccountingEntry(
                id = "2",
                ownerName = "রুবেল",
                ownerPhone = "",
                landAmount = 3.0,
                landUnit = "বিঘা",
                totalAmount = 1500.0,
                paidAmount = 500.0,
                dueAmount = 1000.0,
                paymentStatus = "বাকি",
                paymentDate = "11-12-2026"
            ),
            AccountingEntry(
                id = "3",
                ownerName = "রুবেল ",
                ownerPhone = null,
                landAmount = 1.0,
                landUnit = "বিঘা",
                totalAmount = 500.0,
                paidAmount = 500.0,
                dueAmount = 0.0,
                paymentStatus = "পরিশোধ",
                paymentDate = "12-12-2026"
            ),
            AccountingEntry(
                id = "4",
                ownerName = "করিম",
                ownerPhone = null,
                landAmount = 4.0,
                landUnit = "বিঘা",
                totalAmount = 2000.0,
                paidAmount = 0.0,
                dueAmount = 2000.0,
                paymentStatus = "বাকি",
                paymentDate = "12-12-2026"
            )
        )

        val phoneMap = mapOf(
            OfflineCacheStore.normalizeCustomerKey("রুবেল") to "01812345678"
        )

        val customers = CustomerDirectoryBuilder.buildCustomers(entries, phoneMap)
        assertEquals(3, customers.size)

        // Highest due first ("করিম" = 2000, then "রুবেল" = 1000), cash-paid ("রহিম মিয়া" = 0) last
        assertEquals("করিম", customers[0].ownerName)
        assertTrue(customers[0].hasDue)
        assertNull(customers[0].phone)

        assertEquals("রুবেল", customers[1].ownerName)
        assertTrue(customers[1].hasDue)
        assertEquals(2, customers[1].entryCount)
        assertEquals(2000.0, customers[1].totalAmount, 0.01)
        assertEquals(1000.0, customers[1].totalPaid, 0.01)
        assertEquals(1000.0, customers[1].totalDue, 0.01)
        assertEquals("01812345678", customers[1].phone)

        assertEquals("রহিম মিয়া", customers[2].ownerName)
        assertFalse(customers[2].hasDue)
        assertTrue(customers[2].isCashPaid)
        assertEquals("01711223344", customers[2].phone)
    }

    @Test
    fun `sanitizeDialablePhone and buildDialTelUriString handle Bengali digits and blank numbers`() {
        assertEquals("01712345678", TractorRepository.sanitizeDialablePhone("০১৭১২-৩৪৫ ৬৭৮"))
        assertEquals("+8801712345678", TractorRepository.sanitizeDialablePhone("+৮৮০১৭১২৩৪৫৬৭৮"))
        assertEquals("", TractorRepository.sanitizeDialablePhone(""))
        assertEquals("", TractorRepository.sanitizeDialablePhone("  "))
        assertEquals("", TractorRepository.sanitizeDialablePhone("ab"))

        assertEquals("tel:01712345678", CustomerDirectoryBuilder.buildDialTelUriString("০১৭১২ ৩৪৫৬৭৮"))
        assertNull(CustomerDirectoryBuilder.buildDialTelUriString(null))
        assertNull(CustomerDirectoryBuilder.buildDialTelUriString("   "))
    }
}
