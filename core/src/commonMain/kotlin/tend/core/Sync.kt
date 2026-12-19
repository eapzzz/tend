package tend.core

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/**
 * Wire envelope for every synced record. The server stores [data] opaquely and decides
 * only by [updatedAt]: last write wins per record. See docs/engineering/data-and-sync.md.
 */
@Serializable
data class SyncRecord(
    val kind: String,
    val id: String,
    val updatedAt: Long,
    val deleted: Boolean = false,
    val seq: Long = 0,
    val data: JsonObject = JsonObject(emptyMap()),
)

@Serializable
data class PushRequest(val records: List<SyncRecord>)

@Serializable
data class PushResponse(val accepted: Int, val maxSeq: Long)

@Serializable
data class PullResponse(val records: List<SyncRecord>, val maxSeq: Long, val hasMore: Boolean)

@Serializable
data class BalanceSnapshot(
    val status: String,
    val balanceMinor: Long? = null,
    val currency: String? = null,
    val accountName: String? = null,
    val fetchedAt: Long? = null,
)

/** True when [incoming] should replace [storedUpdatedAt] (null = not stored yet). */
fun wins(incoming: Long, storedUpdatedAt: Long?): Boolean = storedUpdatedAt == null || incoming > storedUpdatedAt
