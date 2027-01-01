package io.github.eapzzz.tend.data

import java.time.LocalDate
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.serialization.KSerializer
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.JsonObject
import tend.core.DayFeed
import tend.core.Game
import tend.core.GameStatus
import tend.core.Kind
import tend.core.AppPrefs
import tend.core.Change
import tend.core.Recurrence
import tend.core.School
import tend.core.Scope
import tend.core.Stored
import kotlinx.datetime.toKotlinLocalDate
import tend.core.PREFS_ID
import tend.core.Project
import tend.core.Rhythm
import tend.core.RhythmEvent
import tend.core.SyncRecord
import tend.core.Task
import tend.core.TendJson
import tend.core.Wish
import tend.core.foldPl
import tend.core.linkedEventId
import tend.core.occurrenceId

data class Entry<T>(val id: String, val updatedAt: Long, val value: T)

/**
 * Open and finished rows come from two queries that do not arrive together, so for a moment one
 * task can be in both; the newer row is the true one. Lists crash on two rows with one id.
 */
fun <T> List<Entry<T>>.newest(): List<Entry<T>> = groupBy { it.id }.values.map { same -> same.maxBy { it.updatedAt } }

/** School days as read-only blocks for the line; they never touch the database. */
fun DayFeed?.blocks(on: Boolean): List<Entry<Task>> =
    if (!on) emptyList() else this?.school.orEmpty().mapNotNull { d -> School.block(d)?.let { (id, t) -> Entry(id, 0, t) } }

/** Local-first data access. Every write lands in Room immediately and is marked dirty for sync. */
class Repo(private val dao: RecordDao, scope: CoroutineScope, private val onChange: () -> Unit) {
    private fun now() = System.currentTimeMillis()
    private fun newId() = UUID.randomUUID().toString()

    private fun <T> flow(source: Flow<List<RecordEntity>>, s: KSerializer<T>, scope: CoroutineScope): StateFlow<List<Entry<T>>> =
        // A record this app version cannot read is skipped rather than crashing every list.
        source.map { rows -> decode(rows, s) }
            // Any write wakes every list, so reading them must not hold up the frame.
            .flowOn(Dispatchers.Default).stateIn(scope, SharingStarted.Eagerly, emptyList())

    val tasks = flow(dao.active(Kind.TASK), Task.serializer(), scope)
    val doneTasks = flow(dao.done(Kind.TASK, 1000), Task.serializer(), scope)
    val projects = flow(dao.all(Kind.PROJECT), Project.serializer(), scope)
    val rhythms = flow(dao.all(Kind.RHYTHM), Rhythm.serializer(), scope)
    val events = flow(dao.all(Kind.RHYTHM_EVENT), RhythmEvent.serializer(), scope)
    val wishes = flow(dao.active(Kind.WISH), Wish.serializer(), scope)
    val bought = flow(dao.done(Kind.WISH, 50), Wish.serializer(), scope)
    val games = flow(dao.all(Kind.GAME), Game.serializer(), scope)
    /** Preferences shared with the other devices; defaults until the record exists. */
    val prefs: StateFlow<AppPrefs> = flow(dao.all(Kind.PREFS), AppPrefs.serializer(), scope)
        .map { rows -> rows.firstOrNull { it.id == PREFS_ID }?.value ?: AppPrefs() }
        .stateIn(scope, SharingStarted.Eagerly, AppPrefs())

    /** Stored occurrences, tombstones as null tasks, so virtual ones are not shown twice. */
    val stored: StateFlow<List<Stored>> = dao.occurrences()
        .map { rows -> rows.mapNotNull { r -> if (r.deleted) Stored(r.id, null) else runCatching { Stored(r.id, TendJson.decodeFromString(Task.serializer(), r.data)) }.getOrNull() } }
        .flowOn(Dispatchers.Default).stateIn(scope, SharingStarted.Eagerly, emptyList())

    /** Active tasks as shown for [from]..[to]: series templates replaced by their occurrences. */
    fun expand(tasks: List<Entry<Task>>, stored: List<Stored>, from: java.time.LocalDate, to: java.time.LocalDate): List<Entry<Task>> {
        val (templates, plain) = tasks.partition { it.value.repeat != null }
        val virtual = templates.flatMap { t ->
            val mine = stored.filter { it.id.startsWith(t.id + "@") }
            Recurrence.virtual(t.id, t.value, mine, from.toKotlinLocalDate(), to.toKotlinLocalDate()).map { (id, task) -> Entry(id, t.updatedAt, task) }
        }
        // [stored] arrives a moment after [tasks]; a day just written must not show twice.
        val written = plain.mapTo(HashSet()) { it.id }
        return plain + virtual.filter { it.id !in written }
    }

