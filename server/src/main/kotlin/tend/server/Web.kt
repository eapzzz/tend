package tend.server

import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Dns
import okhttp3.OkHttpClient
import okhttp3.Request
import tend.core.LinkPreview
import tend.core.Links
import tend.core.Steam
import tend.core.SteamApp

/**
 * Public pages read for the browser, which may not read other sites itself. The address comes from
 * the outside, so nothing at home may answer: every connection, redirects included, has to go to a
 * public address, and it goes to the very address that was checked.
 */
class Web(private val allowed: (InetAddress) -> Boolean = ::isPublic) {
    private val http = OkHttpClient.Builder()
        .callTimeout(12, TimeUnit.SECONDS)
        .dns { host -> Dns.SYSTEM.lookup(host).filter(allowed).ifEmpty { throw UnknownHostException("Not a public address") } }
        // An address written as numbers never asks the DNS, so the open connection is checked as well.
        .addNetworkInterceptor { chain ->
            val to = chain.connection()?.route()?.socketAddress?.address
            if (to == null || !allowed(to)) throw UnknownHostException("Not a public address")
            chain.proceed(chain.request())
        }
        .build()

    suspend fun preview(url: String): LinkPreview? = read(url) { body, address -> Links.preview(body, address) }
    suspend fun steam(term: String): List<SteamApp>? = if (term.isBlank()) emptyList() else read(Steam.searchUrl(term.trim())) { body, _ -> Steam.parseSearch(body) }

    private suspend fun <T> read(url: String, parse: (body: String, address: String) -> T): T? = withContext(Dispatchers.IO) {
        if (!url.startsWith("http://") && !url.startsWith("https://")) return@withContext null
        runCatching {
            http.newCall(Request.Builder().url(url).header("User-Agent", AGENT).header("Accept-Language", "pl-PL,pl;q=0.9,en;q=0.6").build()).execute().use { res ->
                if (!res.isSuccessful) return@use null
                val source = res.body.source()
                source.request(MAX_PAGE) // what a shop says about its product sits in <head>
                parse(source.buffer.readUtf8(minOf(source.buffer.size, MAX_PAGE)), res.request.url.toString())
            }
        }.getOrNull()
    }

    private companion object {
        const val MAX_PAGE = 1_500_000L
        const val AGENT = "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/141.0 Safari/537.36"
    }
}

/** Not this machine, not the home network, not a tunnel or any other reserved range. */
internal fun isPublic(a: InetAddress): Boolean {
    if (a.isAnyLocalAddress || a.isLoopbackAddress || a.isLinkLocalAddress || a.isSiteLocalAddress || a.isMulticastAddress) return false
    val b = a.address.map { it.toInt() and 0xff }
    return when (a) {
        is Inet4Address -> !(b[0] == 0 || b[0] == 127 || b[0] >= 224 || (b[0] == 100 && b[1] in 64..127) || (b[0] == 192 && b[1] == 0 && b[2] == 0) || (b[0] == 198 && b[1] in 18..19))
        // Only global unicast; 6to4, Teredo and NAT64 could carry a private IPv4 address inside.
        is Inet6Address -> b[0] and 0xe0 == 0x20 && !(b[0] == 0x20 && b[1] == 0x02) && !(b[0] == 0x20 && b[1] == 0x01 && b[2] == 0 && b[3] == 0)
        else -> false
    }
}
