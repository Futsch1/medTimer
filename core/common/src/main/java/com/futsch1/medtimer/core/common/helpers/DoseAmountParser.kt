package com.futsch1.medtimer.core.common.helpers

import java.text.NumberFormat
import java.text.ParsePosition
import java.util.Locale

/** A parsed primary amount and its unit as written ("" if none could be recovered). */
data class DoseAmount(val amount: Double, val unit: String)

/** [unit] uses a comparison spelling; an empty string means no unit. */
data class UnitCount(val unit: String, val count: Int)

data class DoseUnitSummary(val units: List<UnitCount>, val unreadable: Int) {
    val consistent: Boolean get() = units.size <= 1
    val unit: String? get() = if (units.size == 1) units[0].unit else if (units.isEmpty()) "" else null
}

/** Locale-aware primary-amount parsing and unit recovery, without unit conversion. */
object DoseAmountParser {
    private val AMOUNT_PATTERN = Regex("""(?:\p{Nd}|[.,\u066B]\p{Nd})[.,\s\p{Nd}\u066B\u066C]*""")

    // NumberFormat is mutable and not thread-safe; do not share it with amount formatting.
    private val numberFormat = ThreadLocal.withInitial { NumberFormat.getNumberInstance() }

    /** Uses exactly the same primary-number interpretation as [parse], including partial locale parsing. */
    fun parseAmount(text: String?, format: NumberFormat? = null): Double? = parse(text, format)?.amount

    /**
     * Reads the first number anywhere in [text], accepting zero and however much the locale can parse.
     * Later numbers do not affect the amount. The unit is the following text up to another number or an
     * opening parenthesis, so "1 capsule (25 mg)" is read as one capsule. No unit conversions are guessed.
     */
    fun parse(text: String?, format: NumberFormat? = null): DoseAmount? {
        val input = text ?: return null
        val match = AMOUNT_PATTERN.find(input) ?: return null
        val number = match.value.replace(" ", "")
        val effectiveFormat = format ?: numberFormat.get() ?: return null
        val parsed = effectiveFormat.parse(number, ParsePosition(0)) ?: return null
        // Skip the entire numeric token even when the locale reads only part of it; its remainder is not a unit.
        val unit = input.substring(match.range.last + 1)
            .takeWhile { !it.isDigit() && it != '(' }
            .trimStart { it.isWhitespace() || it == '.' || it == ',' || it == '-' }
            .trimEnd()
        return DoseAmount(parsed.toDouble(), unit)
    }

    fun replacePrimaryAmount(text: String, amount: String): String? {
        val match = AMOUNT_PATTERN.find(text) ?: return null
        return text.replaceRange(match.range, amount + match.value.takeLastWhile(Char::isWhitespace))
    }

    /** Units are compared ignoring case. */
    fun key(unit: String): String = unit.lowercase(Locale.ROOT)

    /** Summarizes [amounts] in chronological order, most-used units first and ties in first-seen order. */
    fun summarize(amounts: List<String>): DoseUnitSummary {
        val parsed = amounts.map { parse(it) }
        val units = mutableListOf<MutableUnitCount>()
        for ((_, unit) in parsed.filterNotNull()) {
            val existing = units.firstOrNull { group ->
                group.forms.any { DoseUnitComparator.compare(it, unit) != null }
            }
            if (existing == null) {
                units += MutableUnitCount(unit, mutableListOf(unit), 1)
            } else {
                existing.unit = DoseUnitComparator.compare(existing.unit, unit)
                    ?: existing.forms.firstNotNullOfOrNull { DoseUnitComparator.compare(it, unit) }
                            ?: existing.unit
                existing.forms += unit
                existing.count++
            }
        }
        return DoseUnitSummary(
            units.sortedByDescending { it.count }.map { UnitCount(it.unit, it.count) },
            parsed.count { it == null }
        )
    }

    private data class MutableUnitCount(var unit: String, val forms: MutableList<String>, var count: Int)
}
