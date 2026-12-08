package tend.server

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import tend.core.BalanceSnapshot
import tend.core.TendJson

/**
 * Read-only balance of one Sure account (GET /api/v1/accounts/{id}, X-Api-Key).
 * Built against the upstream OpenAPI; not yet verified on the owner's installed version.
 */
class Sure(private val http: HttpClient, private val config: Config) {
    @Volatile private var cached: BalanceSnapshot? = null

    suspend fun balance(now: Long = System.currentTimeMillis()): BalanceSnapshot {
        val url = config.sureUrl ?: return BalanceSnapshot("unconfigured")
        val fresh = cached?.takeIf { it.status == "ok" && now - (it.fetchedAt ?: 0) < 10 * 60_000 }
        if (fresh != null) return fresh
        val result = runCatching {
            val res = http.get("${url.trimEnd('/')}/api/v1/accounts/${config.sureAccountId}") {
                header("X-Api-Key", config.sureApiKey)
            }
            if (!res.status.isSuccess()) error("HTTP ${res.status.value}")
            val json = TendJson.parseToJsonElement(res.bodyAsText()) as JsonObject
            BalanceSnapshot(
                status = "ok",
                balanceMinor = json["balance_cents"]?.jsonPrimitive?.longOrNull ?: error("no balance_cents"),
                currency = json["currency"]?.jsonPrimitive?.contentOrNull,
                accountName = json["name"]?.jsonPrimitive?.contentOrNull,
                fetchedAt = now,
            )
        }
        // Keep the last good value visible but marked stale; unknown is never shown as zero.
        val snapshot = result.getOrElse { cached?.copy(status = "stale") ?: BalanceSnapshot("error") }
        if (result.isSuccess) cached = snapshot
        return snapshot
    }
}
