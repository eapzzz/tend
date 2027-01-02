package tend.core.home

/** Where a Home Assistant may be, from whatever somebody typed. */
object Address {
    /** A host inside somebody's own network; only these may be talked to without encryption. */
    fun near(host: String): Boolean {
        val h = host.lowercase().removePrefix("[").removeSuffix("]")
        if (':' in h) return h == "::1" || h.startsWith("fe80:") || h.startsWith("fc") || h.startsWith("fd")
        val n = h.split('.').map { it.toIntOrNull() }
        if (n.size == 4 && n.all { it != null && it in 0..255 }) {
            val (a, b) = n[0]!! to n[1]!!
            return a == 10 || a == 127 || a == 172 && b in 16..31 || a == 192 && b == 168 || a == 169 && b == 254 || a == 100 && b in 64..127
        }
        return h.isNotEmpty() && ('.' !in h || NEAR.any { h.endsWith(it) })
    }

    fun host(url: String): String = url.substringAfter("://").substringBefore('/').let { if (it.startsWith("[")) it.substringBefore(']') + "]" else it.substringBefore(':') }

    /** Encrypted, or at least never leaving the house. */
    fun safe(url: String) = url.startsWith("https://") || url.startsWith("http://") && near(host(url))

    /** One spelling for one address. */
    fun tidy(url: String) = url.trimEnd('/').let { if (it.startsWith("http://")) it.removeSuffix(":80") else it }

    /** What to try, best first; empty when what was typed is no address or would send a password in the open. */
    fun tries(typed: String): List<String> {
        val t = typed.trim().trimEnd('/').let { if ("://" in it) it.substringBefore("://").lowercase() + "://" + it.substringAfter("://").substringBefore('/') else it.substringBefore('/') }
        if (t.isEmpty() || t.any { it.isWhitespace() || it == '@' }) return emptyList()
        if ("://" in t) return listOf(t).filter { safe(it) && host(it).isNotEmpty() }
        val port = t.substringAfterLast(']').contains(':')
        return when {
            !near(host("x://$t")) -> listOf("https://$t")
            port -> listOf("http://$t", "https://$t")
            else -> listOf("http://$t:8123", "https://$t:8123", "http://$t", "https://$t")
        }
    }

    private val NEAR = listOf(".local", ".lan", ".home", ".internal", ".home.arpa", ".fritz.box")
}
