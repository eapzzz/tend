package io.github.eapzzz.tend.home

import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import okhttp3.FormBody
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import tend.core.home.Act
import tend.core.home.Address

/** Why Home Assistant could not be used; the screen has words for each [kind]. [told] is what it said itself. */
class HomeError(val kind: String, val told: String? = null) : Exception(kind)

internal fun JsonObject.text(key: String) = (this[key] as? JsonPrimitive)?.takeIf { it !is JsonNull }?.contentOrNull
internal fun JsonObject.sub(key: String) = this[key] as? JsonObject

/** Keys to a house: a short one to show at the door and how long it is good for. */
internal class Access(val token: String, val until: Long, val refresh: String?)

/** Home Assistant's own API: signing in the way its app does, then one live connection. */
internal object Hass {
    /** Who asks; Home Assistant only wants the address it sends the owner back to on the same site. */
    private const val CLIENT = "https://eapzzz.github.io/tend"
    private val json = "application/json".toMediaType()
    // Redirects are not followed: a password must not travel to a place nobody has chosen.
    private val http = OkHttpClient.Builder().connectTimeout(4, TimeUnit.SECONDS).readTimeout(12, TimeUnit.SECONDS).pingInterval(20, TimeUnit.SECONDS)
        .followRedirects(false).followSslRedirects(false).build()

    private fun request(base: String, path: String, body: RequestBody? = null) =
        Request.Builder().url((base + path).takeIf { Address.safe(base) }?.toHttpUrlOrNull() ?: throw HomeError("address")).apply { if (body != null) post(body) }.build()

    private suspend fun <T> call(request: Request, read: (Response) -> T): T = try {
        runInterruptible(Dispatchers.IO) { http.newCall(request).execute().use(read) }
    } catch (e: IOException) { throw HomeError("unreachable") }

    private fun Response.json(): JsonObject? = runCatching { Json.parseToJsonElement(body.string()) as JsonObject }.getOrNull()

    /** Asks without giving anything away. */
    private suspend fun isHere(base: String): Boolean = runCatching { call(request(base, "/auth/providers")) { it.isSuccessful && "\"homeassistant\"" in it.body.string() } }.getOrDefault(false)

    /** The first of [bases] with a Home Assistant behind it; later ones get a later start. */
    suspend fun find(bases: List<String>): String? = channelFlow { bases.forEachIndexed { i, b -> launch { delay(i * 600L); if (isHere(b)) send(b) } } }.firstOrNull()

    /** Starts a login; the answer is its number. */
    suspend fun knock(base: String): String {
        val ask = JsonObject(mapOf("client_id" to JsonPrimitive(CLIENT), "redirect_uri" to JsonPrimitive(CLIENT), "handler" to JsonArray(listOf(JsonPrimitive("homeassistant"), JsonNull))))
        return call(request(base, "/auth/login_flow", ask.toString().toRequestBody(json))) { it.json()?.text("flow_id") } ?: throw HomeError("address")
    }

    /** One step of the login. The way in, or null when a code from the owner's authenticator is wanted next. */
    suspend fun enter(base: String, flow: String, fields: Map<String, String>): String? {
        suspend fun step(f: Map<String, String>) = call(request(base, "/auth/login_flow/$flow", JsonObject((f + ("client_id" to CLIENT)).mapValues { JsonPrimitive(it.value) }).toString().toRequestBody(json))) { if (it.code == 404) throw HomeError("expired") else it.json() } ?: throw HomeError("address")
        var r = step(fields)
        // More than one second factor: the first will do, Home Assistant lists them the same way each time.
        if (r.text("step_id") == "select_mfa_module") {
            val first = (((r["data_schema"] as? JsonArray)?.firstOrNull() as? JsonObject)?.get("options") as? JsonArray)?.firstOrNull() as? JsonArray
            r = step(mapOf("multi_factor_auth_module" to ((first?.firstOrNull() as? JsonPrimitive)?.contentOrNull ?: throw HomeError("address"))))
        }
        if (r.text("type") == "create_entry") return r.text("result") ?: throw HomeError("address")
        if (r.text("type") == "abort") throw HomeError("expired")
        r.sub("errors")?.takeIf { it.isNotEmpty() }?.let { throw HomeError(if (it.text("base") == "invalid_auth") "password" else if (it.text("base") == "invalid_code" || "code" in it) "code" else "expired") }
        return if (r.text("step_id") == "mfa") null else throw HomeError("address")
    }

    private suspend fun token(base: String, form: FormBody): Access = call(request(base, "/auth/token", form)) { r ->
        val o = r.json()
        // Only Home Assistant's own "no" counts; a proxy's error page is not one.
        if (o?.text("error") != null) throw HomeError("locked")
        val access = o?.text("access_token") ?: throw HomeError("unreachable")
        Access(access, System.currentTimeMillis() + ((o["expires_in"] as? JsonPrimitive)?.intOrNull ?: 1800) * 1000L, o.text("refresh_token"))
    }

