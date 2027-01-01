package io.github.eapzzz.tend.cash

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Upsert
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable
import tend.core.cash.CashPoint

/** The server's list of machines, as it was at the last sync. */
@Entity(tableName = "points")
data class PointRow(
    @PrimaryKey val id: String,
    val network: String, val place: String, val address: String, val city: String,
    val lat: Double, val lon: Double,
    val hours: String?, val hoursFrom: String?, val siteHours: Boolean,
    val phone: Boolean, val blik: Boolean, val out: Boolean, val inside: String?, val byAddress: Boolean, val apart: Int?,
    val sources: String, val deposit: Boolean, val withdraw: Boolean,
) {
    fun point() = CashPoint(id, network, place, address, city, lat, lon, hours, hoursFrom, siteHours, phone, blik, out, inside, byAddress, apart, sources.split(",").filter { it.isNotEmpty() }, deposit, withdraw)
}

fun CashPoint.row() = PointRow(id, network, place, address, city, lat, lon, hours, hoursFrom, siteHours, phone, blik, out, inside, byAddress, apart, sources.joinToString(","), deposit, withdraw)

/** What the owner added to a machine. Stays on this phone and is never sent anywhere. */
@Serializable
@Entity(tableName = "marks")
data class Mark(
    @PrimaryKey val id: String,
    val favourite: Boolean = false,
    val note: String = "",
    /** Reported as not working; left out of recommendations until then. */
    val brokenUntil: Long? = null,
    /** Last time its details were opened. */
    val seenAt: Long? = null,
    /** The machine as the owner last saw it (JSON), to notice when a favourite changes or disappears. */
    val known: String? = null,
    /** Where the owner says it really stands. Goes before every list. */
    val lat: Double? = null,
    val lon: Double? = null,
    /** The floor of a mall the owner has found it on. */
    val level: Int? = null,
) {
    val empty get() = !favourite && note.isBlank() && brokenUntil == null && seenAt == null && lat == null
}

@Dao
interface CashDao {
    @Query("SELECT * FROM points")
    suspend fun points(): List<PointRow>

    @Upsert
    suspend fun put(rows: List<PointRow>)

    @Query("DELETE FROM points WHERE id = :id")
    suspend fun drop(id: String)

    @Query("DELETE FROM points")
    suspend fun clear()

    /** All or nothing, so an interrupted sync never leaves half a map. */
    @Transaction
    suspend fun apply(full: Boolean, rows: List<PointRow>, gone: List<String>) {
        if (full) clear()
        put(rows)
        gone.forEach { drop(it) }
    }

    @Query("SELECT * FROM marks")
    fun marks(): Flow<List<Mark>>

    @Query("SELECT * FROM marks WHERE id = :id")
    suspend fun mark(id: String): Mark?

    @Upsert
    suspend fun save(mark: Mark)

    @Query("DELETE FROM marks WHERE id = :id")
    suspend fun forget(id: String)
}

/** A file of its own: opening it costs nothing until the mini-app is used, and clearing it never touches tasks. */
@Database(entities = [PointRow::class, Mark::class], version = 4, exportSchema = false)
abstract class CashDatabase : RoomDatabase() {
    abstract fun dao(): CashDao

    companion object {
        private val places = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) { db.execSQL("ALTER TABLE marks ADD COLUMN lat REAL"); db.execSQL("ALTER TABLE marks ADD COLUMN lon REAL") }
        }
        private val atms = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) { db.execSQL("ALTER TABLE points ADD COLUMN deposit INTEGER NOT NULL DEFAULT 1"); db.execSQL("ALTER TABLE points ADD COLUMN withdraw INTEGER NOT NULL DEFAULT 0") }
        }
        private val floors = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) { db.execSQL("ALTER TABLE marks ADD COLUMN level INTEGER") }
        }
        fun open(context: Context) = Room.databaseBuilder(context, CashDatabase::class.java, "cash.db").addMigrations(places, atms, floors).build()
    }
}