    /** What is meant when a series itself is opened or ticked: its next open day, not the whole of it. */
    fun occurrence(e: Entry<Task>): Entry<Task> {
        val start = e.value.takeIf { it.repeat != null }?.plannedDate?.let(java.time.LocalDate::parse) ?: return e
        val from = maxOf(start, java.time.LocalDate.now())
        return expand(listOf(e), stored.value, from, from.plusDays(400)).firstOrNull() ?: expand(listOf(e), stored.value, start, from).lastOrNull() ?: e
    }

    private suspend fun apply(changes: List<Change>) = changes.forEach { c ->
        when (c) {
            is Change.Put -> put(Kind.TASK, c.id, Task.serializer(), c.task)
            is Change.Delete -> put(Kind.TASK, c.id, Task.serializer(), dao.get(Kind.TASK, c.id)?.let { TendJson.decodeFromString(Task.serializer(), it.data) } ?: Task(title = "", createdAt = now()), deleted = true)
        }
    }

    private suspend fun task(id: String): Task? = dao.get(Kind.TASK, id)?.takeIf { !it.deleted }?.let { TendJson.decodeFromString(Task.serializer(), it.data) }

    /**
     * Timed tasks for [from]..[to] and the shared preferences, read from the database rather than
     * the flows, which are still empty when an alarm starts the process cold.
     */
    suspend fun planNow(from: java.time.LocalDate, to: java.time.LocalDate): Pair<List<Entry<Task>>, AppPrefs> {
        val tasks = decode(dao.active(Kind.TASK).first(), Task.serializer())
        val stored = dao.occurrences().first().mapNotNull { r -> if (r.deleted) Stored(r.id, null) else runCatching { Stored(r.id, TendJson.decodeFromString(Task.serializer(), r.data)) }.getOrNull() }
        val prefs = decode(dao.all(Kind.PREFS).first(), AppPrefs.serializer()).firstOrNull { it.id == PREFS_ID }?.value ?: AppPrefs()
        return expand(tasks, stored, from, to).filter { it.value.parentId == null } to prefs
    }

    /** Projects read the same way as [planNow]. */
    suspend fun projectsNow(): List<Entry<Project>> = decode(dao.all(Kind.PROJECT).first(), Project.serializer())

    private fun <T> decode(rows: List<RecordEntity>, s: KSerializer<T>) = rows.mapNotNull { r -> runCatching { Entry(r.id, r.updatedAt, TendJson.decodeFromString(s, r.data)) }.getOrNull() }

    /** Saves an edited task; an occurrence asks [scope] which part of its series changes. */
    suspend fun saveEdit(id: String, before: Task, after: Task, scope: Scope = Scope.THIS) {
        // A tick made along with other changes is a completion like any other, once they are saved.
        val ticked = (after.completedAt != null) != (before.completedAt != null)
        val edited = if (ticked) after.copy(completedAt = before.completedAt) else after
        val seriesId = after.seriesId ?: before.seriesId
        val date = (before.occurrenceDate ?: before.plannedDate)?.let { kotlinx.datetime.LocalDate.parse(it) }
        val template = seriesId?.let { task(it) }
        if (seriesId == null || date == null || template == null) {
            saveTask(id, edited)
            if (ticked) setDone(Entry(id, 0, edited), after.completedAt != null)
            return
        }
        val split = newId()
        val changes = Recurrence.edit(scope, seriesId, template, date, before, edited, stored.value.filter { it.id.startsWith("$seriesId@") }, split)
        apply(changes)
        if (!ticked) return
        // Changing more than this one day may have moved it to another day or to the new series.
        val now = if (changes.any { it is Change.Put && it.id == split }) split else seriesId
        val day = if (scope == Scope.THIS) date else edited.plannedDate?.let { kotlinx.datetime.LocalDate.parse(it) } ?: date
        val key = listOf(occurrenceId(now, day), occurrenceId(now, date)).firstOrNull { task(it) != null } ?: occurrenceId(now, day)
        val shown = task(key) ?: Recurrence.occurrence(now, task(now) ?: return, day)
        setDone(Entry(key, 0, shown), after.completedAt != null)
    }

    /** The series keeps its past and stops after [lastDate]. */
    suspend fun endSeries(seriesId: String, lastDate: String) {
        val t = task(seriesId) ?: return
        val r = t.repeat ?: return
        saveTask(seriesId, t.copy(repeat = r.copy(until = lastDate)))
    }

