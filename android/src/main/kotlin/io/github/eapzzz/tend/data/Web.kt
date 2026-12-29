package io.github.eapzzz.tend.data

import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import tend.core.LinkPreview
import tend.core.Links
import tend.core.Steam
import tend.core.SteamApp

/** Public web lookups made straight from the phone: shop pages and Steam's store search. */
object Web {
    private const val MAX_PAGE = 1_500_000L
    private val http = OkHttpClient.Builder().callTimeout(12, TimeUnit.SECONDS).build()
    private const val UA = "Mozilla/5.0 (Linux; Android 16; Pixel) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/141.0 Mobile Safari/537.36"

    suspend fun preview(url: String): LinkPreview? = withContext(Dispatchers.IO) {
        if (!url.startsWith("http://") && !url.startsWith("https://")) return@withContext null
        runCatching {
            val req = Request.Builder().url(url).header("User-Agent", UA).header("Accept-Language", "pl-PL,pl;q=0.9,en;q=0.6").build()
            http.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return@use null
                val source = res.body.source()
                source.request(MAX_PAGE) // product meta sits in <head>; never read a huge page whole
                Links.preview(source.buffer.readUtf8(minOf(source.buffer.size, MAX_PAGE)), res.request.url.toString())
            }
        }.getOrNull()
    }

    /** Null when Steam did not answer, so the screen can say so instead of showing no games. */
    suspend fun steam(term: String): List<SteamApp>? = withContext(Dispatchers.IO) {
        if (term.isBlank()) return@withContext emptyList()
        runCatching {
            http.newCall(Request.Builder().url(Steam.searchUrl(term.trim())).header("User-Agent", UA).build()).execute().use { res ->
                if (res.isSuccessful) Steam.parseSearch(res.body.string()) else null
            }
        }.getOrNull()
    }
}
