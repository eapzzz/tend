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

data class ServerConfig(val url: String, val clientId: String, val clientSecret: String)

data class SyncStatus(val lastSuccess: Long? = null, val error: String? = null, val running: Boolean = false)

/** Server address and Cloudflare Access service token; the secret is encrypted with a Keystore key. */
class Settings(context: Context) {
    private val prefs = context.getSharedPreferences("tend", Context.MODE_PRIVATE)
    private val _server = MutableStateFlow(load())
    val server: StateFlow<ServerConfig?> = _server
    val status = MutableStateFlow(SyncStatus(lastSuccess = prefs.getLong("lastSync", 0).takeIf { it > 0 }))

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
        const val ALIAS = "tend-secrets"
        const val AES = "AES/GCM/NoPadding"
    }
}
