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
import androidx.room.Update
import com.sieralabs.haul.data.api.ReceiptDto
import com.sieralabs.haul.data.api.decodeStoredReceiptPayload
import kotlinx.serialization.json.Json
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

private val receiptPayloadJson = Json { ignoreUnknownKeys = true; explicitNulls = false; encodeDefaults = true }

private fun mergeRedactedReceiptPayload(stored: ReceiptHistoryEntity, incoming: ReceiptHistoryEntity): ReceiptHistoryEntity {
    val storedReceipt = runCatching { decodeStoredReceiptPayload(receiptPayloadJson, stored.payloadJson).copy(detailsRedacted = stored.detailsRedacted) }.getOrNull() ?: return incoming
    val incomingReceipt = runCatching { decodeStoredReceiptPayload(receiptPayloadJson, incoming.payloadJson).copy(detailsRedacted = incoming.detailsRedacted) }.getOrNull() ?: return incoming
    val canReuseVerifiedDetails = storedReceipt.status == "confirmed" && incomingReceipt.status == "confirmed"
    val mergedReceipt = if (canReuseVerifiedDetails) {
        incomingReceipt.copy(
            accountsClosed = storedReceipt.accountsClosed,
            retainedHoldings = storedReceipt.retainedHoldings,
            grossReclaimLamports = incomingReceipt.grossReclaimLamports ?: storedReceipt.grossReclaimLamports,
            detailsRedacted = false,
        )
    } else {
        incomingReceipt.copy(
            accountsClosed = emptyList(),
            retainedHoldings = emptyList(),
            detailsRedacted = true,
        )
    }
    return incoming.copy(
        accountsClosedCount = mergedReceipt.accountsClosed.size,
        payloadJson = receiptPayloadJson.encodeToString(ReceiptDto.serializer(), mergedReceipt),
        detailsRedacted = mergedReceipt.detailsRedacted,
    )
}

@Dao
abstract class ReceiptHistoryDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    abstract suspend fun insertIgnoring(receipt: ReceiptHistoryEntity): Long

    @Update
    abstract suspend fun update(receipt: ReceiptHistoryEntity): Int

    @Transaction
    open suspend fun upsert(receipt: ReceiptHistoryEntity): ReceiptHistoryEntity {
        insertIgnoring(receipt)
        val stored = requireNotNull(get(receipt.signature))
        val storedIsTerminal = stored.status == "confirmed" || stored.status == "failed"
        val incomingIsTerminal = receipt.status == "confirmed" || receipt.status == "failed"
        val merged = when {
            storedIsTerminal && !incomingIsTerminal -> stored
            !stored.detailsRedacted && receipt.detailsRedacted -> mergeRedactedReceiptPayload(stored, receipt)
            else -> receipt
        }
        update(merged)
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
                val hasDetailsRedacted = db.query("PRAGMA table_info(receipt_history)").use { cursor ->
                    var found = false
                    while (cursor.moveToNext()) {
                        if (cursor.getString(1) == "detailsRedacted") found = true
                    }
                    found
                }
                if (!hasDetailsRedacted) {
                    db.execSQL("ALTER TABLE receipt_history ADD COLUMN detailsRedacted INTEGER NOT NULL DEFAULT 0")
                }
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
