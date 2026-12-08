package tend.core

/** How one item's price compares with the current balance. Each item is independent. */
data class Coverage(
    /** 0..100, floored, so 99.9% never shows as 100%. */
    val percent: Int,
    val shortfallMinor: Long,
    /** Balance after this one hypothetical purchase; may be negative. */
    val remainingMinor: Long,
) {
    val affordable get() = shortfallMinor == 0L
}

/** Null when there is no positive price to compare with. */
fun coverage(priceMinor: Long?, balanceMinor: Long?): Coverage? {
    if (priceMinor == null || balanceMinor == null || priceMinor <= 0) return null
    val clamped = balanceMinor.coerceIn(0, priceMinor)
    return Coverage(
        percent = (clamped * 100 / priceMinor).toInt(),
        shortfallMinor = (priceMinor - balanceMinor).coerceAtLeast(0),
        remainingMinor = balanceMinor - priceMinor,
    )
}

/** Parses "2000", "2 000", "1999,99", "1999.99 zł" into minor units; null if not a price. */
fun parsePriceMinor(text: String): Long? {
    val cleaned = text.replace(Regex("[\\s\\u00A0]|zł|zl|pln", RegexOption.IGNORE_CASE), "").replace(',', '.')
    val m = Regex("^(\\d{1,9})(?:\\.(\\d{1,2}))?$").matchEntire(cleaned) ?: return null
    val cents = m.groupValues[2].padEnd(2, '0').ifEmpty { "00" }.toLong()
    return m.groupValues[1].toLong() * 100 + cents
}
