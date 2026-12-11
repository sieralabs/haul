package com.sieralabs.haul.domain

import com.sieralabs.haul.data.api.ReceiptDto
import com.sieralabs.haul.data.api.SkrEpochDto
import com.sieralabs.haul.data.api.TokenAccountDto

enum class InboxFilter(val label: String) {
    ALL("All"),
    EMPTY_RENT("Empty Rent"),
    SELLABLE("Sellable"),
    HIGH_RISK("Risk"),
    PROTECTED("Protected"),
}

enum class InboxSort(val label: String) {
    RENT_DESC("Rent ↓"),
    MARK_DESC("Mark ↓"),
    RISK_DESC("Risk ↓"),
}

/**
 * Pure, deterministic safety and accounting rules for Haul.
 * Enforces exclusion invariants, watch-mode signing locks, Jupiter no-route gating,
 * program classification (SPL Token vs Token-2022), rent lamport arithmetic,
 * Inbox filtering/sorting, all-time receipt ledger aggregation, and dated SKR epoch valuation.
 */
object HaulSafetyRules {
    const val SPL_TOKEN_PROGRAM_ID = "TokenkegQfeZyiNwAJbNbGKPFXCWuBvf9Ss623VQ5DA"
    const val TOKEN_2022_PROGRAM_ID = "TokenzQdBNbLqP5VEhdkAS6EPFLC1PHnBqCXEpPxuEb"
    const val WSOL_MINT = "So11111111111111111111111111111111111111112"
    const val SKR_MINT = "SKRbvo6Gf7GondiT3BbTfuRDPqLWei4j2Qy2NPGZhW3"
    const val LAMPORTS_PER_SOL = 1_000_000_000L
    const val MAX_CLEANUP_BATCH_SIZE = 12
    const val MAINNET_DEMO_WALLET = "D2ehKLUQApN8ZxcANjwuTJC7bk7BMJn2voofXy17tCrs"

    private val SOLANA_ADDRESS_REGEX = Regex("^[1-9A-HJ-NP-Za-km-z]{32,64}$")

    fun isValidSolanaAddress(value: String): Boolean = SOLANA_ADDRESS_REGEX.matches(value.trim())

    fun isToken2022(programId: String, programKind: String? = null): Boolean =
        programId == TOKEN_2022_PROGRAM_ID || programKind.equals("token-2022", ignoreCase = true)

    fun programDisplayName(programId: String, programKind: String? = null): String =
        if (isToken2022(programId, programKind)) "Token-2022" else "SPL Token"

    fun isWrappedSol(token: TokenAccountDto): Boolean =
        token.isNative || token.mint == WSOL_MINT

    fun isSkrToken(token: TokenAccountDto): Boolean =
        token.mint == SKR_MINT || token.symbol.equals("SKR", ignoreCase = true)

    fun isGenesisToken(token: TokenAccountDto): Boolean =
        token.exclusionReason?.contains("genesis", ignoreCase = true) == true ||
            token.exclusionReason?.contains("SGT", ignoreCase = true) == true ||
            token.symbol.equals("SGT", ignoreCase = true)

    /**
     * Returns true when a token account MUST be excluded from Burn + Reclaim and bulk cleanup.
     * Covers wSOL, SKR, SGT, NFT-like assets, frozen/non-initialized accounts, pinned tokens,
     * and any server-flagged exclusion.
     */
    fun isProtectedFromBurn(token: TokenAccountDto): Boolean =
        token.excluded ||
            token.pinned ||
            isWrappedSol(token) ||
            isSkrToken(token) ||
            isGenesisToken(token) ||
            token.nftLike ||
            token.state != "initialized"

    fun protectionReason(token: TokenAccountDto): String? = when {
        !token.exclusionReason.isNullOrBlank() -> token.exclusionReason
        token.pinned -> "Pinned by user"
        isWrappedSol(token) -> "Wrapped SOL is protected from burn"
        isSkrToken(token) -> "SKR token is protected from burn"
        isGenesisToken(token) -> "Seeker Genesis Token (SGT) is protected"
        token.nftLike -> "NFT-like holding is protected"
        token.state != "initialized" -> "Account state is ${token.state}"
        token.excluded -> "Protected holding"
        else -> null
    }

    fun isHighRiskToken(token: TokenAccountDto): Boolean =
        token.honeypot == true ||
            (token.gtScore != null && token.gtScore < 45.0) ||
            token.freezeAuthorityRenounced == false ||
            (token.topHolderConcentrationPct != null && token.topHolderConcentrationPct >= 50.0)

    fun riskPriorityScore(token: TokenAccountDto): Double {
        var score = 0.0
        if (token.honeypot == true) score += 100.0
        if (token.freezeAuthorityRenounced == false) score += 30.0
        if (token.mintAuthorityRenounced == false) score += 15.0
        token.gtScore?.let { score += (100.0 - it.coerceIn(0.0, 100.0)) * 0.5 }
        token.topHolderConcentrationPct?.let { score += it.coerceIn(0.0, 100.0) * 0.3 }
        return score
    }

