package com.droidisland.app.service

import org.junit.Assert.*
import org.junit.Test

class ExternalTimerDurationTest {
    @Test
    fun preservesValidColonDurationsAndPrefersThemToAddTimeControls() {
        assertEquals(0L, parseDurationMsFromText("Timer 00:00"))
        assertEquals(309_000L, parseDurationMsFromText("5:09"))
        assertEquals(3_723_000L, parseDurationMsFromText("Timer 1:02:03"))
        assertEquals(4_500_000L, parseDurationMsFromText("75:00"))
        assertEquals(62_000L, parseDurationMsFromText("01:02 +1 min"))
    }

    @Test
    fun rejectsEntireSignedColonCandidateWithoutReinterpretingItsSuffix() {
        for (text in listOf("-01:02:03", "+01:02:03", "−01:02:03", "－01:02:03", "﹣01:02:03", "- 01:02:03", "Timer−01:02:03", "-01:02:03 min")) {
            assertNull(text, parseDurationMsFromText(text))
        }
        assertEquals(300_000L, parseDurationMsFromText("Minuteur 5 min +01:00"))
        assertEquals(120_000L, parseDurationMsFromText("−01:02:03 • restant 2 min"))
    }

    @Test
    fun rejectsMalformedColonFieldsRatherThanAcceptingASuffix() {
        for (text in listOf("12:99", "1:60:00", "01:02:03:04", "123:45", "1:2")) {
            assertNull(text, parseDurationMsFromText(text))
        }
    }

    @Test
    fun acceptsEnglishFrenchAndAbbreviatedUnitDurations() {
        assertEquals(7_384_000L, parseDurationMsFromText("2 heures 3 minutes 4 secondes"))
        assertEquals(7_384_000L, parseDurationMsFromText("2 hours 3 mins 4 secs"))
        assertEquals(4_800_000L, parseDurationMsFromText("1h 20 min"))
        assertEquals(90_000L, parseDurationMsFromText("1 mn 30\u202fs"))
    }

    @Test
    fun signedUnitGroupDoesNotLeaveAFalseUnsignedRemainder() {
        for (text in listOf("-12 min", "−1 h 20 min", "+1 h et 30 min", "− 2 minutes 4 secondes", "-01:02:03 5 min")) {
            assertNull(text, parseDurationMsFromText(text))
        }
        assertEquals(300_000L, parseDurationMsFromText("5 min +1 min"))
        assertEquals(300_000L, parseDurationMsFromText("5 min • −1 min"))
    }

    @Test
    fun rejectsUncheckedArithmeticAndPartialDecimalValues() {
        for (text in listOf("9223372036854775807 s", "9223372036854775807 h", "999999999999999999999 h", "1 h 999999999999999999999 s", "1.5 min", "1,5 min")) {
            assertNull(text, parseDurationMsFromText(text))
        }
    }
}
