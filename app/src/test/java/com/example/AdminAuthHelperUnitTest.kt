package com.example

import com.example.data.repository.TractorRepository
import org.junit.Assert.assertEquals
import org.junit.Test

class AdminAuthHelperUnitTest {

    @Test
    fun emailAdminIdIsPreservedAndTrimmedLowercase() {
        assertEquals(
            "sourovstaris1@gmail.com",
            TractorRepository.normalizeAdminIdToEmail("  SourovStaris1@Gmail.com ")
        )
    }

    @Test
    fun plainAdminIdIsNormalizedToInternalDomain() {
        assertEquals(
            "admin.admin01@tractorbondhu.com",
            TractorRepository.normalizeAdminIdToEmail(" Admin01 ")
        )
        assertEquals(
            "admin.super_admin-1@tractorbondhu.com",
            TractorRepository.normalizeAdminIdToEmail("super_admin-1")
        )
    }

    @Test
    fun blankOrInvalidAdminIdReturnsEmptyString() {
        assertEquals("", TractorRepository.normalizeAdminIdToEmail("   "))
        assertEquals("", TractorRepository.normalizeAdminIdToEmail("###"))
    }
}