    fun canKeepOrPin(watchOnly: Boolean, isActionLoading: Boolean): Boolean =
        !watchOnly && !isActionLoading

    fun routeAllowsSell(token: TokenAccountDto): Boolean =
        token.jupiterRoute.available || token.jupiterRoute.status == "not_queried"

    fun canSell(
        token: TokenAccountDto,
        network: String,
        watchOnly: Boolean,
        isActionLoading: Boolean,
    ): Boolean =
        !watchOnly &&
            !isActionLoading &&
            token.balanceRaw != "0" &&
            network == "mainnet" &&
            token.isAssociatedTokenAccount &&
            routeAllowsSell(token)

    fun canBurnOrClose(
        token: TokenAccountDto,
        watchOnly: Boolean,
        isActionLoading: Boolean,
    ): Boolean =
        !watchOnly && !isActionLoading && !isProtectedFromBurn(token)

    /**
     * Safety invariant: missing Jupiter routes NEVER auto-select an account for Burn + Reclaim.
     */
    fun shouldAutoSelectBurnWhenSellUnavailable(token: TokenAccountDto): Boolean = false

    /**
     * Returns eligible zero-balance token accounts ready for 1-tap empty-account rent reclaim.
     */
    fun eligibleEmptyAccounts(accounts: List<TokenAccountDto>): List<TokenAccountDto> =
        accounts
            .filter { it.balanceRaw == "0" && !isProtectedFromBurn(it) }
            .take(MAX_CLEANUP_BATCH_SIZE)

    fun canQuickCleanEmptyAccounts(
        accounts: List<TokenAccountDto>,
        watchOnly: Boolean,
        isActionLoading: Boolean,
    ): Boolean =
        !watchOnly && !isActionLoading && eligibleEmptyAccounts(accounts).isNotEmpty()

    fun matchesFilter(token: TokenAccountDto, filter: InboxFilter, network: String): Boolean = when (filter) {
        InboxFilter.ALL -> true
        InboxFilter.EMPTY_RENT -> token.balanceRaw == "0" && !isProtectedFromBurn(token)
        InboxFilter.SELLABLE -> token.balanceRaw != "0" && network == "mainnet" && token.isAssociatedTokenAccount && routeAllowsSell(token)
        InboxFilter.HIGH_RISK -> isHighRiskToken(token)
        InboxFilter.PROTECTED -> isProtectedFromBurn(token)
    }

    fun filterAndSortAccounts(
        accounts: List<TokenAccountDto>,
        filter: InboxFilter,
        sort: InboxSort,
        network: String,
    ): List<TokenAccountDto> {
        val filtered = accounts.filter { matchesFilter(it, filter, network) }
        return when (sort) {
            InboxSort.RENT_DESC -> filtered.sortedByDescending { it.lamports }
            InboxSort.MARK_DESC -> filtered.sortedByDescending { it.marketMarkUsd ?: -1.0 }
            InboxSort.RISK_DESC -> filtered.sortedByDescending { riskPriorityScore(it) }
        }
    }

    fun totalReclaimableLamports(accounts: List<TokenAccountDto>): Long =
        accounts.filter { !isProtectedFromBurn(it) }.sumOf { it.lamports }

    fun expectedNetLamports(grossReclaimLamports: Long, estimatedNetworkFeeLamports: Long): Long =
        grossReclaimLamports - estimatedNetworkFeeLamports

    fun lamportsToSol(lamports: Long): Double = lamports.toDouble() / LAMPORTS_PER_SOL.toDouble()

    /**
     * Sums confirmed positive SOL reclaimed across local Room receipt history.
     */
    fun allTimeReclaimedLamports(receipts: List<ReceiptDto>, network: String? = null, walletAddress: String? = null): Long =
        receipts
            .filter { network == null || it.network == network }
            .filter { walletAddress == null || it.walletAddress == walletAddress }
            .filter { it.status == "confirmed" && it.action == "burn-close" }
            .sumOf { receipt ->
                val net = receipt.confirmedNetLamports
                    ?: receipt.confirmedNetSol?.let { (it * LAMPORTS_PER_SOL).toLong() }
                    ?: 0L
                net.coerceAtLeast(0L)
            }

    fun allTimeAccountsClosed(receipts: List<ReceiptDto>, network: String? = null, walletAddress: String? = null): Int =
        receipts
            .filter { network == null || it.network == network }
            .filter { walletAddress == null || it.walletAddress == walletAddress }
            .filter { it.status == "confirmed" }
            .sumOf { it.accountsClosed.size }

    /**
     * Sums dated USD attribution across bounded epochs using each epoch's own historical price.
     * Never multiplies past SKR rewards by current spot price.
     */
    fun totalDatedEpochUsd(epochs: List<SkrEpochDto>): Double =
        epochs.mapNotNull { it.usdValue }.sum()
}
