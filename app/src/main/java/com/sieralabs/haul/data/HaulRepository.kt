package com.sieralabs.haul.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.sieralabs.haul.data.api.BurnClosePlanDto
import com.sieralabs.haul.data.api.BurnPrepareRequest
import com.sieralabs.haul.data.api.GenesisLaneDto
import com.sieralabs.haul.data.api.HaulApiClient
import com.sieralabs.haul.data.api.InventoryResponseDto
import com.sieralabs.haul.data.api.ReceiptDto
import com.sieralabs.haul.data.api.decodeStoredReceiptPayload
import com.sieralabs.haul.data.api.ReceiptRequest
import com.sieralabs.haul.data.api.SellPreparationDto
import com.sieralabs.haul.data.api.SkrPanelDto
import com.sieralabs.haul.data.api.SubmitTransactionRequest
import com.sieralabs.haul.data.api.SiwsNonceResponse
import com.sieralabs.haul.data.api.SiwsVerifyRequest
import com.sieralabs.haul.data.api.SiwsVerifyResponse
import com.sieralabs.haul.data.db.HaulCacheDatabase
import com.sieralabs.haul.data.db.InventorySnapshotEntity
import com.sieralabs.haul.data.db.ReceiptHistoryEntity
import com.sieralabs.haul.data.db.ReceiptLedgerTotals
import java.io.File
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json


data class InventoryFetchResult(
    val inventory: InventoryResponseDto,
    val fromCache: Boolean,
)


