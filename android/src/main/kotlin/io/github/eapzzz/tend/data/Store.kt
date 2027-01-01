package io.github.eapzzz.tend.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/**
 * Every synced record in one table, mirroring the server. [done] and [ref] are copied out
 * of the JSON so lists can be queried without decoding finished items.
 * shortcut: active items are decoded in memory; fine for thousands of records, add typed
 * tables if lists ever get slow.
 */
@Entity(
    tableName = "records",
    primaryKeys = ["kind", "id"],
    indices = [Index("kind", "deleted", "done"), Index("kind", "ref"), Index("dirty")],
)
data class RecordEntity(
    val kind: String,
    val id: String,
    val updatedAt: Long,
    val deleted: Boolean,
    val dirty: Boolean,
    val data: String,
    val done: Boolean = false,
    val ref: String? = null,
)

@Dao
interface RecordDao {
    @Query("SELECT * FROM records WHERE kind = :kind AND deleted = 0 AND done = 0")
    fun active(kind: String): Flow<List<RecordEntity>>

    @Query("SELECT * FROM records WHERE kind = :kind AND deleted = 0 AND done = 1 ORDER BY updatedAt DESC LIMIT :limit")
    fun done(kind: String, limit: Int): Flow<List<RecordEntity>>

    @Query("SELECT * FROM records WHERE kind = :kind AND deleted = 0")
    fun all(kind: String): Flow<List<RecordEntity>>

    /** Stored occurrences of repeating tasks ("<series>@<date>"), deleted ones included. */
    @Query("SELECT * FROM records WHERE kind = 'task' AND id LIKE '%@%'")
    fun occurrences(): Flow<List<RecordEntity>>

    @Query("SELECT * FROM records WHERE kind = :kind AND id = :id")
    suspend fun get(kind: String, id: String): RecordEntity?

    @Upsert
    suspend fun upsert(record: RecordEntity)

    @Query("SELECT * FROM records WHERE dirty = 1 LIMIT 500")
    suspend fun dirty(): List<RecordEntity>

    @Query("UPDATE records SET dirty = 0 WHERE kind = :kind AND id = :id AND updatedAt = :updatedAt")
    suspend fun markClean(kind: String, id: String, updatedAt: Long)

    /** All of [block] or nothing. */
    @Transaction
    suspend fun <T> change(block: suspend () -> T): T = block()

    @Transaction
    suspend fun applyRemote(records: List<RecordEntity>) {
        for (r in records) {
            val local = get(r.kind, r.id)
            // Keep an unsent local edit that is newer than what the server has.
            if (local != null && local.dirty && local.updatedAt > r.updatedAt) continue
            upsert(r)
        }
    }
}

@Database(entities = [RecordEntity::class], version = 1, exportSchema = false)
abstract class TendDatabase : RoomDatabase() {
    abstract fun records(): RecordDao

    companion object {
        fun open(context: Context) = Room.databaseBuilder(context, TendDatabase::class.java, "tend.db").build()
        fun inMemory(context: Context) = Room.inMemoryDatabaseBuilder(context, TendDatabase::class.java).build()
    }
}
