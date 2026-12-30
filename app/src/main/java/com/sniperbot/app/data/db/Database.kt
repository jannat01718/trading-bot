package com.sniperbot.app.data.db

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

object Status {
    const val PENDING = "PENDING"
    const val VERIFIED = "VERIFIED"
    const val REJECTED = "REJECTED"
    const val ERROR = "ERROR"
}

/** পরিমাণ ও দাম String হিসেবে রাখা হয়, যাতে নির্ভুলতা না হারায়। */
@Entity(tableName = "migrations", indices = [Index("mint"), Index("receivedAt")])
data class Migration(
    @PrimaryKey val signature: String,
    val mint: String,
    val receivedAt: Long,
    val status: String = Status.PENDING,
    val reason: String? = null,
    val pool: String? = null,
    val slot: Long? = null,
    val tokenProgram: String? = null,
    val decimals: Int? = null,
    val supply: String? = null,
    val priceSol: String? = null,
    val liquiditySol: String? = null,
    val developer: String? = null,
    val mintAuthorityActive: Boolean? = null,
    val freezeAuthorityActive: Boolean? = null,
    val poolDataBase64: String? = null,
)

@Dao
interface MigrationDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(row: Migration): Long

    @Update
    suspend fun update(row: Migration)

    @Query("SELECT * FROM migrations ORDER BY receivedAt DESC LIMIT 100")
    fun latest(): Flow<List<Migration>>

    @Query("SELECT * FROM migrations WHERE status = 'VERIFIED' AND reason IS NULL AND receivedAt BETWEEN :from AND :to")
    suspend fun due(from: Long, to: Long): List<Migration>

    @Query("SELECT * FROM migrations WHERE status = 'VERIFIED' AND mint = :mint LIMIT 1")
    suspend fun verified(mint: String): Migration?

    @Query("SELECT COUNT(*) FROM migrations WHERE mint = :mint AND status = 'VERIFIED'")
    suspend fun verifiedCount(mint: String): Int

    @Query("SELECT * FROM migrations WHERE status = 'PENDING' AND receivedAt >= :since")
    suspend fun pendingSince(since: Long): List<Migration>

    @Query("UPDATE migrations SET status = 'ERROR', reason = 'সময় পেরিয়ে গেছে' WHERE status = 'PENDING' AND receivedAt < :before")
    suspend fun expirePending(before: Long)

    @Query("DELETE FROM migrations WHERE signature NOT IN (SELECT signature FROM migrations ORDER BY receivedAt DESC LIMIT 2000)")
    suspend fun prune()
}

/** destructive fallback নিষিদ্ধ: schema বদলালে Migration যোগ করতে হবে। */
@Database(entities = [Migration::class, Position::class], version = 2, exportSchema = true)
abstract class BotDatabase : RoomDatabase() {
    abstract fun migrations(): MigrationDao
    abstract fun positions(): PositionDao

    companion object {
        fun open(context: Context): BotDatabase =
            Room.databaseBuilder(context, BotDatabase::class.java, "bot.db")
                .addMigrations(MIGRATION_1_2).build()
    }
}
