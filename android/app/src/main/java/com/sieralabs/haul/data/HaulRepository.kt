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
import com.sieralabs.haul.data.api.SubmitTransactionRequest
import com.sieralabs.haul.data.api.SiwsNonceResponse
import com.sieralabs.haul.data.api.SiwsVerifyRequest
import com.sieralabs.haul.data.api.SiwsVerifyResponse
import com.sieralabs.haul.data.db.HaulCacheDatabase
import com.sieralabs.haul.data.db.InventorySnapshotEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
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
    private val sessionTokenKey = stringPreferencesKey("session_token")
    private val pendingReceiptKey = stringPreferencesKey("pending_receipt_requests")
    private val legacyPendingReceiptKey = stringPreferencesKey("pending_receipt_request")
    private val sessionExpiresAtKey = stringPreferencesKey("session_expires_at")
    private val pendingSignedTransactionsKey = stringPreferencesKey("pending_signed_transactions")

    val watchAddress: Flow<String?> = appContext.haulDataStore.data.map { it[watchAddressKey] }
    val network: Flow<String> = appContext.haulDataStore.data.map { it[networkKey] ?: "mainnet" }
    val lastActiveAddress: Flow<String?> = appContext.haulDataStore.data.map { it[lastActiveAddressKey] }
    val sessionToken: Flow<String?> = appContext.haulDataStore.data.map { it[sessionTokenKey] }
    val pendingReceiptRequests: Flow<List<ReceiptRequest>> = appContext.haulDataStore.data.map { prefs ->
        val current = prefs[pendingReceiptKey].orEmpty().split('\n').filter { it.isNotBlank() }
        val legacy = prefs[legacyPendingReceiptKey].orEmpty().split('\n').filter { it.isNotBlank() }
        (current + legacy).mapNotNull { encoded ->
            runCatching { json.decodeFromString(ReceiptRequest.serializer(), encoded) }.getOrNull()
        }.distinctBy { it.signature }
    }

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

    suspend fun setSessionToken(token: String?, expiresAtIso: String? = null) {
        api.sessionToken = token
        appContext.haulDataStore.edit { prefs ->
            if (token.isNullOrBlank()) {
                prefs.remove(sessionTokenKey)
                prefs.remove(sessionExpiresAtKey)
            } else {
                prefs[sessionTokenKey] = token
                expiresAtIso?.let { prefs[sessionExpiresAtKey] = it }
            }
        }
    }

    suspend fun sessionExpiresAtMillis(): Long? {
        val raw = appContext.haulDataStore.data.first()[sessionExpiresAtKey] ?: return null
        return runCatching { java.time.Instant.parse(raw).toEpochMilli() }.getOrNull()
    }

    fun restoreSessionToken(token: String?) {
        api.sessionToken = token
    }

    suspend fun savePendingReceipt(request: ReceiptRequest) {
        appContext.haulDataStore.edit { prefs ->
            val currentEntries = prefs[pendingReceiptKey].orEmpty().split('\n').filter { it.isNotBlank() }.mapNotNull { encoded ->
                runCatching { json.decodeFromString(ReceiptRequest.serializer(), encoded) }.getOrNull()
            }
            val legacyEntries = prefs[legacyPendingReceiptKey].orEmpty().split('\n').filter { it.isNotBlank() }.mapNotNull { encoded ->
                runCatching { json.decodeFromString(ReceiptRequest.serializer(), encoded) }.getOrNull()
            }
            val existing = (currentEntries + legacyEntries).distinctBy { it.signature }.filterNot { it.signature == request.signature }
            prefs.remove(legacyPendingReceiptKey)
            prefs[pendingReceiptKey] = (existing + request).joinToString("\n") { json.encodeToString(ReceiptRequest.serializer(), it) }
        }
    }

    suspend fun clearPendingReceipt(signature: String) {
        appContext.haulDataStore.edit { prefs ->
            val remaining = prefs[pendingReceiptKey].orEmpty().split('\n').filter { it.isNotBlank() }.mapNotNull { encoded ->
                runCatching { json.decodeFromString(ReceiptRequest.serializer(), encoded) }.getOrNull()
            }.filterNot { it.signature == signature }
            if (remaining.isEmpty()) prefs.remove(pendingReceiptKey)
            else prefs[pendingReceiptKey] = remaining.joinToString("\n") { json.encodeToString(ReceiptRequest.serializer(), it) }
            val legacyRemaining = prefs[legacyPendingReceiptKey].orEmpty().split('\n').filter { it.isNotBlank() }.mapNotNull { encoded ->
                runCatching { json.decodeFromString(ReceiptRequest.serializer(), encoded) }.getOrNull()
            }.filterNot { it.signature == signature }
            if (legacyRemaining.isEmpty()) prefs.remove(legacyPendingReceiptKey)
            else prefs[legacyPendingReceiptKey] = legacyRemaining.joinToString("\n") { json.encodeToString(ReceiptRequest.serializer(), it) }
        }
    }

    suspend fun savePendingSignedTransaction(signature: String, transactionBase64: String) {
        appContext.haulDataStore.edit { prefs ->
            val entries = prefs[pendingSignedTransactionsKey].orEmpty().split('\n').filter { it.isNotBlank() }
                .mapNotNull { it.split(':', limit = 2).takeIf { parts -> parts.size == 2 }?.let { parts -> parts[0] to parts[1] } }
                .filterNot { it.first == signature }
            prefs[pendingSignedTransactionsKey] = (entries + (signature to transactionBase64)).joinToString("\n") { "${it.first}:${it.second}" }
        }
    }

    suspend fun savePendingRecovery(request: ReceiptRequest, transactionBase64: String) {
        appContext.haulDataStore.edit { prefs ->
            val currentEntries = prefs[pendingReceiptKey].orEmpty().split('\n').filter { it.isNotBlank() }.mapNotNull { encoded ->
                runCatching { json.decodeFromString(ReceiptRequest.serializer(), encoded) }.getOrNull()
            }
            val legacyEntries = prefs[legacyPendingReceiptKey].orEmpty().split('\n').filter { it.isNotBlank() }.mapNotNull { encoded ->
                runCatching { json.decodeFromString(ReceiptRequest.serializer(), encoded) }.getOrNull()
            }
            val existing = (currentEntries + legacyEntries).distinctBy { it.signature }.filterNot { it.signature == request.signature }
            prefs.remove(legacyPendingReceiptKey)
            prefs[pendingReceiptKey] = (existing + request).joinToString("\n") { json.encodeToString(ReceiptRequest.serializer(), it) }
            val entries = prefs[pendingSignedTransactionsKey].orEmpty().split('\n').filter { it.isNotBlank() }
                .mapNotNull { it.split(':', limit = 2).takeIf { parts -> parts.size == 2 }?.let { parts -> parts[0] to parts[1] } }
                .filterNot { it.first == request.signature }
            prefs[pendingSignedTransactionsKey] = (entries + (request.signature to transactionBase64)).joinToString("\n") { "${it.first}:${it.second}" }
        }
    }

    suspend fun clearPendingRecovery(signature: String) {
        appContext.haulDataStore.edit { prefs ->
            val remaining = prefs[pendingReceiptKey].orEmpty().split('\n').filter { it.isNotBlank() }.mapNotNull { encoded ->
                runCatching { json.decodeFromString(ReceiptRequest.serializer(), encoded) }.getOrNull()
            }.filterNot { it.signature == signature }
            if (remaining.isEmpty()) prefs.remove(pendingReceiptKey)
            else prefs[pendingReceiptKey] = remaining.joinToString("\n") { json.encodeToString(ReceiptRequest.serializer(), it) }
            val legacyRemaining = prefs[legacyPendingReceiptKey].orEmpty().split('\n').filter { it.isNotBlank() }.mapNotNull { encoded ->
                runCatching { json.decodeFromString(ReceiptRequest.serializer(), encoded) }.getOrNull()
            }.filterNot { it.signature == signature }
            if (legacyRemaining.isEmpty()) prefs.remove(legacyPendingReceiptKey)
            else prefs[legacyPendingReceiptKey] = legacyRemaining.joinToString("\n") { json.encodeToString(ReceiptRequest.serializer(), it) }
            val entries = prefs[pendingSignedTransactionsKey].orEmpty().split('\n').filter { it.isNotBlank() && !it.startsWith("$signature:") }
            if (entries.isEmpty()) prefs.remove(pendingSignedTransactionsKey) else prefs[pendingSignedTransactionsKey] = entries.joinToString("\n")
        }
    }

    suspend fun pendingSignedTransaction(signature: String): String? {
        return appContext.haulDataStore.data.first()[pendingSignedTransactionsKey].orEmpty().split('\n').firstOrNull { it.startsWith("$signature:") }?.substringAfter(':')
    }

    suspend fun clearPendingSignedTransaction(signature: String) {
        appContext.haulDataStore.edit { prefs ->
            val entries = prefs[pendingSignedTransactionsKey].orEmpty().split('\n').filter { it.isNotBlank() && !it.startsWith("$signature:") }
            if (entries.isEmpty()) prefs.remove(pendingSignedTransactionsKey) else prefs[pendingSignedTransactionsKey] = entries.joinToString("\n")
        }
    }

    suspend fun notificationCursor(walletAddress: String, network: String): Set<String>? {
        val key = stringPreferencesKey("notification_cursor_${network}_$walletAddress")
        val prefs = appContext.haulDataStore.data.first()[key]
        return prefs?.split('\n')?.filter { it.isNotBlank() }?.toSet()
    }

    suspend fun saveNotificationCursor(walletAddress: String, network: String, keys: Set<String>) {
        val key = stringPreferencesKey("notification_cursor_${network}_$walletAddress")
        appContext.haulDataStore.edit { it[key] = keys.joinToString("\n") }
    }


    suspend fun refreshInventory(address: String, network: String, watch: Boolean): InventoryResponseDto {
        return try {
            val response = api.inventory(address, network, watch)
            db.inventorySnapshots().upsert(InventorySnapshotEntity(address, network, json.encodeToString(InventoryResponseDto.serializer(), response.publicCacheCopy()), response.fetchedAt))
            response
        } catch (error: Exception) {
            val cached = cachedInventory(address, network)
            if (cached != null) cached else throw error
        }
    }

    suspend fun cachedInventory(address: String, network: String): InventoryResponseDto? {
        val row = db.inventorySnapshots().get(address, network) ?: return null
        return runCatching { json.decodeFromString(InventoryResponseDto.serializer(), row.payloadJson).publicCacheCopy() }.getOrNull()
    }

    private fun InventoryResponseDto.publicCacheCopy(): InventoryResponseDto {
        val publicAccounts = accounts.map { account ->
            if (account.exclusionReason == "pinned by user") {
                when {
                    account.nftLike -> account.copy(pinned = false, excluded = true, exclusionReason = "NFT-like holding is excluded")
                    account.state == "frozen" -> account.copy(pinned = false, excluded = true, exclusionReason = "frozen account")
                    else -> account.copy(pinned = false, excluded = false, exclusionReason = null)
                }
            } else account.copy(pinned = false)
        }
        val publicReclaimable = publicAccounts.filter { !it.excluded && it.state != "frozen" }.sumOf { it.lamports }
        return copy(
            accounts = publicAccounts,
            reclaimableLamports = publicReclaimable,
            reclaimableSol = publicReclaimable / 1_000_000_000.0,
        )
    }

    suspend fun setPin(walletAddress: String, mint: String, pinned: Boolean) = api.setPin(walletAddress, mint, pinned)

    suspend fun prepareBurnClose(owner: String, network: String, tokenAccounts: List<String>, allowNonZeroBurn: Boolean): BurnClosePlanDto =
        api.prepareBurnClose(BurnPrepareRequest(owner, network, tokenAccounts, allowNonZeroBurn))

    suspend fun prepareSell(owner: String, network: String, mint: String, amountRaw: String, tokenAccount: String): SellPreparationDto =
        api.prepareSell(owner, network, mint, amountRaw, tokenAccount)

    suspend fun submitTransaction(owner: String, network: String, transactionBase64: String): String =
        api.submitTransaction(SubmitTransactionRequest(owner, network, transactionBase64)).signature

    suspend fun recordReceipt(request: ReceiptRequest): ReceiptDto = api.recordReceipt(request)

    suspend fun refreshReceipt(signature: String, owner: String, network: String): ReceiptDto =
        api.refreshReceipt(signature, owner, network)

    suspend fun genesis(address: String): GenesisLaneDto = api.genesis(address)

    suspend fun skr(address: String): SkrPanelDto = api.skr(address)

    suspend fun siwsNonce(walletAddress: String, network: String): SiwsNonceResponse =
        api.siwsNonce(walletAddress, network)

    suspend fun siwsVerify(request: SiwsVerifyRequest): SiwsVerifyResponse = api.siwsVerify(request)
}
