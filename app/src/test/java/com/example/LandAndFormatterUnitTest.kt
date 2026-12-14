package com.example

import com.example.data.model.AccountingEntry
import com.example.data.model.GpsCoordinate
import com.example.ui.components.BengaliFormatters
import com.example.utils.LandGeometry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.TimeZone

class LandAndFormatterUnitTest {

    @Test
    fun gpsAreaCalculation_closesPolygonAndConvertsToKathaAndBigha() {
        // 1 Bigha = 20 Katha = 20 * 66.8901888 m² = 1337.803776 m² (side = 36.575999999999995 m)
        val sideMeters = kotlin.math.sqrt(20.0 * LandGeometry.SQ_METERS_PER_KATHA)
        val dLat = sideMeters / 111194.9266
        val dLng = sideMeters / (111194.9266 * kotlin.math.cos(Math.toRadians(23.8)))
        val points = listOf(
            GpsCoordinate(23.8, 90.4, 5f, 1000L),
            GpsCoordinate(23.8, 90.4 + dLng, 5f, 5000L),
            GpsCoordinate(23.8 + dLat, 90.4 + dLng, 5f, 9000L),
            GpsCoordinate(23.8 + dLat, 90.4, 5f, 13000L)
        )
        val metrics = LandGeometry.calculateMetrics(points)
        assertEquals(20.0, metrics.areaKatha, 0.25)
        assertEquals(1.0, metrics.areaBigha, 0.02)
        assertTrue(metrics.perimeterMeters > 140.0)
    }

    @Test
    fun bighaKathaFormatter_usesExact20KathaPerBighaRule() {
        assertEquals("0 কাঠা", BengaliFormatters.formatBighaKatha(0.0))
        assertEquals("2 কাঠা", BengaliFormatters.formatBighaKatha(2.0))
        assertEquals("1 বিঘা", BengaliFormatters.formatBighaKatha(20.0))
        assertEquals("1 বিঘা 5 কাঠা", BengaliFormatters.formatBighaKatha(25.0))
        assertEquals("2 বিঘা", BengaliFormatters.formatBighaKatha(40.0))
        assertEquals("1 বিঘা 6 কাঠা", BengaliFormatters.formatBighaKatha(26.0))
    }

    @Test
    fun accountingEntry_computesKathaEquivalentFromBighaAndKatha() {
        val oneBighaFiveKatha = AccountingEntry(
            id = "e1",
            ownerName = "Test",
            landAmount = 1.25,
            landUnit = "বিঘা",
            paymentDate = "25-11-2026"
        )
        assertEquals(25.0, oneBighaFiveKatha.kathaEquivalent, 0.01)

        val directKatha = AccountingEntry(
            id = "e2",
            ownerName = "Test 2",
            landAmount = 7.0,
            landUnit = "কাঠা",
            paymentDate = "25-11-2026"
        )
        assertEquals(7.0, directKatha.kathaEquivalent, 0.01)
    }

    @Test
    fun gpsFiltering_rejectsDuplicatesPoorAccuracyAndUnrealisticJumps() {
        val base = GpsCoordinate(23.8103, 90.4125, 6f, 10_000L)
        val existing = listOf(base)

        // Duplicate / stationary (< 2m)
        assertFalse(LandGeometry.shouldRecordPoint(GpsCoordinate(23.8103, 90.4125, 6f, 12_000L), existing))
        // Poor accuracy (> 55m)
        assertFalse(LandGeometry.shouldRecordPoint(GpsCoordinate(23.8106, 90.4128, 120f, 14_000L), existing))
        // Realistic tractor movement (~22m in 4s = ~5.5 m/s)
        assertTrue(LandGeometry.shouldRecordPoint(GpsCoordinate(23.8105, 90.4125, 6f, 14_000L), existing))
        // Unrealistic teleport jump (> 1km in 1s)
        assertFalse(LandGeometry.shouldRecordPoint(GpsCoordinate(23.8250, 90.4125, 6f, 11_000L), existing))
    }

