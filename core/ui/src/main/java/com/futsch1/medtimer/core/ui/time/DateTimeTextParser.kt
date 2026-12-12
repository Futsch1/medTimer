package com.futsch1.medtimer.core.ui.time

import java.text.DateFormat
import java.text.ParsePosition
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.chrono.IsoChronology
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeFormatterBuilder
import java.time.format.DateTimeParseException
import java.time.format.FormatStyle
import java.time.format.ResolverStyle
import java.util.Locale
import java.util.TimeZone

/**
 * Parses text that [format] produced, such as a value copied from a field, back into a time.
 * Returns null unless the whole text, ignoring surrounding whitespace, is a time in [format].
 * Any kind of space matches any other, but a space in [format] has to be there: "8:05PM" does not match "h:mm a".
 * AM/PM markers match in any case. Bidirectional marks are ignored.
 */
internal fun parseLocalTime(text: String, format: DateFormat): LocalTime? = parseWhole(text, format)?.toLocalTime()

/**
 * Parses text that [format] or the short localized date format of [locale] produced back into a date.
 * Returns null unless the whole text, ignoring surrounding whitespace, is a valid date in one of these formats.
 * Any kind of space matches any other, but a space in the format has to be there. Bidirectional marks are ignored.
 */
internal fun parseLocalDate(text: String, format: DateFormat, locale: Locale): LocalDate? =
    parseWhole(text, format)?.toLocalDate() ?: parseShortLocalizedDate(text, locale)

/** [text] without bidirectional marks and with each run of spaces, including no-break spaces, replaced by one regular space. */
internal fun normalizeSpaces(text: String): String = text.replace(BIDI_MARKS, "").replace(SPACE_RUN, " ")

// Newer CLDR data puts a narrow no-break space before AM/PM; text from elsewhere usually has a plain space.
private val SPACE_RUN = Regex("[\\s\\u00A0\\u202F]+")
private val SPACE_VARIANTS = listOf(" ", "\u202F", "\u00A0")

// Left-to-right, right-to-left and Arabic letter marks, as in Arabic and Hebrew date patterns.
private val BIDI_MARKS = Regex("[\\u200E\\u200F\\u061C]")

private fun candidates(text: String): Sequence<String> {
    val normalized = normalizeSpaces(text).trim()
    return SPACE_VARIANTS.asSequence().map { normalized.replace(" ", it) }.distinct()
}

private fun parseWhole(text: String, format: DateFormat): LocalDateTime? {
    val strictFormat = (format.clone() as DateFormat).apply {
        isLenient = false
        // UTC has no DST gaps, so every wall-clock time parses and converts back unchanged.
        timeZone = TimeZone.getTimeZone("UTC")
        // A pattern that mixes kinds of spaces or holds bidirectional marks would match none of the candidates.
        if (this is SimpleDateFormat) applyPattern(normalizeSpaces(toPattern()))
    }
    return candidates(text)
        .firstNotNullOfOrNull { candidate ->
            val position = ParsePosition(0)
            strictFormat.parse(candidate, position)?.takeIf { position.index == candidate.length }
        }
        ?.toInstant()
        ?.atOffset(ZoneOffset.UTC)
        ?.toLocalDateTime()
}

private fun parseShortLocalizedDate(text: String, locale: Locale): LocalDate? {
    val pattern = DateTimeFormatterBuilder.getLocalizedDateTimePattern(FormatStyle.SHORT, null, IsoChronology.INSTANCE, locale)
    // STRICT rejects February 30 instead of moving it to February 28; it needs the proleptic year u, as y requires an era.
    val formatter = DateTimeFormatter.ofPattern(yearOfEraToYear(normalizeSpaces(pattern)), locale).withResolverStyle(ResolverStyle.STRICT)
    return candidates(text).firstNotNullOfOrNull { candidate ->
        try {
            LocalDate.parse(candidate, formatter)
        } catch (_: DateTimeParseException) {
            null
        }
    }
}

/** [pattern] with the year-of-era letter y replaced by the year letter u, outside quoted literals. */
private fun yearOfEraToYear(pattern: String): String {
    var quoted = false
    return pattern.map { char ->
        if (char == '\'') quoted = !quoted
        if (char == 'y' && !quoted) 'u' else char
    }.joinToString("")
}
