package com.droidisland.app.island.quicktools

import java.math.BigDecimal
import java.math.RoundingMode

internal data class QuickDiscount(
    val total: BigDecimal,
    val savings: BigDecimal,
)

internal data class QuickSplit(
    val lowerShare: BigDecimal,
    val lowerCount: Int,
    val higherShare: BigDecimal,
    val higherCount: Int,
)

private val amountPattern = Regex("(?:[0-9]{1,9}|[0-9]{1,3}(?:[ \u00a0\u202f][0-9]{3}){1,2})(?:[.,][0-9]{1,2})?")
private val percentagePattern = Regex("[0-9]{1,3}(?:[.,][0-9]{1,4})?")
private val peoplePattern = Regex("[0-9]{1,4}")

private fun parseAmount(raw: String): BigDecimal? {
    val value = raw.trim()
    if (!amountPattern.matches(value)) return null
    return value.filterNot(Char::isWhitespace).replace(',', '.').toBigDecimalOrNull()
}

internal fun discountResult(
    amount: String,
    percentage: String,
): QuickDiscount? {
    val price = parseAmount(amount)?.setScale(2) ?: return null
    val pctText = percentage.trim()
    if (!percentagePattern.matches(pctText)) return null
    val pct = pctText.replace(',', '.').toBigDecimalOrNull() ?: return null
    if (pct > BigDecimal("100")) return null
    val savings = price.multiply(pct.movePointLeft(2)).setScale(2, RoundingMode.HALF_UP)
    return QuickDiscount(price - savings, savings)
}

internal fun splitResult(
    amount: String,
    people: String,
): QuickSplit? {
    val price = parseAmount(amount) ?: return null
    val peopleText = people.trim()
    if (!peoplePattern.matches(peopleText)) return null
    val count = peopleText.toIntOrNull()?.takeIf { it in 1..1000 } ?: return null
    val cents = price.movePointRight(2).longValueExact()
    val base = cents / count
    val remainder = (cents % count).toInt()
    return QuickSplit(
        lowerShare = BigDecimal.valueOf(base, 2),
        lowerCount = count - remainder,
        higherShare = BigDecimal.valueOf(base + if (remainder != 0) 1 else 0, 2),
        higherCount = remainder,
    )
}
