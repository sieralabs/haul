package com.sieralabs.haul

import android.content.Context
import android.graphics.Bitmap
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.sieralabs.haul.data.HaulRepository
import com.sieralabs.haul.data.api.HaulApiClient
import com.sieralabs.haul.data.api.ReceiptDto
import com.sieralabs.haul.data.api.decodeStoredReceiptPayload
import com.sieralabs.haul.data.db.HaulCacheDatabase
import com.sieralabs.haul.data.db.ReceiptHistoryEntity
import com.sieralabs.haul.ui.share.RECEIPT_CARD_HEIGHT
import com.sieralabs.haul.ui.share.RECEIPT_CARD_WIDTH
import com.sieralabs.haul.ui.share.renderReceiptBitmap
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = android.app.Application::class)
class HaulRobolectricTest {

    @Test
    fun appMetadataAndCoinGeckoAttribution_resourcesArePresent() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("Haul", context.getString(R.string.app_name))
        assertEquals("Data by CoinGecko API", context.getString(R.string.backend_attribution))
    }

    @Test
    fun uiStateWatchModeLock_tracksConnectedVsWatchedWallet() {
        val watchState = HaulUiState(
            connectedAddress = null,
            watchAddress = "D2ehKLUQApN8ZxcANjwuTJC7bk7BMJn2voofXy17tCrs",
        )
        assertTrue(watchState.watchOnly)
        assertEquals("D2ehKLUQApN8ZxcANjwuTJC7bk7BMJn2voofXy17tCrs", watchState.activeAddress)

        val connectedState = HaulUiState(
            connectedAddress = "SeekerWallet1111111111111111111111111111111",
            watchAddress = "D2ehKLUQApN8ZxcANjwuTJC7bk7BMJn2voofXy17tCrs",
            isSessionVerified = true,
        )
        assertFalse(connectedState.watchOnly)
        assertEquals("SeekerWallet1111111111111111111111111111111", connectedState.activeAddress)
    }

    @Test
    fun receiptShareCard_rendersValidPngBitmapForAllReceiptStatuses() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val receipts = listOf(
            ReceiptDto(
                signature = "eET5EUwqMMTZLUzbMYofX3CTaKaGLK6A4MrVY6sGrQsDZCRhpfCGG7pCbPSVA9XnuTpn74LdTs7RqEGWmcCEpdh",
                walletAddress = "Owner11111111111111111111111111111111111111",
                network = "devnet",
                action = "burn-close",
                feeLamports = 5_000L,
                grossReclaimLamports = 754_475L,
                confirmedNetLamports = 749_475L,
                confirmedNetSol = 0.000749475,
                accountsClosed = listOf("Acct111111111111111111111111111111111111111"),
                retainedHoldings = listOf("Mint111111111111111111111111111111111111111"),
                status = "confirmed",
                explorerUrl = "https://explorer.solana.com/tx/eET5EUwq?cluster=devnet",
                createdAt = "2026-05-22T12:00:00Z",
                confirmedAt = "2026-05-22T12:00:05Z",
            ),
            ReceiptDto(
                signature = "SellSig1111111111111111111111111111111111111111111111111111111111",
                walletAddress = "Owner11111111111111111111111111111111111111",
                network = "mainnet",
                action = "sell",
                feeLamports = 15_000L,
                confirmedNetLamports = 25_000_000L,
                confirmedNetSol = 0.025,
                status = "pending",
                explorerUrl = "https://explorer.solana.com/tx/SellSig111",
                createdAt = "2026-05-22T12:05:00Z",
            ),
            ReceiptDto(
                signature = "FailSig1111111111111111111111111111111111111111111111111111111111",
                walletAddress = "Owner11111111111111111111111111111111111111",
                network = "mainnet",
                action = "burn-close",
                feeLamports = 5_000L,
                confirmedNetLamports = -5_000L,
                confirmedNetSol = -0.000005,
                status = "failed",
                explorerUrl = "https://explorer.solana.com/tx/FailSig111",
                createdAt = "2026-05-22T12:06:00Z",
            ),
        )

        receipts.forEach { receipt ->
            val bitmap = renderReceiptBitmap(context, receipt)
            assertNotNull(bitmap)
            assertEquals(RECEIPT_CARD_WIDTH, bitmap.width)
            assertEquals(RECEIPT_CARD_HEIGHT, bitmap.height)
            assertEquals(Bitmap.Config.ARGB_8888, bitmap.config)
            bitmap.recycle()
        }
    }

    @Test
    fun receiptHistoryUpsert_neverRegressesTerminalRows() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, HaulCacheDatabase::class.java).allowMainThreadQueries().build()
        try {
            val pending = receiptEntity("SigTerminal", status = "pending", network = "mainnet")
            db.receiptHistory().upsert(pending)
            db.receiptHistory().upsert(pending.copy(status = "confirmed", confirmedNetLamports = 100L))
            db.receiptHistory().upsert(pending.copy(status = "pending", confirmedNetLamports = 0L))

            val stored = db.receiptHistory().get("SigTerminal")
            assertEquals("confirmed", stored?.status)
            assertEquals(100L, stored?.confirmedNetLamports)
        } finally {
            db.close()
        }
    }

    @Test
    fun receiptLedgerTotals_includeEveryScopedReceiptBeyondRecentPreview() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, HaulCacheDatabase::class.java).allowMainThreadQueries().build()
        try {
            repeat(26) { index ->
                db.receiptHistory().upsert(
                    receiptEntity(
                        signature = "MainnetSig$index",
                        status = "confirmed",
                        network = "mainnet",
                        confirmedNetLamports = 100L,
                        recordedAtMillis = index.toLong(),
                    ),
                )
            }
            db.receiptHistory().upsert(
                receiptEntity(
                    signature = "DevnetSig",
                    status = "confirmed",
                    network = "devnet",
                    confirmedNetLamports = 1_000L,
                ),
            )

            val totals = db.receiptHistory().observeScopedTotals("Wallet", "mainnet").first()
            assertEquals(2_600L, totals.reclaimedLamports)
            assertEquals(26, totals.accountsClosed)
            assertEquals(26, db.receiptHistory().observeScoped("Wallet", "mainnet").first().size)
            assertEquals(1, db.receiptHistory().observeScoped("Wallet", "devnet").first().size)
        } finally {
            db.close()
        }
    }

    @Test
    fun storedReceiptPayload_withoutProvenance_staysIncomplete() {
        val json = Json { ignoreUnknownKeys = true }
        val legacy = """{"signature":"LegacySig","walletAddress":"Wallet","network":"mainnet","action":"burn-close","accountsClosed":["Account"],"retainedHoldings":[],"status":"confirmed","explorerUrl":"https://explorer.solana.com/tx/LegacySig","createdAt":"2026-05-22T12:00:00Z"}"""
        val explicitRedacted = """{"signature":"RedactedSig","walletAddress":"Wallet","network":"mainnet","action":"burn-close","accountsClosed":[],"retainedHoldings":[],"status":"confirmed","explorerUrl":"https://explorer.solana.com/tx/RedactedSig","createdAt":"2026-05-22T12:00:00Z","detailsRedacted":true}"""

        assertTrue(decodeStoredReceiptPayload(json, legacy).detailsRedacted)
        assertTrue(decodeStoredReceiptPayload(json, explicitRedacted).detailsRedacted)
    }

    @Test
    fun redactedSave_preservesAmbiguousArchiveDetailsWithoutCompletingThem() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val backupFile = File(context.filesDir, "receipt-history-backup.jsonl")
        backupFile.delete()
        File(context.filesDir, "receipt-history-backup.jsonl.complete").delete()
        val db = Room.inMemoryDatabaseBuilder(context, HaulCacheDatabase::class.java).allowMainThreadQueries().build()
        try {
            backupFile.writeText("""{"signature":"LegacyArchiveSig","walletAddress":"Wallet","network":"mainnet","action":"burn-close","confirmedNetLamports":500,"accountsClosed":["LegacyAccount"],"retainedHoldings":[],"status":"confirmed","explorerUrl":"https://explorer.solana.com/tx/LegacyArchiveSig","createdAt":"2026-05-22T12:00:00Z"}""" + "\n")
            val repository = HaulRepository(context, HaulApiClient("http://127.0.0.1:3013"), db)
            repository.saveReceiptHistory(
                receiptDto("LegacyArchiveSig", status = "confirmed", confirmedNetLamports = 500L).copy(
                    accountsClosed = emptyList(),
                    retainedHoldings = emptyList(),
                    detailsRedacted = true,
                ),
            )

            val archived = decodeStoredReceiptPayload(Json { ignoreUnknownKeys = true }, backupFile.readLines().single())
            assertTrue(archived.detailsRedacted)
            assertEquals(listOf("LegacyAccount"), archived.accountsClosed)
        } finally {
            db.close()
            backupFile.delete()
            File(context.filesDir, "receipt-history-backup.jsonl.complete").delete()
        }
    }

    @Test
    fun redactedSave_repairsArchiveFromVerifiedRoomDetails() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val backupFile = File(context.filesDir, "receipt-history-backup.jsonl")
        backupFile.delete()
        File(context.filesDir, "receipt-history-backup.jsonl.complete").delete()
        val db = Room.inMemoryDatabaseBuilder(context, HaulCacheDatabase::class.java).allowMainThreadQueries().build()
        try {
            val repository = HaulRepository(context, HaulApiClient("http://127.0.0.1:3013"), db)
            repository.saveReceiptHistory(receiptDto("RepairArchiveSig", status = "confirmed", confirmedNetLamports = 500L))
            backupFile.writeText("""{"signature":"RepairArchiveSig","walletAddress":"Wallet","network":"mainnet","action":"burn-close","confirmedNetLamports":500,"accountsClosed":[],"retainedHoldings":[],"status":"confirmed","explorerUrl":"https://explorer.solana.com/tx/RepairArchiveSig","createdAt":"2026-05-22T12:00:00Z","detailsRedacted":true}""" + "\n")
            repository.saveReceiptHistory(
                receiptDto("RepairArchiveSig", status = "confirmed", confirmedNetLamports = 500L).copy(
                    accountsClosed = emptyList(),
                    retainedHoldings = emptyList(),
                    detailsRedacted = true,
                ),
            )

            val archived = decodeStoredReceiptPayload(Json { ignoreUnknownKeys = true }, backupFile.readLines().single())
            assertFalse(archived.detailsRedacted)
            assertEquals(listOf("Account"), archived.accountsClosed)
        } finally {
            db.close()
            backupFile.delete()
            File(context.filesDir, "receipt-history-backup.jsonl.complete").delete()
        }
    }

    @Test
    fun receiptBackup_survivesRoomLookupFailure() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val backupFile = File(context.filesDir, "receipt-history-backup.jsonl")
        backupFile.delete()
        File(context.filesDir, "receipt-history-backup.jsonl.complete").delete()
        val dbFile = context.getDatabasePath("failing-room.db")
        dbFile.parentFile?.mkdirs()
        dbFile.delete()
        dbFile.mkdir()
        val db = Room.databaseBuilder(context, HaulCacheDatabase::class.java, "failing-room.db").allowMainThreadQueries().build()
        try {
            val repository = HaulRepository(context, HaulApiClient("http://127.0.0.1:3013"), db)
            val result = runCatching {
                repository.saveReceiptHistory(
                    receiptDto("ArchiveWithoutRoomSig", status = "confirmed", confirmedNetLamports = 500L).copy(
                        accountsClosed = emptyList(),
                        retainedHoldings = emptyList(),
                        detailsRedacted = true,
                    ),
                )
            }

            assertTrue(result.isFailure)
            val archived = decodeStoredReceiptPayload(Json { ignoreUnknownKeys = true }, backupFile.readLines().single())
            assertEquals("ArchiveWithoutRoomSig", archived.signature)
            assertEquals("confirmed", archived.status)
            assertTrue(archived.detailsRedacted)
        } finally {
            backupFile.delete()
            File(context.filesDir, "receipt-history-backup.jsonl.complete").delete()
            dbFile.delete()
        }
    }

    @Test
    fun redactedTerminalReceipt_advancesStatusWithoutPromotingProvisionalDetails() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val backupFile = File(context.filesDir, "receipt-history-backup.jsonl")
        backupFile.delete()
        File(context.filesDir, "receipt-history-backup.jsonl.complete").delete()
        val db = Room.inMemoryDatabaseBuilder(context, HaulCacheDatabase::class.java).allowMainThreadQueries().build()
        try {
            val repository = HaulRepository(context, HaulApiClient("http://127.0.0.1:3013"), db)
            repository.saveReceiptHistory(receiptDto("RedactedMergeSig", status = "pending", confirmedNetLamports = null))
            val accepted = repository.saveReceiptHistory(
                receiptDto("RedactedMergeSig", status = "confirmed", confirmedNetLamports = 500L).copy(
                    accountsClosed = emptyList(),
                    retainedHoldings = emptyList(),
                    detailsRedacted = true,
                ),
            )

            assertEquals("confirmed", accepted.status)
            assertTrue(accepted.detailsRedacted)
            assertEquals(emptyList<String>(), accepted.accountsClosed)
            assertEquals(500L, accepted.confirmedNetLamports)
            val stored = db.receiptHistory().get("RedactedMergeSig")
            assertEquals("confirmed", stored?.status)
            assertEquals(0, stored?.accountsClosedCount)
        } finally {
            db.close()
            backupFile.delete()
            File(context.filesDir, "receipt-history-backup.jsonl.complete").delete()
        }
    }

    @Test
    fun receiptBackup_restoresFullDetailsOverRedactedTerminalRow() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val backupFile = File(context.filesDir, "receipt-history-backup.jsonl")
        backupFile.delete()
        File(context.filesDir, "receipt-history-backup.jsonl.complete").delete()
        val fullDb = Room.inMemoryDatabaseBuilder(context, HaulCacheDatabase::class.java).allowMainThreadQueries().build()
        try {
            HaulRepository(context, HaulApiClient("http://127.0.0.1:3013"), fullDb)
                .saveReceiptHistory(receiptDto("RestoreFullSig", status = "confirmed", confirmedNetLamports = 500L))
        } finally {
            fullDb.close()
        }

        val redactedDb = Room.inMemoryDatabaseBuilder(context, HaulCacheDatabase::class.java).allowMainThreadQueries().build()
        try {
            redactedDb.receiptHistory().upsert(
                receiptEntity("RestoreFullSig", status = "confirmed", network = "mainnet", confirmedNetLamports = 500L).copy(
                    payloadJson = """{"signature":"RestoreFullSig","walletAddress":"Wallet","network":"mainnet","action":"burn-close","confirmedNetLamports":500,"accountsClosed":[],"retainedHoldings":[],"status":"confirmed","explorerUrl":"https://explorer.solana.com/tx/RestoreFullSig","createdAt":"2026-05-22T12:00:00Z","detailsRedacted":true}""",
                    detailsRedacted = true,
                ),
            )
            HaulRepository(context, HaulApiClient("http://127.0.0.1:3013"), redactedDb).restoreReceiptHistoryBackup()

            val restored = redactedDb.receiptHistory().get("RestoreFullSig")
            assertEquals(false, restored?.detailsRedacted)
            assertEquals(1, restored?.accountsClosedCount)
            assertTrue(restored?.payloadJson?.contains("Account") == true)
        } finally {
            redactedDb.close()
            backupFile.delete()
            File(context.filesDir, "receipt-history-backup.jsonl.complete").delete()
        }
    }

    @Test
    fun receiptBackup_preservesTerminalRowsAndRestoresAfterDatabaseLoss() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val backupFile = File(context.filesDir, "receipt-history-backup.jsonl")
        backupFile.delete()
        File(context.filesDir, "receipt-history-backup.jsonl.complete").delete()
        val firstDb = Room.inMemoryDatabaseBuilder(context, HaulCacheDatabase::class.java).allowMainThreadQueries().build()
        try {
            val firstRepository = HaulRepository(context, HaulApiClient("http://127.0.0.1:3013"), firstDb)
            val confirmed = receiptDto("BackupSig", status = "confirmed", confirmedNetLamports = 500L)
            firstRepository.saveReceiptHistory(confirmed)
            val accepted = firstRepository.saveReceiptHistory(receiptDto("BackupSig", status = "pending", confirmedNetLamports = null))
            assertEquals("confirmed", accepted.status)
            assertEquals(500L, accepted.confirmedNetLamports)
            val redactedAccepted = firstRepository.saveReceiptHistory(
                receiptDto("BackupSig", status = "confirmed", confirmedNetLamports = 500L).copy(
                    accountsClosed = emptyList(),
                    retainedHoldings = emptyList(),
                    detailsRedacted = true,
                ),
            )
            assertFalse(redactedAccepted.detailsRedacted)
            assertEquals(listOf("Account"), redactedAccepted.accountsClosed)
        } finally {
            firstDb.close()
        }

        val restoredDb = Room.inMemoryDatabaseBuilder(context, HaulCacheDatabase::class.java).allowMainThreadQueries().build()
        try {
            val restoredRepository = HaulRepository(context, HaulApiClient("http://127.0.0.1:3013"), restoredDb)
            restoredRepository.restoreReceiptHistoryBackup()
            val restored = restoredDb.receiptHistory().get("BackupSig")
            assertEquals("confirmed", restored?.status)
            assertEquals(500L, restored?.confirmedNetLamports)
            assertTrue(restored?.payloadJson?.contains("Account") == true)
        } finally {
            restoredDb.close()
            backupFile.delete()
            File(context.filesDir, "receipt-history-backup.jsonl.complete").delete()
        }
    }

    private fun receiptDto(signature: String, status: String, confirmedNetLamports: Long?) = ReceiptDto(
        signature = signature,
        walletAddress = "Wallet",
        network = "mainnet",
        action = "burn-close",
        confirmedNetLamports = confirmedNetLamports,
        accountsClosed = listOf("Account"),
        status = status,
        explorerUrl = "https://explorer.solana.com/tx/$signature",
        createdAt = "2026-05-22T12:00:00Z",
        detailsRedacted = false,
    )

    private fun receiptEntity(
        signature: String,
        status: String,
        network: String,
        confirmedNetLamports: Long = 0L,
        recordedAtMillis: Long = 0L,
    ) = ReceiptHistoryEntity(
        signature = signature,
        walletAddress = "Wallet",
        network = network,
        action = "burn-close",
        status = status,
        confirmedNetLamports = confirmedNetLamports,
        accountsClosedCount = 1,
        payloadJson = "{}",
        recordedAtMillis = recordedAtMillis,
    )
}
