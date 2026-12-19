package tend.core

/** Structured's Replan: today's missed tasks move to the next free time, in their original order. */
object Replan {
    private const val DAY_END = 24 * 60

    /**
     * [missed] are (id, start, length) of unfinished tasks that ended before [nowMin]; [busy] are
     * (start, length) of the rest of today. Returns id to new start, or null when it no longer fits today.
     */
    fun place(missed: List<Triple<String, Int, Int>>, busy: List<Pair<Int, Int>>, nowMin: Int): List<Pair<String, Int?>> {
        val taken = busy.map { (s, len) -> s until s + maxOf(len, 1) }.toMutableList()
        var cursor = (nowMin + 4) / 5 * 5
        return missed.sortedBy { it.second }.map { (id, _, len) ->
            var at = cursor
            while (true) {
                val clash = taken.filter { it.first < at + maxOf(len, 1) && at < it.last + 1 }.maxOfOrNull { it.last + 1 } ?: break
                at = clash
            }
            if (at + len > DAY_END) return@map id to null
            taken += at until at + maxOf(len, 1)
            cursor = at + len
            id to at
        }
    }
}
