package tend.core

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus

/**
 * One order for every list and widget: the priority the owner set, raised by a close deadline.
 * The row shows the deadline, so a raised task explains itself.
 */
object TaskOrder {
    /** 1 (first) to 4. Due today or late counts as 1, due within two days as at least 2. */
    fun rank(t: Task, today: LocalDate): Int {
        val due = t.deadline?.let(LocalDate::parse) ?: return t.priority
        return when {
            due <= today -> 1
            due <= today.plus(2, DateTimeUnit.DAY) -> minOf(t.priority, 2)
            else -> t.priority
        }
    }

    fun by(today: LocalDate): Comparator<Task> =
        compareBy<Task>({ rank(it, today) }, { it.deadline ?: "9999" }).thenByDescending { it.createdAt }
}

/** "Co teraz?": which open task to do now, given the time left before the next thing on the line. */
object NextUp {
    private const val SOON_DAYS = 7

    /**
     * Open tasks without an hour, best first: those that fit into [freeMin] (null = the rest of the
     * day), then by [TaskOrder]. Ideas (no day, priority or close deadline) come only when nothing
     * else is left.
     */
    fun candidates(tasks: List<Pair<String, Task>>, today: LocalDate, freeMin: Int?): List<Pair<String, Task>> {
        val open = tasks.filter { (_, t) ->
            t.completedAt == null && t.repeat == null && t.seriesId == null && t.parentId == null &&
                (t.plannedDate == null || LocalDate.parse(t.plannedDate) <= today) &&
                // Something later today already has its hour.
                !(t.plannedTime != null && t.plannedDate == today.toString())
        }
        val near = today.plus(SOON_DAYS, DateTimeUnit.DAY)
        val pressing = open.filter { (_, t) -> t.plannedDate != null || t.priority < 4 || t.deadline?.let(LocalDate::parse)?.let { it <= near } == true }
        val order = TaskOrder.by(today)
        return pressing.ifEmpty { open }.sortedWith(
            compareBy<Pair<String, Task>>({ !fits(it.second, freeMin) }, { TaskOrder.rank(it.second, today) }, { it.second.plannedDate == null })
                .thenComparator { a, b -> order.compare(a.second, b.second) },
        )
    }

    fun fits(t: Task, freeMin: Int?): Boolean = freeMin == null || (t.durationMin ?: 0) <= freeMin

    /** Today at a glance: [lead] runs now ([running]) or comes next, [rest] is what else is open. */
    data class Glance(val lead: Pair<String, Task>?, val running: Boolean, val rest: List<Pair<String, Task>>)

    /**
     * The widget's day at [minute]: first what is still ahead on the line, then what has no hour or
     * has missed it, by [TaskOrder]. School that is over is gone, there is nothing left to do about it.
     */
    fun glance(tasks: List<Pair<String, Task>>, today: LocalDate, minute: Int): Glance {
        fun start(t: Task) = School.minutes(t.plannedTime!!)
        fun end(t: Task) = start(t) + maxOf(t.durationMin ?: 0, 1)
        val date = today.toString()
        val (timed, loose) = tasks.filter { (_, t) ->
            t.completedAt == null && t.repeat == null && t.parentId == null && (t.plannedDate == date || t.plannedDate == null && t.deadline?.let { it <= date } == true)
        }.partition { it.second.plannedTime != null }
        val (ahead, missed) = timed.filterNot { (School.isBlock(it.first) || School.isManual(it.second)) && end(it.second) <= minute }.sortedBy { start(it.second) }.partition { end(it.second) > minute }
        val lead = ahead.lastOrNull { start(it.second) <= minute } ?: ahead.firstOrNull()
        val order = TaskOrder.by(today)
        return Glance(lead, lead != null && start(lead.second) <= minute, ahead.filter { it != lead } + (missed + loose).sortedWith { a, b -> order.compare(a.second, b.second) })
    }
}
