package io.github.eapzzz.tend.school

import android.content.Context
import android.util.AtomicFile
import io.github.eapzzz.tend.Tend
import io.github.eapzzz.tend.data.Secrets
import java.io.File
import java.time.LocalDateTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.datetime.LocalDate
import kotlinx.datetime.toKotlinLocalDate
import kotlinx.datetime.toKotlinLocalDateTime
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.JsonElement
import tend.core.DayFeed
import tend.core.TendJson
import tend.core.school.DemoDiary
import tend.core.school.Diary
import tend.core.school.DiaryJson
import tend.core.school.DiaryNews
import tend.core.school.Feeds
import tend.core.school.FullLetter
import tend.core.school.Letter
import tend.core.school.Marks
import tend.core.school.News
import tend.core.school.NewsKind
import tend.core.school.Polling
import tend.core.school.Recipient

@Serializable
data class SchoolPrefs(
    /** News the owner does not want to hear about; they still show in the app. */
    val quiet: Set<NewsKind> = setOf(NewsKind.ABSENCE),
    val withoutPe: Boolean = false,
    val thresholds: List<Double> = Marks.THRESHOLDS,
    /** Goals by subject: the grade to work for. */
    val goals: Map<String, Int> = emptyMap(),
)

/** [at] is the last time Librus answered; [error] is a word from tend_librus.py. */
data class SchoolState(val running: Boolean = false, val at: Long? = null, val error: String? = null)

/** What Szkoła's screens show and ask for: the owner's account, or the made-up one of the demo. */
interface SchoolSource {
    /** The login, or null when nobody is signed in. */
    val account: StateFlow<String?>
    val diary: StateFlow<Diary?>
    val news: StateFlow<List<News>>
    val state: StateFlow<SchoolState>
    val prefs: StateFlow<SchoolPrefs>
    fun update(change: (SchoolPrefs) -> SchoolPrefs)
    /** Reads the stored diary and, when it is older than [olderThan] ms, asks Librus. */
    fun wake(olderThan: Long)
    fun refresh()
    fun seen(ids: Collection<String>)
    suspend fun signIn(login: String, password: String)
    suspend fun signOut()
    suspend fun week(monday: LocalDate)
    suspend fun letter(l: Letter): FullLetter
    suspend fun recipients(): List<Recipient>
    suspend fun send(to: Recipient, topic: String, text: String)
    suspend fun reply(l: Letter, text: String)
    suspend fun readNotice(id: String)
    suspend fun file(fileId: String, letterId: String, name: String?): File
}

/** The owner's Librus on this phone. Nothing of it runs until somebody signs in. */
class SchoolBook(private val app: Tend) : SchoolSource {
    private val store = app.getSharedPreferences("school", Context.MODE_PRIVATE)
    private val folder get() = File(app.filesDir, "school").apply { mkdirs() }
    private val librus by lazy { Librus(app) }
    private val lock = Mutex()
    @Volatile private var opened = false
    private var loaded = false

    override val account = MutableStateFlow(store.getString("login", null))
    override val diary = MutableStateFlow<Diary?>(null)
    override val news = MutableStateFlow<List<News>>(emptyList())
    override val state = MutableStateFlow(SchoolState(at = store.getLong("at", 0).takeIf { it > 0 }, error = store.getString("error", null)))
    override val prefs = MutableStateFlow(read("prefs", SchoolPrefs.serializer()) ?: SchoolPrefs())
    /** School for the plan, widgets and reminders; kept apart from the diary, so the app starts without reading that. */
    val feed = MutableStateFlow(read("feed", DayFeed.serializer()))

    private fun <T> read(key: String, s: KSerializer<T>): T? = store.getString(key, null)?.let { runCatching { TendJson.decodeFromString(s, it) }.getOrNull() }
    private fun today() = java.time.LocalDate.now().toKotlinLocalDate()

    override fun update(change: (SchoolPrefs) -> SchoolPrefs) {
        prefs.update(change)
        store.edit().putString("prefs", TendJson.encodeToString(SchoolPrefs.serializer(), prefs.value)).apply()
        app.scope.launch { withContext(Dispatchers.Default) { diary.value?.let(::publish) } }
    }

    /** What a copy takes from here: what the owner set, never the account. */
    fun keep(): JsonElement = TendJson.encodeToJsonElement(SchoolPrefs.serializer(), prefs.value)
    fun take(kept: JsonElement) { runCatching { TendJson.decodeFromJsonElement(SchoolPrefs.serializer(), kept) }.getOrNull()?.let { p -> update { p } } }

    private fun publish(d: Diary) {
        val f = if (account.value != null) Feeds.of(d, state.value.at ?: 0, prefs.value.withoutPe) else null
        store.edit().apply { if (f == null) remove("feed") else putString("feed", TendJson.encodeToString(DayFeed.serializer(), f)) }.apply()
        feed.value = f
    }