class HaulRepository(
    private val appContext: Context,
    private val api: HaulApiClient,
    private val db: HaulCacheDatabase = HaulCacheDatabase.get(appContext),
) {
    companion object {
        private val receiptBackupLock = Any()
    }
    private val json = Json { ignoreUnknownKeys = true; explicitNulls = false; encodeDefaults = true }
    private val watchAddressKey = stringPreferencesKey("watch_address")
    private val networkKey = stringPreferencesKey("network")
    private val lastActiveAddressKey = stringPreferencesKey("last_active_address")
    private val sessionTokenKey = stringPreferencesKey("session_token")
    private val sessionExpiresAtKey = stringPreferencesKey("session_expires_at")
    private val pendingRecoveryStore = PendingRecoveryStore(appContext, json)
    private val receiptBackupFile = File(appContext.filesDir, "receipt-history-backup.jsonl")
    private val receiptBackupCompleteFile = File(appContext.filesDir, "receipt-history-backup.jsonl.complete")

    private fun moveArchiveIntoPlace(source: File, destination: File) {
        try {
            Files.move(source.toPath(), destination.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        } catch (_: AtomicMoveNotSupportedException) {
            Files.move(source.toPath(), destination.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
    }

    private fun mergeRedactedReceipt(existing: ReceiptDto, incoming: ReceiptDto): ReceiptDto {
        val canReuseConfirmedDetails = existing.status == "confirmed" && incoming.status == "confirmed"
        return if (canReuseConfirmedDetails) {
            incoming.copy(
                accountsClosed = existing.accountsClosed,
                retainedHoldings = existing.retainedHoldings,
                grossReclaimLamports = incoming.grossReclaimLamports ?: existing.grossReclaimLamports,
                detailsRedacted = existing.detailsRedacted,
            )
        } else {
            incoming.copy(
                accountsClosed = emptyList(),
                retainedHoldings = emptyList(),
                detailsRedacted = true,
            )
        }
    }

    val watchAddress: Flow<String?> = appContext.haulDataStore.data.map { it[watchAddressKey] }
    val network: Flow<String> = appContext.haulDataStore.data.map { it[networkKey] ?: "mainnet" }
    val lastActiveAddress: Flow<String?> = appContext.haulDataStore.data.map { it[lastActiveAddressKey] }
    val sessionToken: Flow<String?> = appContext.haulDataStore.data.map { it[sessionTokenKey] }
    val pendingReceiptRequests: Flow<List<ReceiptRequest>> = pendingRecoveryStore.pendingReceiptRequests

    fun receiptHistory(walletAddress: String?, network: String): Flow<List<ReceiptDto>> {
        if (walletAddress.isNullOrBlank()) return flowOf(emptyList())
        return flow {
            runCatching { restoreReceiptHistoryBackup() }
            db.receiptHistory().observeScoped(walletAddress, network).collect { rows ->
                emit(rows.mapNotNull { row ->
                    runCatching { decodeStoredReceiptPayload(json, row.payloadJson).copy(detailsRedacted = row.detailsRedacted) }.getOrNull()
                })
            }
        }
    }

    fun receiptLedgerTotals(walletAddress: String?, network: String): Flow<ReceiptLedgerTotals> {
        if (walletAddress.isNullOrBlank()) return flowOf(ReceiptLedgerTotals(0L, 0))
        return flow {
            runCatching { restoreReceiptHistoryBackup() }
            db.receiptHistory().observeScopedTotals(walletAddress, network).collect { emit(it) }
        }
    }

    private fun receiptEntity(receipt: ReceiptDto): ReceiptHistoryEntity {
        val timestamp = runCatching {
            java.time.Instant.parse(receipt.confirmedAt ?: receipt.createdAt).toEpochMilli()
        }.getOrDefault(System.currentTimeMillis())
        val netLamports = receipt.confirmedNetLamports
            ?: receipt.confirmedNetSol?.let { (it * 1_000_000_000.0).toLong() }
            ?: 0L
        return ReceiptHistoryEntity(
            signature = receipt.signature,
            walletAddress = receipt.walletAddress,
            network = receipt.network,
            action = receipt.action,
            status = receipt.status,
            confirmedNetLamports = netLamports,
            accountsClosedCount = receipt.accountsClosed.size,
            payloadJson = json.encodeToString(ReceiptDto.serializer(), receipt),
            recordedAtMillis = timestamp,
            detailsRedacted = receipt.detailsRedacted,
        )
    }

    private suspend fun storedReceiptForArchive(signature: String): ReceiptDto? {
        return try {
            db.receiptHistory().get(signature)?.let { storedEntity ->
                runCatching {
                    decodeStoredReceiptPayload(json, storedEntity.payloadJson).copy(detailsRedacted = storedEntity.detailsRedacted)
                }.getOrNull()
            }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            null
        }
    }

    private suspend fun persistReceiptBackup(receipt: ReceiptDto) {
        val receiptForArchive = if (!receipt.detailsRedacted) {
            receipt
        } else {
            storedReceiptForArchive(receipt.signature)?.let { mergeRedactedReceipt(it, receipt) } ?: receipt
        }
        val encoded = json.encodeToString(ReceiptDto.serializer(), receiptForArchive)
        synchronized(receiptBackupLock) {
            val existingLines = if (receiptBackupFile.isFile) receiptBackupFile.readLines() else emptyList()
            var replaced = false
            val merged = existingLines.mapNotNull { line ->
                if (line.isBlank()) return@mapNotNull null
                val existingReceipt = runCatching { decodeStoredReceiptPayload(json, line) }.getOrNull() ?: return@mapNotNull null
                if (existingReceipt.signature != receiptForArchive.signature) {
                    line
                } else {
                    replaced = true
                    val existingIsTerminal = existingReceipt.status == "confirmed" || existingReceipt.status == "failed"
                    val incomingIsTerminal = receiptForArchive.status == "confirmed" || receiptForArchive.status == "failed"
                    val replacement = when {
                        existingIsTerminal && !incomingIsTerminal -> existingReceipt
                        receiptForArchive.detailsRedacted -> mergeRedactedReceipt(existingReceipt, receiptForArchive)
                        else -> receiptForArchive
                    }
                    json.encodeToString(ReceiptDto.serializer(), replacement)
                }
            }
            receiptBackupFile.parentFile?.mkdirs()
            val temporary = File(receiptBackupFile.parentFile, receiptBackupFile.name + ".tmp")
            temporary.writeText((merged + if (replaced) emptyList() else listOf(encoded)).joinToString("\n") + "\n")
            moveArchiveIntoPlace(temporary, receiptBackupCompleteFile)
            moveArchiveIntoPlace(receiptBackupCompleteFile, receiptBackupFile)
        }
    }

    suspend fun restoreReceiptHistoryBackup() {
        synchronized(receiptBackupLock) {
            if (receiptBackupCompleteFile.isFile) {
                runCatching { moveArchiveIntoPlace(receiptBackupCompleteFile, receiptBackupFile) }
            }
        }
        val lines = synchronized(receiptBackupLock) {
            if (receiptBackupFile.isFile) receiptBackupFile.readLines() else emptyList()
        }
        lines.filter { it.isNotBlank() }.forEach { line ->
            val receipt = runCatching { decodeStoredReceiptPayload(json, line) }.getOrNull() ?: return@forEach
            val stored = db.receiptHistory().get(receipt.signature)
            val storedIsTerminal = stored?.status == "confirmed" || stored?.status == "failed"
            val backupIsTerminal = receipt.status == "confirmed" || receipt.status == "failed"
            val backupRestoresDetails = stored?.detailsRedacted == true && !receipt.detailsRedacted
            if (stored == null || (!storedIsTerminal && backupIsTerminal) || backupRestoresDetails) {
                db.receiptHistory().upsert(receiptEntity(receipt))
            }
        }
    }

    suspend fun saveReceiptHistory(receipt: ReceiptDto): ReceiptDto {
        val entity = receiptEntity(receipt)
        persistReceiptBackup(receipt)
        val acceptedEntity = db.receiptHistory().upsert(entity)
        return runCatching { decodeStoredReceiptPayload(json, acceptedEntity.payloadJson).copy(detailsRedacted = acceptedEntity.detailsRedacted) }.getOrDefault(receipt)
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

    suspend fun savePendingRecovery(request: ReceiptRequest, transactionBase64: String) =
        pendingRecoveryStore.savePendingRecovery(request, transactionBase64)

    suspend fun clearPendingRecovery(signature: String) = pendingRecoveryStore.clearPendingRecovery(signature)

    suspend fun pendingSignedTransaction(signature: String): String? = pendingRecoveryStore.pendingSignedTransaction(signature)

    suspend fun notificationCursor(walletAddress: String, network: String): Set<String>? {
        val key = stringPreferencesKey("notification_cursor_${network}_$walletAddress")
        val prefs = appContext.haulDataStore.data.first()[key]
        return prefs?.split('\n')?.filter { it.isNotBlank() }?.toSet()
    }

    suspend fun saveNotificationCursor(walletAddress: String, network: String, keys: Set<String>) {
        val key = stringPreferencesKey("notification_cursor_${network}_$walletAddress")
        appContext.haulDataStore.edit { it[key] = keys.joinToString("\n") }
    }


    suspend fun refreshInventoryDetailed(address: String, network: String, watch: Boolean): InventoryFetchResult {
        return try {
            val response = api.inventory(address, network, watch)
            db.inventorySnapshots().upsert(InventorySnapshotEntity(address, network, json.encodeToString(InventoryResponseDto.serializer(), response.publicCacheCopy()), response.fetchedAt))
            InventoryFetchResult(response, fromCache = false)
        } catch (error: Exception) {
            val cached = cachedInventory(address, network)
            if (cached != null) InventoryFetchResult(cached, fromCache = true) else throw error
        }
    }

    suspend fun refreshInventory(address: String, network: String, watch: Boolean): InventoryResponseDto =
        refreshInventoryDetailed(address, network, watch).inventory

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

    suspend fun subscribeWebhook(walletAddress: String, network: String) = api.subscribeWebhook(walletAddress, network)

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
