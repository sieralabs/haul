package com.sieralabs.haul

import android.content.Context
import android.graphics.Bitmap
import androidx.test.core.app.ApplicationProvider
import com.sieralabs.haul.data.api.ReceiptDto
import com.sieralabs.haul.ui.share.RECEIPT_CARD_HEIGHT
import com.sieralabs.haul.ui.share.RECEIPT_CARD_WIDTH
import com.sieralabs.haul.ui.share.renderReceiptBitmap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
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
}
