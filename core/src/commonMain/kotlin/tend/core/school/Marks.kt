package tend.core.school

import kotlin.math.ceil
import kotlin.math.floor
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus

/** Sum of value times weight and sum of weights: every average here comes from these two. */
data class Sums(val total: Double = 0.0, val weight: Double = 0.0) {
    val average: Double? get() = if (weight > 0) total / weight else null
    fun plus(value: Double, weight: Double) = Sums(total + value * weight, this.weight + weight)
}

/** A subject's average as the school counts it, and what it would give on the report card. */
data class SubjectMarks(
    val id: String,
    val name: String,
    val marks: List<Mark>,
    val sums: Sums,
    /** 1 to 6 from the thresholds, or null while nothing counts. */
    val predicted: Int?,
    /** What the teacher proposed or already gave for the report card. */
    val proposed: String?,
    val given: String?,
    /** The forecast is a whole grade lower than two weeks ago. */
    val falling: Boolean,
) {
    val average get() = sums.average
}

/** One way to reach a goal: [count] marks of [value]. */
data class Way(val value: Int, val count: Int)

/**
 * Averages and the report card forecast. The rules follow ha-librus-synergia (MIT): "+" and "-" as
 * the school set them, categories that do not count stay out (unless none does), the first semester counts its own
 * marks and the second the whole year. What a teacher gives is still the teacher's decision.
 */
object Marks {
    /** Averages for a 2, 3, 4, 5 and 6; common, but schools differ, so it is a setting. */
    val THRESHOLDS = listOf(1.75, 2.75, 3.75, 4.75, 5.5)
    const val HONOURS = 4.75

    /** "4+" as a number; null for "np", "bz", a bare plus and points. */
    fun number(value: String, g: Grading = Grading()): Double? {
        val v = value.trim()
        val shift = when { v.endsWith("+") -> g.plusValue; v.endsWith("-") -> -g.minusValue; else -> 0.0 }
        val base = (if (shift != 0.0 || v.endsWith("+") || v.endsWith("-")) v.dropLast(1) else v).replace(',', '.').toDoubleOrNull() ?: return null
        if (base == 0.0) return if (v == "0" && g.countZero) 0.0 else null
        return (base + shift).takeIf { it > 0 && it <= 6.5 }
    }

    /** As the school set it; where it set nothing ([Diary.ownAverages]), every number that was not corrected. */
    fun counts(d: Diary, m: Mark): Boolean = m.ordinary && number(m.value, d.gradingSystem) != null &&
        if (d.ownAverages) m.id !in d.corrected else d.gradeCategories[m.categoryId]?.countToAverage != false

    fun weight(d: Diary, m: Mark): Double = (d.gradeCategories[m.categoryId]?.weight ?: 1.0).let { if (d.ownAverages && it <= 0) 1.0 else it }

    fun sums(d: Diary, marks: List<Mark>): Sums = marks.filter { counts(d, it) }.fold(Sums()) { s, m -> s.plus(number(m.value, d.gradingSystem)!!, weight(d, m)) }

    fun semester(d: Diary, today: LocalDate): Int {
        val end = isoDay(d.schoolClass?.endFirstSemester)
        return if (end != null) (if (today <= end) 1 else 2) else d.grades.mapNotNull { it.semester }.maxOrNull() ?: 1
    }

    /** The semester worth opening: the new one only once it has a mark. */
    fun latest(d: Diary, today: LocalDate): Int = semester(d, today).let { s -> if (s == 2 && d.grades.none { it.semester == 2 }) 1 else s }

    fun predicted(average: Double, thresholds: List<Double> = THRESHOLDS): Int = 1 + thresholds.count { average + 1e-9 >= it }

    /** Every subject with a mark, by name. [semester] null is the whole year. */
    fun subjects(d: Diary, today: LocalDate, semester: Int?, thresholds: List<Double> = THRESHOLDS): List<SubjectMarks> {
        val ago = today.minus(DatePeriod(days = 14)).toString()
        return d.grades.filter { it.subjectId != null }.groupBy { it.subjectId!! }.map { (id, all) ->
            val own = all.filter { semester == null || it.semester == null || it.semester == semester }
            val marks = own.filter { it.ordinary }.sortedByDescending { it.addDate ?: "" }
            val sums = sums(d, marks)
            val now = sums.average?.let { predicted(it, thresholds) }
            val before = sums(d, marks.filter { (it.addDate ?: "").take(10) < ago }).average?.let { predicted(it, thresholds) }
            val last = all.filter { semester == null || semester == 2 || !it.isFinal && !it.isFinalProposition }
            fun official(test: (Mark) -> Boolean) = last.filter(test).maxByOrNull { it.addDate ?: "" }?.value
            val year = semester != 1
            SubjectMarks(
                id, d.subject(id), marks, sums, now,
                proposed = official { if (year) it.isFinalProposition else it.isSemesterProposition } ?: if (semester == 2) official { it.isSemesterProposition && it.semester == 2 } else null,
                given = official { if (year) it.isFinal else it.isSemester },
                falling = now != null && before != null && now < before,
            )
        }.filter { it.marks.isNotEmpty() || it.proposed != null || it.given != null }.sortedBy { it.name.lowercase() }
    }

    /** The forecast of the whole report card: given and proposed grades first, the forecast for the rest. */
    fun reportCard(subjects: List<SubjectMarks>): Double? =
        subjects.mapNotNull { s -> (s.given ?: s.proposed)?.let { number(it)?.let(::floor) } ?: s.predicted?.toDouble() }.takeIf { it.isNotEmpty() }?.average()

    /** The average after each mark, oldest first: the line of a chart. */
    fun history(d: Diary, marks: List<Mark>): List<Pair<String, Double>> {
        var s = Sums()
        return marks.filter { counts(d, it) && it.addDate != null }.sortedBy { it.addDate }.map { m ->
            s = s.plus(number(m.value, d.gradingSystem)!!, weight(d, m))
            m.addDate!!.take(10) to s.average!!
        }
    }

    /**
     * How to lift [sums] to [target] with marks of [weight]: the lowest single mark that is enough,
     * else the fewest sixes. Null when it is already there or no number of sixes can do it.
     */
    fun wayTo(sums: Sums, target: Double, weight: Double): Way? {
        val now = sums.average
        if (now != null && now + 1e-9 >= target || weight <= 0) return null
        for (v in 1..6) if (sums.plus(v.toDouble(), weight).average!! + 1e-9 >= target) return Way(v, 1)
        if (target >= 6) return null
        return Way(6, ceil((target * sums.weight - sums.total) / ((6 - target) * weight) - 1e-9).toInt().coerceAtLeast(1))
    }

    /** How many ones of [weight] drop the average below [floor]. */
    fun onesTo(sums: Sums, floor: Double, weight: Double): Int? =
        if (sums.average == null || floor <= 1 || weight <= 0) null else floor((sums.total - floor * sums.weight) / ((floor - 1) * weight) + 1e-9).toInt() + 1
}