    private suspend fun load() = withContext(Dispatchers.IO) {
        if (loaded) return@withContext
        fun <T> file(name: String, s: KSerializer<T>): T? = runCatching { DiaryJson.decodeFromString(s, AtomicFile(File(folder, name)).readFully().decodeToString()) }.getOrNull()
        news.value = file("news.json", ListSerializer(News.serializer())).orEmpty()
        diary.value = file("diary.json", Diary.serializer())
        loaded = true
    }

    private fun <T> save(name: String, s: KSerializer<T>, value: T) {
        val f = AtomicFile(File(folder, name))
        val out = f.startWrite()
        try { out.write(DiaryJson.encodeToString(s, value).toByteArray()); f.finishWrite(out) } catch (e: Exception) { f.failWrite(out); throw e }
    }

    private suspend fun open() {
        if (opened) return
        librus.open(account.value ?: throw LibrusError("credentials"), Secrets.open(store.getString("password", null)), Secrets.open(store.getString("session", null)))
        opened = true
    }

    private suspend fun keepSession() { store.edit().putString("session", Secrets.seal(librus.session())).apply() }

    override fun wake(olderThan: Long) {
        if (account.value == null) return
        app.scope.launch { lock.withLock { load() }; if (System.currentTimeMillis() - (state.value.at ?: 0) > olderThan) check() }
    }

    override fun refresh() { app.scope.launch { check(deep = true) } }

    /**
     * Asks what changed, and for everything when something did, when asked to ([deep]) or once every
     * six hours. Returns what is new, already stored; null when Librus did not answer.
     */
    suspend fun check(deep: Boolean = false): List<News>? {
        if (account.value == null || state.value.running && !deep) return null
        return lock.withLock {
            val login = account.value ?: return null
            state.update { it.copy(running = true) }
            try {
                load(); open()
                val old = diary.value
                val now = System.currentTimeMillis()
                var next: Diary
                if (old == null || deep || now - store.getLong("fullAt", 0) > FULL) next = librus.everything().mendedBy(old)
                else {
                    next = old.with(librus.changes())
                    // A quick check has no comments and no details; whatever is new deserves them.
                    if (withContext(Dispatchers.Default) { DiaryNews.between(old, next, now, today()).isNotEmpty() }) next = librus.everything().mendedBy(next)
                }
                if (next !== old && next.failedSections.size < 30) store.edit().putLong("fullAt", if (next.me.displayName.isNotEmpty()) now else 0).apply()
                keepSession()
                // Weeks further back than the strip on "Dziś" reaches are not worth carrying.
                val since = java.time.LocalDate.now().minusDays(42).toString()
                next = next.copy(timetable = next.timetable.filterKeys { it >= since })
                if (account.value != login) return null // signed out meanwhile
                val fresh = withContext(Dispatchers.Default) { DiaryNews.between(old, next, now, today()) }
                withContext(Dispatchers.IO) {
                    save("diary.json", Diary.serializer(), next)
                    if (fresh.isNotEmpty()) { news.update { DiaryNews.merge(it, fresh) }; save("news.json", ListSerializer(News.serializer()), news.value) }
                }
                diary.value = next
                store.edit().putLong("at", now).remove("error").apply()
                state.value = SchoolState(at = now)
                withContext(Dispatchers.Default) { publish(next) }
                fresh
            } catch (e: LibrusError) {
                store.edit().putString("error", e.kind).apply()
                state.update { it.copy(running = false, error = e.kind) }
                null
            } finally {
                state.update { it.copy(running = false) }
                SchoolPoll.plan(app, minutes())
            }
        }
    }

    /** Until the next question; after an error it waits longer, and with a wrong password or Szkoła put away it stops. */
    fun minutes(): Int? = when {
        account.value == null || !app.settings.ui.value.shows("school") || state.value.error in setOf("credentials", "captcha") -> null
        else -> Polling.minutes(diary.value, LocalDateTime.now().toKotlinLocalDateTime()).let { if (state.value.error != null) maxOf(it, 30) else it }
    }

    override fun seen(ids: Collection<String>) {
        if (news.value.none { it.id in ids && !it.seen }) return
        news.update { all -> all.map { if (it.id in ids) it.copy(seen = true) else it } }
        app.scope.launch(Dispatchers.IO) { lock.withLock { save("news.json", ListSerializer(News.serializer()), news.value) } }
    }

    override suspend fun signIn(login: String, password: String) {
        lock.withLock {
            librus.open(login, password, "")
            opened = true
            try { librus.signIn() } catch (e: LibrusError) { opened = false; librus.close(); throw e }
            store.edit().putString("login", login).putString("password", Secrets.seal(password)).remove("error").remove("at").putLong("fullAt", 0).apply()
            keepSession()
            state.value = SchoolState()
            // Whoever has the server's school in the plan already leaves PE out there.
            if (!store.contains("prefs") && app.settings.feed.value?.school.orEmpty().isNotEmpty()) update { it.copy(withoutPe = true) }
            loaded = true
            account.value = login
        }
        check(deep = true)
    }

