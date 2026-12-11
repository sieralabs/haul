package com.sieralabs.haul

import com.sieralabs.haul.data.api.JupiterRouteDto
import com.sieralabs.haul.data.api.ReceiptDto
import com.sieralabs.haul.data.api.SkrEpochDto
import com.sieralabs.haul.data.api.TokenAccountDto
import com.sieralabs.haul.domain.HaulSafetyRules
import com.sieralabs.haul.domain.InboxFilter
import com.sieralabs.haul.domain.InboxSort
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HaulSafetyRulesTest {

    private fun sampleToken(
        tokenAccount: String = "TokenAcct1111111111111111111111111111111111",
        mint: String = "DustMint11111111111111111111111111111111111",
        programId: String = HaulSafetyRules.SPL_TOKEN_PROGRAM_ID,
        programKind: String = "spl-token",
        balanceRaw: String = "1000000",
        balanceUi: Double = 1.0,
        lamports: Long = 2_039_280L,
        state: String = "initialized",
        isNative: Boolean = false,
        isAssociatedTokenAccount: Boolean = true,
        nftLike: Boolean = false,
        pinned: Boolean = false,
        excluded: Boolean = false,
        exclusionReason: String? = null,
        marketMarkUsd: Double? = null,
        gtScore: Double? = null,
        honeypot: Boolean? = null,
        freezeAuthorityRenounced: Boolean? = null,
        symbol: String? = "DUST",
        jupiterRoute: JupiterRouteDto = JupiterRouteDto(available = true, status = "available", outAmountRaw = "500000"),
    ) = TokenAccountDto(
        tokenAccount = tokenAccount,
        mint = mint,
        owner = "Owner11111111111111111111111111111111111111",
        programId = programId,
        programKind = programKind,
        balanceRaw = balanceRaw,
        balanceUi = balanceUi,
        decimals = 6,
        lamports = lamports,
        dataLength = 165,
        state = state,
        isNative = isNative,
        isAssociatedTokenAccount = isAssociatedTokenAccount,
        nftLike = nftLike,
        pinned = pinned,
        excluded = excluded,
        exclusionReason = exclusionReason,
        marketMarkUsd = marketMarkUsd,
        gtScore = gtScore,
        honeypot = honeypot,
        freezeAuthorityRenounced = freezeAuthorityRenounced,
        symbol = symbol,
        jupiterRoute = jupiterRoute,
    )

    @Test
    fun protectedHoldings_areExcludedFromBurnAndClose() {
        val wsol = sampleToken(mint = HaulSafetyRules.WSOL_MINT, isNative = true, symbol = "SOL")
        val skr = sampleToken(mint = HaulSafetyRules.SKR_MINT, symbol = "SKR")
        val sgt = sampleToken(symbol = "SGT", exclusionReason = "Seeker Genesis Token protected")
        val nft = sampleToken(nftLike = true, balanceRaw = "1", balanceUi = 1.0)
        val frozen = sampleToken(state = "frozen")
        val pinned = sampleToken(pinned = true)
        val serverExcluded = sampleToken(excluded = true, exclusionReason = "protocol protected")

        listOf(wsol, skr, sgt, nft, frozen, pinned, serverExcluded).forEach { token ->
            assertTrue("Expected ${token.symbol ?: token.mint} to be protected", HaulSafetyRules.isProtectedFromBurn(token))
            assertFalse(
                "Expected burn disabled for ${token.symbol ?: token.mint}",
                HaulSafetyRules.canBurnOrClose(token, watchOnly = false, isActionLoading = false),
            )
        }
    }

    @Test
    fun noRouteGating_disablesSellAndNeverAutoSelectsBurn() {
        val noRouteToken = sampleToken(
            jupiterRoute = JupiterRouteDto(available = false, status = "unavailable"),
        )
        assertFalse(HaulSafetyRules.routeAllowsSell(noRouteToken))
        assertFalse(HaulSafetyRules.canSell(noRouteToken, network = "mainnet", watchOnly = false, isActionLoading = false))
        assertFalse(HaulSafetyRules.shouldAutoSelectBurnWhenSellUnavailable(noRouteToken))

        val deferredToken = sampleToken(
            jupiterRoute = JupiterRouteDto(available = false, status = "not_queried"),
        )
        assertTrue(HaulSafetyRules.canSell(deferredToken, network = "mainnet", watchOnly = false, isActionLoading = false))

        val nonAta = sampleToken(isAssociatedTokenAccount = false)
        assertFalse(HaulSafetyRules.canSell(nonAta, network = "mainnet", watchOnly = false, isActionLoading = false))
        assertFalse(HaulSafetyRules.canSell(deferredToken, network = "devnet", watchOnly = false, isActionLoading = false))
    }

    @Test
    fun watchModeSigningLock_disablesAllMutatingActions() {
        val cleanable = sampleToken(balanceRaw = "0", balanceUi = 0.0)
        val sellable = sampleToken(balanceRaw = "5000000", balanceUi = 5.0)

        assertFalse(HaulSafetyRules.canKeepOrPin(watchOnly = true, isActionLoading = false))
        assertFalse(HaulSafetyRules.canSell(sellable, network = "mainnet", watchOnly = true, isActionLoading = false))
        assertFalse(HaulSafetyRules.canBurnOrClose(cleanable, watchOnly = true, isActionLoading = false))
        assertFalse(HaulSafetyRules.canQuickCleanEmptyAccounts(listOf(cleanable), watchOnly = true, isActionLoading = false))
    }

    @Test
    fun rentMathAndEmptyAccountQuickClean_respectExclusionsAndBatchLimit() {
        val empty1 = sampleToken(tokenAccount = "Empty1", balanceRaw = "0", balanceUi = 0.0, lamports = 2_039_280L)
        val empty2 = sampleToken(tokenAccount = "Empty2", balanceRaw = "0", balanceUi = 0.0, lamports = 2_074_080L)
        val emptyPinned = sampleToken(tokenAccount = "EmptyPinned", balanceRaw = "0", balanceUi = 0.0, lamports = 2_039_280L, pinned = true)
        val nonEmpty = sampleToken(tokenAccount = "NonEmpty", balanceRaw = "100", balanceUi = 0.0001, lamports = 2_039_280L)
        val protectedNft = sampleToken(tokenAccount = "Nft1", balanceRaw = "1", balanceUi = 1.0, lamports = 2_039_280L, nftLike = true)

        val accounts = listOf(empty1, empty2, emptyPinned, nonEmpty, protectedNft)
        val quickClean = HaulSafetyRules.eligibleEmptyAccounts(accounts)
        assertEquals(listOf("Empty1", "Empty2"), quickClean.map { it.tokenAccount })
        assertTrue(HaulSafetyRules.canQuickCleanEmptyAccounts(accounts, watchOnly = false, isActionLoading = false))

        val expectedTotal = 2_039_280L + 2_074_080L + 2_039_280L
        assertEquals(expectedTotal, HaulSafetyRules.totalReclaimableLamports(accounts))
        assertEquals(749_475L, HaulSafetyRules.expectedNetLamports(754_475L, 5_000L))
        assertEquals(0.00203928, HaulSafetyRules.lamportsToSol(2_039_280L), 1e-12)

        val twentyEmpty = (1..20).map { idx -> sampleToken(tokenAccount = "E$idx", balanceRaw = "0", balanceUi = 0.0) }
        assertEquals(HaulSafetyRules.MAX_CLEANUP_BATCH_SIZE, HaulSafetyRules.eligibleEmptyAccounts(twentyEmpty).size)
    }

    @Test
    fun inboxFiltersAndSorting_groupAndOrderAccountsAccurately() {
        val emptyHighRent = sampleToken(tokenAccount = "EmptyHigh", balanceRaw = "0", balanceUi = 0.0, lamports = 3_000_000L, marketMarkUsd = 0.0)
        val riskyHoneypot = sampleToken(tokenAccount = "Risky", balanceRaw = "500", lamports = 2_039_280L, marketMarkUsd = 4.0, honeypot = true, gtScore = 18.0)
        val valuableSellable = sampleToken(tokenAccount = "Valuable", balanceRaw = "1000", lamports = 2_039_280L, marketMarkUsd = 125.0, gtScore = 88.0)
        val pinnedToken = sampleToken(tokenAccount = "Pinned", balanceRaw = "50", lamports = 2_039_280L, pinned = true, marketMarkUsd = 10.0)

        val all = listOf(emptyHighRent, riskyHoneypot, valuableSellable, pinnedToken)

        assertEquals(listOf("EmptyHigh"), HaulSafetyRules.filterAndSortAccounts(all, InboxFilter.EMPTY_RENT, InboxSort.RENT_DESC, "mainnet").map { it.tokenAccount })
        assertEquals(listOf("Risky"), HaulSafetyRules.filterAndSortAccounts(all, InboxFilter.HIGH_RISK, InboxSort.RISK_DESC, "mainnet").map { it.tokenAccount })
        assertEquals(listOf("Pinned"), HaulSafetyRules.filterAndSortAccounts(all, InboxFilter.PROTECTED, InboxSort.RENT_DESC, "mainnet").map { it.tokenAccount })
        assertEquals("Valuable", HaulSafetyRules.filterAndSortAccounts(all, InboxFilter.ALL, InboxSort.MARK_DESC, "mainnet").first().tokenAccount)
        assertEquals("EmptyHigh", HaulSafetyRules.filterAndSortAccounts(all, InboxFilter.ALL, InboxSort.RENT_DESC, "mainnet").first().tokenAccount)
        assertEquals("Risky", HaulSafetyRules.filterAndSortAccounts(all, InboxFilter.ALL, InboxSort.RISK_DESC, "mainnet").first().tokenAccount)
    }

    @Test
    fun allTimeReceiptHistoryAggregation_countsOnlyConfirmedReclaims() {
        val receipts = listOf(
            ReceiptDto(
                signature = "Sig1", walletAddress = "W", network = "mainnet", action = "burn-close",
                confirmedNetLamports = 2_034_280L, accountsClosed = listOf("A1"), status = "confirmed",
                explorerUrl = "https://explorer.solana.com/tx/Sig1", createdAt = "2026-05-22T10:00:00Z",
            ),
            ReceiptDto(
                signature = "Sig2", walletAddress = "W", network = "mainnet", action = "burn-close",
                confirmedNetLamports = 4_073_560L, accountsClosed = listOf("A2", "A3"), status = "confirmed",
                explorerUrl = "https://explorer.solana.com/tx/Sig2", createdAt = "2026-05-22T11:00:00Z",
            ),
            ReceiptDto(
                signature = "SigPending", walletAddress = "W", network = "mainnet", action = "burn-close",
                confirmedNetLamports = 2_000_000L, accountsClosed = listOf("A4"), status = "pending",
                explorerUrl = "https://explorer.solana.com/tx/SigPending", createdAt = "2026-05-22T12:00:00Z",
            ),
            ReceiptDto(
                signature = "SigSell", walletAddress = "W", network = "mainnet", action = "sell",
                confirmedNetLamports = 50_000_000L, accountsClosed = emptyList(), status = "confirmed",
                explorerUrl = "https://explorer.solana.com/tx/SigSell", createdAt = "2026-05-22T13:00:00Z",
            ),
            ReceiptDto(
                signature = "SigDevnet", walletAddress = "W", network = "devnet", action = "burn-close",
                confirmedNetLamports = 8_000_000L, accountsClosed = listOf("A5"), status = "confirmed",
                explorerUrl = "https://explorer.solana.com/tx/SigDevnet", createdAt = "2026-05-22T14:00:00Z",
            ),
            ReceiptDto(
                signature = "SigOtherWallet", walletAddress = "Other", network = "mainnet", action = "burn-close",
                confirmedNetLamports = 7_000_000L, accountsClosed = listOf("A6"), status = "confirmed",
                explorerUrl = "https://explorer.solana.com/tx/SigOtherWallet", createdAt = "2026-05-22T15:00:00Z",
            ),
        )
        assertEquals(21_107_840L, HaulSafetyRules.allTimeReclaimedLamports(receipts))
        assertEquals(5, HaulSafetyRules.allTimeAccountsClosed(receipts))
        assertEquals(6_107_840L, HaulSafetyRules.allTimeReclaimedLamports(receipts, network = "mainnet", walletAddress = "W"))
        assertEquals(3, HaulSafetyRules.allTimeAccountsClosed(receipts, network = "mainnet", walletAddress = "W"))
        assertEquals(8_000_000L, HaulSafetyRules.allTimeReclaimedLamports(receipts, network = "devnet", walletAddress = "W"))
    }

    @Test
    fun programClassificationAndDatedSkrAttribution_areExact() {
        assertEquals("SPL Token", HaulSafetyRules.programDisplayName(HaulSafetyRules.SPL_TOKEN_PROGRAM_ID))
        assertEquals("Token-2022", HaulSafetyRules.programDisplayName(HaulSafetyRules.TOKEN_2022_PROGRAM_ID))

        val epochs = listOf(
            SkrEpochDto(epoch = 10, startAt = "2026-01-01", endAt = "2026-01-03", secondsActive = 172800, rewardSkr = 10.0, priceUsd = 0.50, usdValue = 5.00),
            SkrEpochDto(epoch = 11, startAt = "2026-01-03", endAt = "2026-01-05", secondsActive = 172800, rewardSkr = 10.0, priceUsd = 0.80, usdValue = 8.00),
            SkrEpochDto(epoch = 12, startAt = "2026-01-05", endAt = "2026-01-07", secondsActive = 172800, rewardSkr = 10.0, priceUsd = null, usdValue = null),
        )
        assertEquals(13.00, HaulSafetyRules.totalDatedEpochUsd(epochs), 1e-9)

        assertTrue(HaulSafetyRules.isValidSolanaAddress(HaulSafetyRules.MAINNET_DEMO_WALLET))
        assertFalse(HaulSafetyRules.isValidSolanaAddress("not-a-valid-address-0OIl"))
    }
}
