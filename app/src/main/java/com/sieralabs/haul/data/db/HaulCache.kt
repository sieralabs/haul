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
import androidx.room.Transaction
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
    val detailsRedacted: Boolean = false,
)

@Dao
interface InventorySnapshotDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(snapshot: InventorySnapshotEntity)

    @Query("SELECT * FROM inventory_snapshots WHERE walletAddress = :walletAddress AND network = :network")
    suspend fun get(walletAddress: String, network: String): InventorySnapshotEntity?
}

data class ReceiptLedgerTotals(
    val reclaimedLamports: Long,
    val accountsClosed: Int,
)

@Dao
abstract class ReceiptHistoryDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    abstract suspend fun insertIgnoring(receipt: ReceiptHistoryEntity): Long

    @Query(
        """
        UPDATE receipt_history SET
            walletAddress = :walletAddress,
            network = :network,
            action = :action,
            status = :status,
            confirmedNetLamports = :confirmedNetLamports,
            accountsClosedCount = :accountsClosedCount,
            payloadJson = :payloadJson,
            recordedAtMillis = :recordedAtMillis,
            detailsRedacted = :detailsRedacted
        WHERE signature = :signature
          AND NOT (
              (status IN ('confirmed', 'failed') AND :status IN ('pending', 'expired'))
              OR (detailsRedacted = 0 AND :detailsRedacted = 1)
          )
        """,
    )
    abstract suspend fun updatePreservingTerminal(
        signature: String,
        walletAddress: String,
        network: String,
        action: String,
        status: String,
        confirmedNetLamports: Long,
        accountsClosedCount: Int,
        payloadJson: String,
        recordedAtMillis: Long,
        detailsRedacted: Boolean,
    ): Int

    @Transaction
    open suspend fun upsert(receipt: ReceiptHistoryEntity): ReceiptHistoryEntity {
        insertIgnoring(receipt)
        updatePreservingTerminal(
            signature = receipt.signature,
            walletAddress = receipt.walletAddress,
            network = receipt.network,
            action = receipt.action,
            status = receipt.status,
            confirmedNetLamports = receipt.confirmedNetLamports,
            accountsClosedCount = receipt.accountsClosedCount,
            payloadJson = receipt.payloadJson,
            recordedAtMillis = receipt.recordedAtMillis,
            detailsRedacted = receipt.detailsRedacted,
        )
        return requireNotNull(get(receipt.signature))
    }

    @Query("SELECT * FROM receipt_history WHERE walletAddress = :walletAddress AND network = :network ORDER BY recordedAtMillis DESC")
    abstract fun observeScoped(walletAddress: String, network: String): Flow<List<ReceiptHistoryEntity>>

    @Query(
        """
        SELECT
            COALESCE(SUM(CASE
                WHEN status = 'confirmed' AND action = 'burn-close' AND confirmedNetLamports > 0
                THEN confirmedNetLamports ELSE 0 END), 0) AS reclaimedLamports,
            COALESCE(SUM(CASE
                WHEN status = 'confirmed' THEN accountsClosedCount ELSE 0 END), 0) AS accountsClosed
        FROM receipt_history
        WHERE walletAddress = :walletAddress AND network = :network
        """,
    )
    abstract fun observeScopedTotals(walletAddress: String, network: String): Flow<ReceiptLedgerTotals>

    @Query("SELECT * FROM receipt_history WHERE signature = :signature LIMIT 1")
    abstract suspend fun get(signature: String): ReceiptHistoryEntity?
}

@Database(
    entities = [InventorySnapshotEntity::class, ReceiptHistoryEntity::class],
    version = 3,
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

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE receipt_history ADD COLUMN detailsRedacted INTEGER NOT NULL DEFAULT 0")
            }
        }

        fun get(context: Context): HaulCacheDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, HaulCacheDatabase::class.java, "haul-cache.db")
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                .build()
                .also { instance = it }
        }
    }
}