    suspend fun first(base: String, code: String) = token(base, FormBody.Builder().add("grant_type", "authorization_code").add("code", code).add("client_id", CLIENT).build())
    suspend fun again(base: String, refresh: String) = token(base, FormBody.Builder().add("grant_type", "refresh_token").add("refresh_token", refresh).add("client_id", CLIENT).build())
    suspend fun revoke(base: String, refresh: String) { runCatching { call(request(base, "/auth/revoke", FormBody.Builder().add("token", refresh).build())) { } } }

    /** One open line to the house. */
    class Link internal constructor(private val socket: WebSocket, private val inbox: Channel<JsonObject>) {
        private val answers = ConcurrentHashMap<Int, CompletableDeferred<JsonObject>>()
        private val listeners = ConcurrentHashMap<Int, (JsonObject) -> Unit>()
        private val n = AtomicInteger()

        /** Delivers what comes until the line breaks. */
        suspend fun listen() {
            try {
                for (m in inbox) {
                    val id = (m["id"] as? JsonPrimitive)?.intOrNull ?: continue
                    when (m.text("type")) { "result" -> answers.remove(id)?.complete(m); "event" -> m.sub("event")?.let { listeners[id]?.invoke(it) } }
                }
            } finally { answers.values.forEach { it.completeExceptionally(HomeError("unreachable")) } }
        }

        private fun send(type: String, more: Map<String, JsonElement>, onEvent: ((JsonObject) -> Unit)?): Pair<Int, CompletableDeferred<JsonObject>> {
            val id = n.incrementAndGet()
            val answer = CompletableDeferred<JsonObject>()
            answers[id] = answer
            if (onEvent != null) listeners[id] = onEvent
            if (!socket.send(JsonObject(mapOf("id" to JsonPrimitive(id), "type" to JsonPrimitive(type)) + more).toString())) { answers.remove(id); answer.completeExceptionally(HomeError("unreachable")) }
            return id to answer
        }

        private suspend fun CompletableDeferred<JsonObject>.settled(): JsonObject {
            val r = withTimeoutOrNull(15_000) { await() } ?: throw HomeError("unreachable")
            if (r.text("success") != "true") throw HomeError("refused", r.sub("error")?.text("message"))
            return r
        }

        suspend fun ask(type: String, vararg more: Pair<String, JsonElement>): JsonElement = send(type, more.toMap(), null).second.settled()["result"] ?: JsonNull

        /** Keeps calling [onEvent]; returns the subscription's number for [drop]. */
        suspend fun follow(type: String, vararg more: Pair<String, JsonElement>, onEvent: (JsonObject) -> Unit): Int = send(type, more.toMap(), onEvent).let { (id, answer) -> answer.settled(); id }
        suspend fun drop(subscription: Int) { listeners.remove(subscription); ask("unsubscribe_events", "subscription" to JsonPrimitive(subscription)) }

        /** A service call. One that takes long is not one that failed: a routine answers only when it is over. */
        suspend fun act(a: Act) {
            val (_, answer) = send("call_service", buildMap {
                put("domain", JsonPrimitive(a.domain)); put("service", JsonPrimitive(a.service)); put("service_data", a.data)
                a.id?.let { put("target", JsonObject(mapOf("entity_id" to JsonPrimitive(it)))) }
            }, null)
            val r = withTimeoutOrNull(15_000) { answer.await() } ?: return
            if (r.text("success") != "true") throw HomeError("refused", r.sub("error")?.text("message"))
        }

        fun close() { socket.close(1000, null) }
    }

    /** After a change of network the old connections lead nowhere. Closing an encrypted one says goodbye over the network, which Android forbids on the main thread. */
    suspend fun forget() = withContext(Dispatchers.IO) { http.connectionPool.evictAll() }

    /** Opens the line. Throws "locked" when the key is no longer good. */
    suspend fun open(base: String, token: String): Link {
        val inbox = Channel<JsonObject>(Channel.UNLIMITED)
        val socket = http.newWebSocket(
            request(base, "/api/websocket"),
            object : WebSocketListener() {
                override fun onMessage(webSocket: WebSocket, text: String) { (runCatching { Json.parseToJsonElement(text) }.getOrNull() as? JsonObject)?.let { inbox.trySend(it) } }
                override fun onClosing(webSocket: WebSocket, code: Int, reason: String) { webSocket.close(1000, null); inbox.close() }
                override fun onClosed(webSocket: WebSocket, code: Int, reason: String) { inbox.close() }
                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) { inbox.close() }
            },
        )
        try {
            return withTimeoutOrNull(9_000) {
                suspend fun next() = inbox.receiveCatching().getOrNull() ?: throw HomeError("unreachable")
                if (next().text("type") != "auth_required") throw HomeError("address")
                socket.send(JsonObject(mapOf("type" to JsonPrimitive("auth"), "access_token" to JsonPrimitive(token))).toString())
                if (next().text("type") != "auth_ok") throw HomeError("locked")
                Link(socket, inbox)
            } ?: throw HomeError("unreachable")
        } catch (e: Throwable) { socket.cancel(); throw e }
    }
}