    suspend fun deleteScoped(e: Entry<Task>, scope: Scope) {
        val seriesId = e.value.seriesId
        val date = e.value.occurrenceDate?.let { kotlinx.datetime.LocalDate.parse(it) }
        val template = seriesId?.let { task(it) }
        if (seriesId == null || date == null || template == null) return deleteTask(e)
        apply(Recurrence.delete(scope, seriesId, template, date, stored.value.filter { it.id.startsWith("$seriesId@") }))
    }

    suspend fun savePrefs(p: AppPrefs) = put(Kind.PREFS, PREFS_ID, AppPrefs.serializer(), p)

    private suspend fun <T> put(kind: String, id: String, s: KSerializer<T>, value: T, deleted: Boolean = false) {
        val previous = dao.get(kind, id)
        // Monotonic per record even if the clock steps back, so the edit still wins on the server.
        val at = maxOf(now(), (previous?.updatedAt ?: 0) + 1)
        val json = TendJson.encodeToString(s, value)
        val (done, ref) = derive(kind, TendJson.parseToJsonElement(json) as JsonObject)
        dao.upsert(RecordEntity(kind, id, at, deleted, dirty = true, data = json, done = done, ref = ref))
        onChange()
    }

    // Tasks

    suspend fun add(task: Task): String = newId().also { saveTask(it, task.copy(createdAt = now())) }

    suspend fun saveTask(id: String, task: Task) = put(Kind.TASK, id, Task.serializer(), task)

    suspend fun deleteTask(e: Entry<Task>) = put(Kind.TASK, e.id, Task.serializer(), e.value, deleted = true)

    suspend fun restoreTask(e: Entry<Task>) = put(Kind.TASK, e.id, Task.serializer(), e.value)

    /** Completing a task linked to a rhythm logs that rhythm exactly once (deterministic event id). */
    suspend fun setDone(e: Entry<Task>, done: Boolean) {
        // Finishing a series itself would end all of it.
        if (e.value.repeat != null) return occurrence(e).let { if (it.id != e.id) setDone(it, done) }
        val at = now()
        // The row on screen may be older than what is stored by now.
        val task = task(e.id) ?: e.value
        val seriesId = task.seriesId
        val template = seriesId?.let { task(it) }
        val date = (task.occurrenceDate ?: task.plannedDate)?.let { kotlinx.datetime.LocalDate.parse(it) }
        if (done && template != null && date != null) apply(Recurrence.complete(seriesId, template, date, task, at, java.time.LocalDate.now().toKotlinLocalDate()))
        else saveTask(e.id, task.copy(completedAt = if (done) at else null))
        val rhythmId = task.rhythmId ?: return
        put(
            Kind.RHYTHM_EVENT, linkedEventId(e.id), RhythmEvent.serializer(),
            RhythmEvent(rhythmId = rhythmId, at = at, sourceTaskId = e.id), deleted = !done,
        )
    }

    /** Typed without Polish letters it is still the same project. */
    fun projectNamed(name: String): Entry<Project>? = projects.value.firstOrNull { it.value.name.foldPl() == name.trim().foldPl() }

    suspend fun ensureProject(name: String): String {
        projectNamed(name)?.let { return it.id }
        val id = newId()
        put(Kind.PROJECT, id, Project.serializer(), Project(name = name, order = projects.value.size))
        return id
    }

    suspend fun saveProject(id: String?, project: Project): String {
        val key = id ?: newId()
        put(Kind.PROJECT, key, Project.serializer(), project)
        return key
    }

    /** Deleting a project keeps its tasks: they move to Inbox. */
    suspend fun deleteProject(e: Entry<Project>) {
        (tasks.value + doneTasks.value).filter { it.value.projectId == e.id }.forEach { saveTask(it.id, it.value.copy(projectId = null)) }
        put(Kind.PROJECT, e.id, Project.serializer(), e.value, deleted = true)
    }

    // Rhythms

    suspend fun addRhythm(name: String) = put(Kind.RHYTHM, newId(), Rhythm.serializer(), Rhythm(name = name, createdAt = now()))

    suspend fun saveRhythmNew(r: Rhythm): String = newId().also { put(Kind.RHYTHM, it, Rhythm.serializer(), r) }

    suspend fun saveRhythm(e: Entry<Rhythm>) = put(Kind.RHYTHM, e.id, Rhythm.serializer(), e.value)

    suspend fun deleteRhythm(e: Entry<Rhythm>) = put(Kind.RHYTHM, e.id, Rhythm.serializer(), e.value, deleted = true)

    suspend fun log(rhythmId: String, at: Long = now()): String {
        val id = newId()
        put(Kind.RHYTHM_EVENT, id, RhythmEvent.serializer(), RhythmEvent(rhythmId = rhythmId, at = at))
        return id
    }

