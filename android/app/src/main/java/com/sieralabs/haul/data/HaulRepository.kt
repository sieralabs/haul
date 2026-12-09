package com.sieralabs.haul.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.sieralabs.haul.data.api.BurnClosePlanDto
import com.sieralabs.haul.data.api.BurnPrepareRequest
import com.sieralabs.haul.data.api.GenesisLaneDto
import com.sieralabs.haul.data.api.HaulApiClient
import com.sieralabs.haul.data.api.InventoryResponseDto
import com.sieralabs.haul.data.api.ReceiptDto
import com.sieralabs.haul.data.api.ReceiptRequest
import com.sieralabs.haul.data.api.SellPreparationDto
import com.sieralabs.haul.data.api.SkrPanelDto
import com.sieralabs.haul.data.db.HaulCacheDatabase
import com.sieralabs.haul.data.db.InventorySnapshotEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json

private val Context.haulDataStore by preferencesDataStore("haul-settings")

class HaulRepository(
    private val appContext: Context,
    private val api: HaulApiClient,
    private val db: HaulCacheDatabase = HaulCacheDatabase.get(appContext),
) {
    private val json = Json { ignoreUnknownKeys = true; explicitNulls = false }
    private val watchAddressKey = stringPreferencesKey("watch_address")
    private val networkKey = stringPreferencesKey("network")
    private val lastActiveAddressKey = stringPreferencesKey("last_active_address")

    val watchAddress: Flow<String?> = appContext.haulDataStore.data.map { it[watchAddressKey] }
    val network: Flow<String> = appContext.haulDataStore.data.map { it[networkKey] ?: "mainnet" }
    val lastActiveAddress: Flow<String?> = appContext.haulDataStore.data.map { it[lastActiveAddressKey] }

    suspend fun setWatchAddress(address: String?) {
        appContext.haulDataStore.edit { prefs ->
            if (address.isNullOrBlank()) prefs.remove(watchAddressKey) else prefs[watchAddressKey] = address.trim()
        }
    }

    suspend fun setLastActiveAddress(address: String?) {
        appContext.haulDataStore.edit { prefs ->
            if (address.isNullOrBlank()) prefs.remove(lastActiveAddressKey) else prefs[lastActiveAddressKey] = address
        }
    }

    suspend fun setNetwork(network: String) {
        appContext.haulDataStore.edit { it[networkKey] = network }
    }

    suspend fun refreshInventory(address: String, network: String, watch: Boolean): InventoryResponseDto {
        return try {
            val response = api.inventory(address, network, watch)
            db.inventorySnapshots().upsert(InventorySnapshotEntity(address, network, json.encodeToString(InventoryResponseDto.serializer(), response), response.fetchedAt))
            response
        } catch (error: Exception) {
            val cached = cachedInventory(address, network)
            if (cached != null) cached else throw error
        }
    }

    suspend fun cachedInventory(address: String, network: String): InventoryResponseDto? {
        val row = db.inventorySnapshots().get(address, network) ?: return null
        return runCatching { json.decodeFromString(InventoryResponseDto.serializer(), row.payloadJson) }.getOrNull()
    }

    suspend fun setPin(walletAddress: String, mint: String, pinned: Boolean) = api.setPin(walletAddress, mint, pinned)

    suspend fun prepareBurnClose(owner: String, network: String, tokenAccounts: List<String>, allowNonZeroBurn: Boolean): BurnClosePlanDto =
        api.prepareBurnClose(BurnPrepareRequest(owner, network, tokenAccounts, allowNonZeroBurn))

    suspend fun prepareSell(owner: String, mint: String, amountRaw: String): SellPreparationDto =
        api.prepareSell(owner, mint, amountRaw)

    suspend fun recordReceipt(request: ReceiptRequest): ReceiptDto = api.recordReceipt(request)

    suspend fun refreshReceipt(signature: String, owner: String, network: String): ReceiptDto =
        api.refreshReceipt(signature, owner, network)

    suspend fun genesis(address: String): GenesisLaneDto = api.genesis(address)

    suspend fun skr(address: String): SkrPanelDto = api.skr(address)
}
