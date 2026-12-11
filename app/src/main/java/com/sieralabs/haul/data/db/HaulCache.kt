package com.sieralabs.haul.data.db

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "inventory_snapshots", primaryKeys = ["walletAddress", "network"])
data class InventorySnapshotEntity(
    val walletAddress: String,
    val network: String,
    val payloadJson: String,
    val fetchedAt: String,
)

@Entity(tableName = "receipt_history")
data class ReceiptHistoryEntity(
    @PrimaryKey val signature: String,
    val walletAddress: String,
    val network: String,
    val action: String,
    val status: String,
    val confirmedNetLamports: Long,
    val accountsClosedCount: Int,
    val payloadJson: String,
    val recordedAtMillis: Long,
)

@Dao
interface InventorySnapshotDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(snapshot: InventorySnapshotEntity)

    @Query("SELECT * FROM inventory_snapshots WHERE walletAddress = :walletAddress AND network = :network")
    suspend fun get(walletAddress: String, network: String): InventorySnapshotEntity?
}

@Dao
interface ReceiptHistoryDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(receipt: ReceiptHistoryEntity)

    @Query("SELECT * FROM receipt_history ORDER BY recordedAtMillis DESC LIMIT :limit")
    fun observeRecent(limit: Int = 25): Flow<List<ReceiptHistoryEntity>>

    @Query("SELECT * FROM receipt_history WHERE signature = :signature LIMIT 1")
    suspend fun get(signature: String): ReceiptHistoryEntity?
}

@Database(
    entities = [InventorySnapshotEntity::class, ReceiptHistoryEntity::class],
    version = 2,
    exportSchema = false,
)
abstract class HaulCacheDatabase : RoomDatabase() {
    abstract fun inventorySnapshots(): InventorySnapshotDao
    abstract fun receiptHistory(): ReceiptHistoryDao

    companion object {
        @Volatile private var instance: HaulCacheDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `receipt_history` (
                        `signature` TEXT NOT NULL,
                        `walletAddress` TEXT NOT NULL,
                        `network` TEXT NOT NULL,
                        `action` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `confirmedNetLamports` INTEGER NOT NULL,
                        `accountsClosedCount` INTEGER NOT NULL,
                        `payloadJson` TEXT NOT NULL,
                        `recordedAtMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`signature`)
                    )
                    """.trimIndent(),
                )
            }
        }

        fun get(context: Context): HaulCacheDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, HaulCacheDatabase::class.java, "haul-cache.db")
                .addMigrations(MIGRATION_1_2)
                .fallbackToDestructiveMigration(false)
                .build()
                .also { instance = it }
        }
    }
}