    suspend fun deleteEvent(e: Entry<RhythmEvent>) = put(Kind.RHYTHM_EVENT, e.id, RhythmEvent.serializer(), e.value, deleted = true)

    suspend fun restoreEvent(e: Entry<RhythmEvent>) = put(Kind.RHYTHM_EVENT, e.id, RhythmEvent.serializer(), e.value)

    /** "Zaplanuj": a task linked to the rhythm. Planning logs nothing; completing it does. */
    suspend fun planRhythm(r: Entry<Rhythm>, date: LocalDate) = put(
        Kind.TASK, newId(), Task.serializer(),
        Task(title = r.value.name, plannedDate = date.toString(), createdAt = now(), rhythmId = r.id),
    )

    // Wishlist

    suspend fun saveWish(id: String?, wish: Wish) = put(Kind.WISH, id ?: newId(), Wish.serializer(), wish)

    suspend fun deleteWish(e: Entry<Wish>) = put(Kind.WISH, e.id, Wish.serializer(), e.value, deleted = true)

    // Games

    suspend fun saveGame(id: String?, game: Game) = put(Kind.GAME, id ?: newId(), Game.serializer(), game)

    suspend fun setGameStatus(e: Entry<Game>, status: GameStatus) = saveGame(e.id, e.value.copy(status = status))

    suspend fun deleteGame(e: Entry<Game>) = put(Kind.GAME, e.id, Game.serializer(), e.value, deleted = true)

    /** Everything that is not deleted, for a copy; see [tend.core.Backup]. */
    suspend fun everything(): List<SyncRecord> = KINDS.flatMap { kind ->
        dao.all(kind).first().map { SyncRecord(it.kind, it.id, it.updatedAt, data = TendJson.parseToJsonElement(it.data) as JsonObject) }
    }

    /**
     * Puts back what a copy has, exactly as it was there; what was added since stays. Returns the
     * rows as they were before, null for new ones, so [unrestore] can take it all back.
     */
    suspend fun restore(records: List<SyncRecord>): List<Pair<SyncRecord, RecordEntity?>> = dao.change {
        records.mapNotNull { r ->
            val before = dao.get(r.kind, r.id)
            if (before != null && !before.deleted && TendJson.parseToJsonElement(before.data) == r.data) return@mapNotNull null
            dao.upsert(row(r, maxOf(now(), (before?.updatedAt ?: 0) + 1), deleted = false))
            r to before
        }
    }.also { onChange() }

    suspend fun unrestore(changed: List<Pair<SyncRecord, RecordEntity?>>) = dao.change {
        changed.forEach { (r, before) ->
            val at = maxOf(now(), (dao.get(r.kind, r.id)?.updatedAt ?: 0) + 1)
            dao.upsert(before?.copy(updatedAt = at, dirty = true) ?: row(r, at, deleted = true))
        }
    }.also { onChange() }

    private fun row(r: SyncRecord, at: Long, deleted: Boolean): RecordEntity {
        val (done, ref) = derive(r.kind, r.data)
        return RecordEntity(r.kind, r.id, at, deleted, dirty = true, data = r.data.toString(), done = done, ref = ref)
    }

    // Sync support

    suspend fun dirty(): List<RecordEntity> = dao.dirty()

    suspend fun markClean(r: RecordEntity) = dao.markClean(r.kind, r.id, r.updatedAt)

    suspend fun applyRemote(records: List<SyncRecord>) = dao.applyRemote(
        records.map {
            val (done, ref) = derive(it.kind, it.data)
            RecordEntity(it.kind, it.id, it.updatedAt, it.deleted, dirty = false, data = it.data.toString(), done = done, ref = ref)
        },
    )

    companion object {
        private val KINDS = listOf(Kind.TASK, Kind.PROJECT, Kind.RHYTHM, Kind.RHYTHM_EVENT, Kind.WISH, Kind.GAME, Kind.PREFS)

        /** Columns copied out of the JSON for querying. */
        fun derive(kind: String, data: JsonObject): Pair<Boolean, String?> = runCatching {
            when (kind) {
                Kind.TASK -> TendJson.decodeFromJsonElement(Task.serializer(), data).let { (it.completedAt != null) to it.projectId }
                Kind.RHYTHM_EVENT -> false to TendJson.decodeFromJsonElement(RhythmEvent.serializer(), data).rhythmId
                Kind.WISH -> (TendJson.decodeFromJsonElement(Wish.serializer(), data).purchasedAt != null) to null
                else -> false to null
            }
        }.getOrDefault(false to null)
    }
}
