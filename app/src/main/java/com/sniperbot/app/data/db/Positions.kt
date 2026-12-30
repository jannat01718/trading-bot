package com.sniperbot.app.data.db

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Update
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

/** Paper পজিশন। দাম ও পরিমাণ String; closedAt null মানে খোলা। */
@Entity(tableName = "positions", indices = [Index("mint")])
data class Position(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val mint: String,
    val shadow: Boolean,
    val openedAt: Long,
    val entryPrice: String,
    val breakevenPrice: String,
    val tokensLeft: String,
    val costSol: String,
    val receivedSol: String,
    val high: String,
    val breakevenArmed: Boolean,
    val tookProfit: Boolean,
    val leftFlatBand: Boolean,
    val closedAt: Long? = null,
    val exitReason: String? = null,
)

interface PositionStore {
    suspend fun insert(row: Position): Long
    suspend fun update(row: Position)
    suspend fun open(): List<Position>
    suspend fun countFor(mint: String): Int
}

@Dao
interface PositionDao : PositionStore {
    @Insert override suspend fun insert(row: Position): Long
    @Update override suspend fun update(row: Position)

    @Query("SELECT * FROM positions WHERE closedAt IS NULL")
    override suspend fun open(): List<Position>

    @Query("SELECT COUNT(*) FROM positions WHERE mint = :mint")
    override suspend fun countFor(mint: String): Int

    @Query("SELECT * FROM positions WHERE shadow = 0")
    suspend fun paper(): List<Position>

    @Query("SELECT * FROM positions ORDER BY openedAt DESC LIMIT 200")
    fun latest(): Flow<List<Position>>
}

val MIGRATION_1_2 = object : androidx.room.migration.Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `positions` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`mint` TEXT NOT NULL, `shadow` INTEGER NOT NULL, `openedAt` INTEGER NOT NULL, " +
                "`entryPrice` TEXT NOT NULL, `breakevenPrice` TEXT NOT NULL, `tokensLeft` TEXT NOT NULL, " +
                "`costSol` TEXT NOT NULL, `receivedSol` TEXT NOT NULL, `high` TEXT NOT NULL, " +
                "`breakevenArmed` INTEGER NOT NULL, `tookProfit` INTEGER NOT NULL, " +
                "`leftFlatBand` INTEGER NOT NULL, `closedAt` INTEGER, `exitReason` TEXT)"
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_positions_mint` ON `positions` (`mint`)")
    }
}
