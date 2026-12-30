package io.github.eapzzz.tend.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import tend.core.BalanceSnapshot
import tend.core.DayFeed
import tend.core.TendJson

data class ServerConfig(val url: String, val clientId: String, val clientSecret: String)

/** User preferences; stored as one JSON blob so adding a field needs no migration. */
@Serializable
data class Prefs(
    /** Quick add starts with the day you are looking at; otherwise without a day. */
    val captureToShownDay: Boolean = true,
    /** Says once that rows can be swiped; off after the first time. */
    val swipeHint: Boolean = true,
    /** The owner chose to keep a hand-made school series next to the computed block. */
    val keepManualSchool: Boolean = false,
    val haptics: Boolean = true,
    val reducedMotion: Boolean = false,
    /** The small burst when something gets done. */
    val celebrate: Boolean = true,
    val startTab: String = "TASKS",
    val showDoneInPlan: Boolean = true,
    /** Rhythms that are past their usual interval show up on Today. */
    val rhythmsOnToday: Boolean = true,
    /** Wishes you can afford show up on Today. */
    val wishesOnToday: Boolean = true,
    /** Task alerts on this phone; which alerts a task has is shared, this switch is not. */
    val alerts: Boolean = true,
    /** The running task as an ongoing notification with a countdown. */
    val liveUpdates: Boolean = true,
    /** Material You: take the app's colours from the wallpaper instead of the app colour. */
    val wallpaperColors: Boolean = true,
    /** The screens show made-up data, see [Shown]. */
    val demo: Boolean = false,
)

data class SyncStatus(val lastSuccess: Long? = null, val error: String? = null, val running: Boolean = false)

/** Server address and Cloudflare Access service token; the secret is encrypted with a Keystore key. */
class Settings(context: Context) {
    private val prefs = context.getSharedPreferences("tend", Context.MODE_PRIVATE)
    private val _server = MutableStateFlow(load())
    val server: StateFlow<ServerConfig?> = _server
    val status = MutableStateFlow(SyncStatus(lastSuccess = prefs.getLong("lastSync", 0).takeIf { it > 0 }))

    private val _prefs = MutableStateFlow(prefs.getString("prefs", null)?.let { runCatching { TendJson.decodeFromString(Prefs.serializer(), it) }.getOrNull() } ?: Prefs())
    val ui: StateFlow<Prefs> = _prefs

    fun update(change: (Prefs) -> Prefs) {
        val next = change(_prefs.value)
        _prefs.value = next
        prefs.edit().putString("prefs", TendJson.encodeToString(Prefs.serializer(), next)).apply()
    }

    /** Last balance the server reported, so the wishlist is useful before the first sync of a session. */
    var lastBalance: BalanceSnapshot?
        get() = prefs.getString("balance", null)?.let { runCatching { TendJson.decodeFromString(BalanceSnapshot.serializer(), it) }.getOrNull() }
        set(v) = prefs.edit().apply { if (v == null) remove("balance") else putString("balance", TendJson.encodeToString(BalanceSnapshot.serializer(), v)) }.apply()

    private fun <T> stored(key: String, s: KSerializer<T>): T? = prefs.getString(key, null)?.let { runCatching { TendJson.decodeFromString(s, it) }.getOrNull() }

    /** School and wake-ups as the server last reported them; the plan draws from this copy offline too. */
    private val _feed = MutableStateFlow(stored("feed", DayFeed.serializer()))
    val feed: StateFlow<DayFeed?> = _feed

    fun saveFeed(f: DayFeed?) {
        prefs.edit().apply { if (f == null) remove("feed") else putString("feed", TendJson.encodeToString(DayFeed.serializer(), f)) }.apply()
        _feed.value = f
    }

    /** Wake-ups this phone has seen, per day (see [tend.core.Wakes]). */
    var seenWakes: Map<LocalDate, LocalTime> = stored("wakes", wakeMap).orEmpty().entries.associate { LocalDate.parse(it.key) to LocalTime.parse(it.value) }
        set(v) {
            field = v
            prefs.edit().putString("wakes", TendJson.encodeToString(wakeMap, v.entries.associate { it.key.toString() to it.value.toString().take(5) })).apply()
        }

    fun forgetServer() {
        saveFeed(null)
        prefs.edit().remove("balance").remove("url").remove("clientId").remove("secret").putLong("cursor", 0).remove("lastSync").apply()
        _server.value = null
        status.value = SyncStatus()
    }

    var cursor: Long
        get() = prefs.getLong("cursor", 0)
        set(v) = prefs.edit().putLong("cursor", v).apply()

    fun markSynced(at: Long) = prefs.edit().putLong("lastSync", at).apply()

    fun saveServer(url: String, clientId: String, clientSecret: String) {
        val clean = url.trim().trimEnd('/')
        prefs.edit()
            .putString("url", clean)
            .putString("clientId", clientId.trim())
            .putString("secret", if (clientSecret.isBlank()) "" else encrypt(clientSecret.trim()))
            .putLong("cursor", if (clean != _server.value?.url) 0 else cursor) // new server: pull everything
            .apply()
        _server.value = load()
    }

    private fun load(): ServerConfig? {
        val url = prefs.getString("url", null)?.takeIf { it.isNotBlank() } ?: return null
        val secret = prefs.getString("secret", "").orEmpty().let { if (it.isEmpty()) "" else runCatching { decrypt(it) }.getOrDefault("") }
        return ServerConfig(url, prefs.getString("clientId", "").orEmpty(), secret)
    }

    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
            init(
                KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .build(),
            )
        }.generateKey()
    }

    private fun encrypt(plain: String): String {
        val cipher = Cipher.getInstance(AES).apply { init(Cipher.ENCRYPT_MODE, key()) }
        val out = cipher.iv + cipher.doFinal(plain.toByteArray())
        return Base64.encodeToString(out, Base64.NO_WRAP)
    }

    private fun decrypt(stored: String): String {
        val bytes = Base64.decode(stored, Base64.NO_WRAP)
        val cipher = Cipher.getInstance(AES).apply { init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, bytes, 0, 12)) }
        return String(cipher.doFinal(bytes, 12, bytes.size - 12))
    }

    private companion object {
        val wakeMap = MapSerializer(String.serializer(), String.serializer())
        const val ALIAS = "tend-secrets"
        const val AES = "AES/GCM/NoPadding"
    }
}