    @Test
    fun datePickerMillis_doesNotShiftAcrossNegativeTimezones() {
        val prevTz = TimeZone.getDefault()
        try {
            val utcCal = java.util.Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                clear()
                set(2026, java.util.Calendar.NOVEMBER, 25, 0, 0, 0)
            }
            val utcMidnightNov25 = utcCal.timeInMillis
            TimeZone.setDefault(TimeZone.getTimeZone("America/Los_Angeles"))
            assertEquals("25-11-2026", BengaliFormatters.formatDateMillis(utcMidnightNov25))
            assertTrue(BengaliFormatters.isSameDate("২৫/১১/২০২৬", "25-11-2026"))
            assertEquals("25-11-2026", BengaliFormatters.normalizeDateDdMmYyyy("2026-11-25T14:00:00Z"))
            assertEquals("26-11-2026", BengaliFormatters.normalizeDateDdMmYyyy("26 Nov 2026"))
            assertEquals("27-11-2026", BengaliFormatters.shiftDateDdMmYyyy("26-11-2026", 1))
            assertEquals("25-11-2026", BengaliFormatters.shiftDateDdMmYyyy("26-11-2026", -1))
        } finally {
            TimeZone.setDefault(prevTz)
        }
    }

    @Test
    fun mainUiState_selectedDashboardDateIsolatesTotalsByDate() {
        val nov26Entry = AccountingEntry(
            id = "e26",
            ownerName = "রহিম",
            landAmount = 26.0,
            landUnit = "কাঠা",
            totalAmount = 1300.0,
            paidAmount = 1000.0,
            dueAmount = 300.0,
            paymentDate = "26 Nov 2026"
        )
        val nov27Entry = AccountingEntry(
            id = "e27",
            ownerName = "করিম",
            landAmount = 2.0,
            landUnit = "বিঘা",
            totalAmount = 2000.0,
            paidAmount = 1500.0,
            dueAmount = 500.0,
            paymentDate = "27-11-2026"
        )
        val fuel26 = com.example.data.model.FuelEntry(
            id = "f26",
            liters = 12.0,
            entryDate = "26-11-2026"
        )
        val fuel27 = com.example.data.model.FuelEntry(
            id = "f27",
            liters = 8.5,
            entryDate = "27-11-2026"
        )

        val stateNov26 = com.example.ui.viewmodel.MainUiState(
            accountingEntries = listOf(nov26Entry, nov27Entry),
            fuelEntries = listOf(fuel26, fuel27),
            todayDate = "26-11-2026",
            selectedDashboardDate = "26-11-2026"
        )
        assertEquals(26.0, stateNov26.todayTotalKatha, 0.01)
        assertEquals("1 বিঘা 6 কাঠা", BengaliFormatters.formatBighaKatha(stateNov26.todayTotalKatha))
        assertEquals(1300.0, stateNov26.todayTotalAmount, 0.01)
        assertEquals(1000.0, stateNov26.todayCashAmount, 0.01)
        assertEquals(300.0, stateNov26.todayDueAmount, 0.01)
        assertEquals(12.0, stateNov26.todayFuelLiters, 0.01)

        val stateNov27 = stateNov26.copy(
            selectedDashboardDate = "27-11-2026",
            isCustomDashboardDate = true
        )
        assertEquals(40.0, stateNov27.todayTotalKatha, 0.01)
        assertEquals("2 বিঘা", BengaliFormatters.formatBighaKatha(stateNov27.todayTotalKatha))
        assertEquals(2000.0, stateNov27.todayTotalAmount, 0.01)
        assertEquals(1500.0, stateNov27.todayCashAmount, 0.01)
        assertEquals(500.0, stateNov27.todayDueAmount, 0.01)
        assertEquals(8.5, stateNov27.todayFuelLiters, 0.01)
    }
}