    override suspend fun signOut() {
        account.value = null // stops a check in progress from writing
        SchoolPoll.stop(app)
        lock.withLock {
            if (opened) librus.close()
            opened = false; loaded = false
            store.edit().clear().apply()
            withContext(Dispatchers.IO) { folder.deleteRecursively(); File(app.cacheDir, "school").deleteRecursively() }
            diary.value = null; news.value = emptyList(); feed.value = null; prefs.value = SchoolPrefs(); state.value = SchoolState()
        }
    }

    /** Does not wait for a check in progress: a letter should open at once. */
    private suspend fun <T> talk(block: suspend () -> T): T { if (!opened) lock.withLock { open() }; return block().also { keepSession() } }

    private suspend fun change(make: (Diary) -> Diary) = lock.withLock {
        val d = diary.value?.let(make) ?: return@withLock
        diary.value = d
        withContext(Dispatchers.IO) { save("diary.json", Diary.serializer(), d) }
    }

    override suspend fun week(monday: LocalDate) { val w = talk { librus.week(monday) }; change { it.copy(timetable = it.timetable + w) } }

    override suspend fun letter(l: Letter): FullLetter {
        val full = talk { librus.letter(l.id, l.mailbox) }
        if (l.mailbox == "inbox" && l.readDate == null) app.scope.launch {
            change { d -> d.copy(messages = d.messages.map { if (it.id == l.id) it.copy(readDate = LocalDateTime.now().toString()) else it }, unreadMessageCount = (d.unreadMessageCount - 1).coerceAtLeast(0)) }
        }
        return full
    }

    private var people: List<Recipient>? = null
    override suspend fun recipients(): List<Recipient> = people ?: talk { librus.recipients() }.also { people = it }
    override suspend fun send(to: Recipient, topic: String, text: String) { talk { librus.send(to.accountId, topic, text) }; refresh() }
    override suspend fun reply(l: Letter, text: String) { talk { librus.reply(l.id, text) }; refresh() }

    override suspend fun readNotice(id: String) {
        talk { librus.readNotice(id) }
        change { d -> d.copy(schoolNotices = d.schoolNotices.map { if (it.id == id) it.copy(wasRead = true) else it }) }
    }

    override suspend fun file(fileId: String, letterId: String, name: String?): File {
        val to = File(app.cacheDir, "school/${fileId.filter(Char::isLetterOrDigit)}").apply { mkdirs() }
        to.listFiles()?.firstOrNull()?.let { return it }
        return File(to, talk { librus.attachment(fileId, letterId, to) }.name)
    }

    private companion object { const val FULL = 6 * 60 * 60_000L }
}

/** A made-up student, in memory only. */
class DemoSchool(scope: CoroutineScope) : SchoolSource {
    private val day = java.time.LocalDate.now().toKotlinLocalDate()
    override val account = MutableStateFlow<String?>("demo")
    override val diary = MutableStateFlow<Diary?>(null)
    override val news = MutableStateFlow<List<News>>(emptyList())
    override val state = MutableStateFlow(SchoolState(at = System.currentTimeMillis() - 4 * 60_000))
    override val prefs = MutableStateFlow(SchoolPrefs())

    init { scope.launch(Dispatchers.Default) { DemoDiary.make(day).let { d -> news.value = DemoDiary.news(d, System.currentTimeMillis(), day); diary.value = d } } }

    private val scope = scope
    override fun update(change: (SchoolPrefs) -> SchoolPrefs) = prefs.update(change)
    override fun wake(olderThan: Long) = Unit
    override fun refresh() { scope.launch { state.update { it.copy(running = true) }; delay(1400); state.value = SchoolState(at = System.currentTimeMillis()) } }
    override fun seen(ids: Collection<String>) = news.update { all -> all.map { if (it.id in ids) it.copy(seen = true) else it } }
    override suspend fun signIn(login: String, password: String) { delay(900); account.value = login }
    override suspend fun signOut() { account.value = null }
    override suspend fun week(monday: LocalDate) = Unit
    override suspend fun letter(l: Letter): FullLetter {
        delay(500)
        diary.update { d -> d?.copy(messages = d.messages.map { if (it.id == l.id) it.copy(readDate = "x") else it }, unreadMessageCount = 0) }
        return FullLetter(l.id, l.mailbox, l.senderName, l.topic, l.content.trimEnd('.') + ".\n\nPozdrawiam", l.sendDate, noReply = l.senderName == "Sekretariat")
    }
    override suspend fun recipients(): List<Recipient> { delay(400); return diary.value?.let { d -> d.teachers.entries.distinctBy { it.value }.map { (id, n) -> Recipient(id, n, "teachers", "Nauczyciele", listOf(d.subject(id))) } }.orEmpty() }
    override suspend fun send(to: Recipient, topic: String, text: String) = delay(900)
    override suspend fun reply(l: Letter, text: String) = delay(900)
    override suspend fun readNotice(id: String) { diary.update { d -> d?.copy(schoolNotices = d.schoolNotices.map { if (it.id == id) it.copy(wasRead = true) else it }) } }
    override suspend fun file(fileId: String, letterId: String, name: String?): File = throw LibrusError("unexpected")
}
