package com.futsch1.medtimer.core.ui.time

import org.junit.Test
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DateTimeTextParserTest {

    private fun DateFormat.formatInUtc(date: Date): String = (clone() as DateFormat).apply { timeZone = UTC }.format(date)

    private fun DateFormat.formatTime(time: LocalTime): String = formatInUtc(Date.from(time.atDate(LocalDate.EPOCH).toInstant(ZoneOffset.UTC)))

    private fun DateFormat.formatDate(date: LocalDate): String = formatInUtc(Date.from(date.atStartOfDay().toInstant(ZoneOffset.UTC)))

    @Test
    fun `formatted times parse back in 24-hour and 12-hour locales`() {
        for (locale in listOf(Locale.GERMANY, Locale.FRANCE, Locale.US, Locale.UK, Locale.JAPAN, Locale.KOREA, Locale.forLanguageTag("pl"))) {
            val format = DateFormat.getTimeInstance(DateFormat.SHORT, locale)
            for (time in TIMES) {
                assertEquals(time, parseLocalTime(format.formatTime(time), format), "$locale $time")
            }
        }
    }

    @Test
    fun `a time parses with any kind of space before the AM or PM marker`() {
        val format = SimpleDateFormat("h:mm\u202Fa", Locale.US)

        for (space in listOf(" ", "\u202F", "\u00A0", "  ")) {
            assertEquals(LocalTime.of(20, 5), parseLocalTime("8:05${space}PM", format), "space ${space.codePoints().toArray().toList()}")
        }
    }

    @Test
    fun `a time pattern with a plain space accepts a narrow no-break space`() {
        assertEquals(LocalTime.of(8, 5), parseLocalTime("8:05\u202FAM", SimpleDateFormat("h:mm a", Locale.US)))
    }

    @Test
    fun `AM and PM markers parse in any case`() {
        val format = SimpleDateFormat("h:mm a", Locale.US)

        assertEquals(LocalTime.of(20, 5), parseLocalTime("8:05 pm", format))
        assertEquals(LocalTime.of(8, 5), parseLocalTime("8:05 Am", format))
    }

    @Test
    fun `surrounding whitespace is ignored`() {
        assertEquals(LocalTime.of(8, 5), parseLocalTime(" \t08:05\n", SimpleDateFormat("HH:mm", Locale.GERMANY)))
    }

    @Test
    fun `text that is not exactly a time does not parse`() {
        val twentyFourHour = SimpleDateFormat("HH:mm", Locale.GERMANY)
        val twelveHour = SimpleDateFormat("h:mm a", Locale.US)

        assertNull(parseLocalTime("8:30xyz", twentyFourHour))
        assertNull(parseLocalTime("08:30 12.01.2026", twentyFourHour))
        assertNull(parseLocalTime("25:00", twentyFourHour))
        assertNull(parseLocalTime("8", twentyFourHour))
        assertNull(parseLocalTime("", twentyFourHour))
        assertNull(parseLocalTime("Vitamin X", twentyFourHour))
        assertNull(parseLocalTime("8:30", twelveHour))
        assertNull(parseLocalTime("8:30 PMx", twelveHour))
    }

    @Test
    fun `formatted dates parse back`() {
        for (locale in listOf(Locale.GERMANY, Locale.US, Locale.UK, Locale.JAPAN, Locale.forLanguageTag("bg"), Locale.forLanguageTag("hu"))) {
            val format = DateFormat.getDateInstance(DateFormat.SHORT, locale)
            assertEquals(DATE, parseLocalDate(format.formatDate(DATE), format, locale), "$locale")
        }
    }

    @Test
    fun `a date parses with any kind of space`() {
        val format = SimpleDateFormat("d MMM y", Locale.US)

        assertEquals(DATE, parseLocalDate("8\u00A0Jan\u202F2026", format, Locale.US))
    }

    @Test
    fun `a date in the short localized format parses when the field format does not match`() {
        val format = SimpleDateFormat("yyyy-MM-dd", Locale.GERMANY)

        assertEquals(DATE, parseLocalDate("08.01.26", format, Locale.GERMANY))
        assertEquals(DATE, parseLocalDate(" 2026-01-08 ", format, Locale.GERMANY))
    }

    @Test
    fun `text that is not exactly a date does not parse`() {
        val format = SimpleDateFormat("d.M.y", Locale.GERMANY)

        assertNull(parseLocalDate("08.01.26xyz", format, Locale.GERMANY))
        assertNull(parseLocalDate("32.01.26", format, Locale.GERMANY))
        assertNull(parseLocalDate("08:05", format, Locale.GERMANY))
        assertNull(parseLocalDate("", format, Locale.GERMANY))
    }

    @Test
    fun `an invalid day does not parse instead of moving to the last day of the month`() {
        val format = SimpleDateFormat("yyyy-MM-dd", Locale.GERMANY)

        assertNull(parseLocalDate("30.02.26", format, Locale.GERMANY))
        assertNull(parseLocalDate("2/30/26", format, Locale.US))
        assertEquals(LocalDate.of(2028, 2, 29), parseLocalDate("29.02.28", format, Locale.GERMANY))
    }

    @Test
    fun `bidirectional marks in the text or the pattern are ignored`() {
        val format = SimpleDateFormat("d\u200F/M\u200F/y", Locale.US)

        assertEquals(DATE, parseLocalDate("8/1/2026", format, Locale.US))
        assertEquals(DATE, parseLocalDate("\u200F8\u200F/1\u061C/2026\u200E", format, Locale.US))
    }

    @Test
    fun `a time without the space before the AM or PM marker does not parse`() {
        assertNull(parseLocalTime("8:05PM", SimpleDateFormat("h:mm a", Locale.US)))
    }

    @Test
    fun `normalizing spaces replaces each run of spaces with one plain space`() {
        assertEquals("8:05 PM", normalizeSpaces("8:05\u202FPM"))
        assertEquals("1 Jan 2026", normalizeSpaces("1\u00A0Jan \u202F2026"))
        assertEquals("8/1/2026", normalizeSpaces("\u200F8/1\u061C/2026\u200E"))
    }

    private companion object {
        val UTC: TimeZone = TimeZone.getTimeZone("UTC")
        val TIMES = listOf(LocalTime.MIDNIGHT, LocalTime.of(8, 5), LocalTime.NOON, LocalTime.of(12, 30), LocalTime.of(20, 5), LocalTime.of(23, 59))
        val DATE: LocalDate = LocalDate.of(2026, 1, 8)
    }
}
