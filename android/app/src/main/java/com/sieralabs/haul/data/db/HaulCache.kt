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

@Entity(tableName = "inventory_snapshots", primaryKeys = ["walletAddress", "network"])
data class InventorySnapshotEntity(
    val walletAddress: String,
    val network: String,
    val payloadJson: String,
    val fetchedAt: String,
)

@Dao
interface InventorySnapshotDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(snapshot: InventorySnapshotEntity)

    @Query("SELECT * FROM inventory_snapshots WHERE walletAddress = :walletAddress AND network = :network")
    suspend fun get(walletAddress: String, network: String): InventorySnapshotEntity?
}

@Database(entities = [InventorySnapshotEntity::class], version = 1, exportSchema = false)
abstract class HaulCacheDatabase : RoomDatabase() {
    abstract fun inventorySnapshots(): InventorySnapshotDao

    companion object {
        @Volatile private var instance: HaulCacheDatabase? = null

        fun get(context: Context): HaulCacheDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, HaulCacheDatabase::class.java, "haul-cache.db")
                .fallbackToDestructiveMigration(false)
                .build()
                .also { instance = it }
        }
    }
}
