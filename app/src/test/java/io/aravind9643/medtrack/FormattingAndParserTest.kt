package io.aravind9643.medtrack

import io.aravind9643.core.format.formatClock
import io.aravind9643.medtrack.data.model.MedicationForm
import io.aravind9643.medtrack.feature.today.components.WeekDays
import io.aravind9643.medtrack.util.escapeCsvField
import io.aravind9643.medtrack.util.formatCooldownRemaining
import io.aravind9643.medtrack.util.formatDaysCsv
import io.aravind9643.medtrack.util.formatDaysSummary
import io.aravind9643.medtrack.util.formatDoseQuantity
import io.aravind9643.medtrack.util.formatExpiryLabel
import io.aravind9643.medtrack.util.formatTimesCsv
import io.aravind9643.medtrack.util.parseDaysCsv
import io.aravind9643.medtrack.util.parseTimesCsv
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class FormattingAndParserTest {

    @Test
    fun timesCsv_roundTripsAndSortsDistinct() {
        val parsed = parseTimesCsv("20:30, 08:00, invalid, 08:00, 13:15")
        assertEquals(
            listOf(LocalTime.of(8, 0), LocalTime.of(13, 15), LocalTime.of(20, 30)),
            parsed
        )
        assertEquals("08:00,13:15,20:30", formatTimesCsv(parsed))
    }

    @Test
    fun daysCsv_andSummary_formatProperly() {
        assertEquals("Every day", formatDaysSummary(listOf(1, 2, 3, 4, 5, 6, 7)))
        assertEquals("Weekdays", formatDaysSummary(listOf(5, 3, 1, 2, 4)))
        assertEquals("Weekends", formatDaysSummary(listOf(7, 6)))
        assertEquals("1,3,5", formatDaysCsv(listOf(5, 1, 3, 1, 9)))
        assertEquals(listOf(1, 3, 5), parseDaysCsv("1, 3, 5, 8, x"))
    }

    @Test
    fun formatDoseQuantity_handlesSingularAndPlural() {
        assertEquals("1 tablet", formatDoseQuantity(1.0, MedicationForm.TABLET))
        assertEquals("2 tablets", formatDoseQuantity(2.0, MedicationForm.TABLET))
        assertEquals("1.5 capsules", formatDoseQuantity(1.5, MedicationForm.CAPSULE))
        assertEquals("5 mL", formatDoseQuantity(5.0, MedicationForm.LIQUID))
    }

    @Test
    fun clock_formatsEdgeHoursIn12HourTime() {
        assertEquals("12:00 AM", formatClock(0, 0, is24Hour = false))
        assertEquals("12:30 PM", formatClock(12, 30, is24Hour = false))
        assertEquals("8:05 PM", formatClock(20, 5, is24Hour = false))
    }

    @Test
    fun expiryAndCooldown_formatAccurately() {
        val today = LocalDate.of(2026, 12, 28)
        assertNull(formatExpiryLabel(null, today))
        assertTrue(formatExpiryLabel(today.minusDays(2).toEpochDay(), today)!!.startsWith("Expired"))
        assertEquals("Expires today", formatExpiryLabel(today.toEpochDay(), today))
        assertTrue(formatExpiryLabel(today.plusDays(10).toEpochDay(), today)!!.startsWith("Expires in 10d"))
        assertEquals("Wait 2h 30m", formatCooldownRemaining(150 * 60_000L, 0L))
        assertEquals("Wait 45m", formatCooldownRemaining(45 * 60_000L, 0L))
    }

    @Test
    fun escapeCsvField_quotesCommasAndQuotes() {
        assertEquals("plain", escapeCsvField("plain"))
        assertEquals("\"with, comma\"", escapeCsvField("with, comma"))
        assertEquals("\"say \"\"hi\"\"\"", escapeCsvField("say \"hi\""))
    }
}
