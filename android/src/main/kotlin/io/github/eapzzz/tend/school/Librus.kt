package io.github.eapzzz.tend.school

import android.content.Context
import com.chaquo.python.PyException
import com.chaquo.python.PyObject
import com.chaquo.python.Python
import com.chaquo.python.android.AndroidPlatform
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.datetime.LocalDate
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import tend.core.school.Diary
import tend.core.school.DiaryJson
import tend.core.school.DiaryLesson
import tend.core.school.FullLetter
import tend.core.school.Recipient

/** Librus said no. [kind] is one of the words in tend_librus.py. */
class LibrusError(val kind: String) : Exception(kind) {
    /** The account itself needs the owner; trying again alone does not help. */
    val needsOwner get() = kind == "credentials" || kind == "captcha"
}

@Serializable
data class SavedFile(val name: String, val type: String = "")

/**
 * The maintained Python client inside the app (src/main/python/tend_librus.py), talking straight to
 * Librus from this phone. Python starts with the first call and costs nothing before.
 */
class Librus(private val context: Context) {
    private val start = Mutex()
    private var module: PyObject? = null

    private suspend fun module(): PyObject = start.withLock {
        module ?: run {
            if (!Python.isStarted()) Python.start(AndroidPlatform(context))
            Python.getInstance().getModule("tend_librus").also { module = it }
        }
    }

    private suspend fun raw(name: String, vararg args: Any?): String = withContext(Dispatchers.IO) {
        try { module().callAttr(name, *args).toString() } catch (e: PyException) { throw LibrusError("unexpected") }
    }

    private suspend fun <T> ask(s: KSerializer<T>, name: String, vararg args: Any?): T {
        val text = raw(name, *args)
        return withContext(Dispatchers.Default) {
            val answer = DiaryJson.parseToJsonElement(text) as JsonObject
            (answer["error"] as? JsonPrimitive)?.contentOrNull?.let { throw LibrusError(it) }
            try { DiaryJson.decodeFromJsonElement(s, answer.getValue("ok")) } catch (e: IllegalArgumentException) { throw LibrusError("unexpected") }
        }
    }

    suspend fun open(login: String, password: String, session: String) { ask(JsonElement.serializer(), "open_account", login, password, session) }
    suspend fun close() { ask(JsonElement.serializer(), "close_account") }
    suspend fun session(): String = raw("session")
    suspend fun signIn() { ask(JsonElement.serializer(), "sign_in") }
    suspend fun everything(): Diary = ask(Diary.serializer(), "everything")
    suspend fun changes(): Diary = ask(Diary.serializer(), "changes")
    suspend fun week(monday: LocalDate): Map<String, List<DiaryLesson>> = ask(MapSerializer(String.serializer(), ListSerializer(DiaryLesson.serializer())), "week", monday.toString())
    suspend fun letter(id: String, mailbox: String): FullLetter = ask(FullLetter.serializer(), "letter", id, mailbox)
    suspend fun recipients(): List<Recipient> = ask(ListSerializer(Recipient.serializer()), "recipients")
    suspend fun send(accountId: String, topic: String, text: String) { ask(JsonElement.serializer(), "send", accountId, topic, text) }
    suspend fun reply(id: String, text: String) { ask(JsonElement.serializer(), "reply", id, text) }
    suspend fun readNotice(id: String) { ask(JsonElement.serializer(), "read_notice", id) }
    suspend fun attachment(fileId: String, letterId: String, folder: File): SavedFile = ask(SavedFile.serializer(), "attachment", fileId, letterId, folder.path)
}
