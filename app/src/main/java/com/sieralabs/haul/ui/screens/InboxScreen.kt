package com.sieralabs.haul.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sieralabs.haul.HaulUiState
import com.sieralabs.haul.R
import com.sieralabs.haul.data.api.ReceiptDto
import com.sieralabs.haul.data.api.TokenAccountDto
import com.sieralabs.haul.domain.HaulSafetyRules
import com.sieralabs.haul.domain.InboxFilter
import com.sieralabs.haul.domain.InboxSort
import com.sieralabs.haul.ui.components.DataAttribution
import com.sieralabs.haul.ui.components.EmptyState
import com.sieralabs.haul.ui.components.ErrorCard
import com.sieralabs.haul.ui.components.GlowBadge
import com.sieralabs.haul.ui.components.GtScoreMeter
import com.sieralabs.haul.ui.components.MetricTile
import com.sieralabs.haul.ui.components.PremiumCard
import com.sieralabs.haul.ui.components.ScreenEyebrow
import com.sieralabs.haul.ui.components.ShimmerTokenCardSkeleton
import com.sieralabs.haul.ui.components.TokenAvatar
import com.sieralabs.haul.ui.components.formatLamports
import com.sieralabs.haul.ui.components.formatSol
import com.sieralabs.haul.ui.components.formatSolPrecision
import com.sieralabs.haul.ui.components.formatSolSigned
import com.sieralabs.haul.ui.components.formatTokenAmount
import com.sieralabs.haul.ui.components.formatUsd
import com.sieralabs.haul.ui.components.shortAddress
import com.sieralabs.haul.ui.theme.CoralCrimson
import com.sieralabs.haul.ui.theme.CoralCrimsonOn
import com.sieralabs.haul.ui.theme.HaulMonoStyles
import com.sieralabs.haul.ui.theme.MetallicBorder
import com.sieralabs.haul.ui.theme.MetallicBorderBright
import com.sieralabs.haul.ui.theme.MetallicBorderSubtle
import com.sieralabs.haul.ui.theme.ObsidianCarbon
import com.sieralabs.haul.ui.theme.SolanaEmerald
import com.sieralabs.haul.ui.theme.SolanaEmeraldOn
import com.sieralabs.haul.ui.theme.TextMuted
import com.sieralabs.haul.ui.theme.TextPrimary
import com.sieralabs.haul.ui.theme.TextSecondary
import com.sieralabs.haul.ui.theme.TitaniumBase
import com.sieralabs.haul.ui.theme.TitaniumElevated
import com.sieralabs.haul.ui.theme.TitaniumSky
import com.sieralabs.haul.ui.theme.WarmAmber
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InboxScreen(
    state: HaulUiState,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
    onRefresh: () -> Unit,
    onKeep: (String, Boolean) -> Unit,
    onReviewSelection: (List<String>) -> Unit,
    onSell: (String) -> Unit,
    onNetworkChange: (String) -> Unit,
    onOpenDemo: () -> Unit,
    onOpenWatch: () -> Unit,
    onOpenReceipt: (ReceiptDto) -> Unit = {},
) {
    val haptic = LocalHapticFeedback.current
    var selected by remember { mutableStateOf(setOf<String>()) }
    var activeFilter by remember { mutableStateOf(InboxFilter.ALL) }
    var activeSort by remember { mutableStateOf(InboxSort.RENT_DESC) }

    val accounts = state.inventory?.accounts.orEmpty()
    val emptyEligible = remember(accounts) { HaulSafetyRules.eligibleEmptyAccounts(accounts) }
    val displayedAccounts = remember(accounts, activeFilter, activeSort, state.network) {
        HaulSafetyRules.filterAndSortAccounts(accounts, activeFilter, activeSort, state.network)
    }

    LaunchedEffect(accounts, state.activeAddress, state.network) {
        val valid = accounts
            .filter { !HaulSafetyRules.isProtectedFromBurn(it) }
            .map { it.tokenAccount }
            .toSet()
        selected = selected.intersect(valid)
    }

    PullToRefreshBox(
        isRefreshing = state.isInventoryLoading && state.inventory != null,
        onRefresh = {
            if (state.activeAddress != null) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onRefresh()
            }
        },
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("inbox_list"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "hero", contentType = "hero") {
                InboxHeroVaultCard(
                    state = state,
                    emptyEligibleCount = emptyEligible.size,
                    emptyEligibleLamports = emptyEligible.sumOf { it.lamports },
                    onConnect = onConnect,
                    onDisconnect = onDisconnect,
                    onNetworkChange = { onNetworkChange(it) },
                    onOpenWatch = onOpenWatch,
                    onCleanEmptyAccounts = {
                        val targets = emptyEligible.map { it.tokenAccount }
                        if (targets.isNotEmpty()) {
                            onReviewSelection(targets)
                        }
                    },
                )
            }

            // All-Time Reclaimed SOL + Persistent Room Receipt History Card
            if (state.receiptHistory.isNotEmpty()) {
                item(key = "receipt_history", contentType = "history") {
                    ReceiptHistoryBannerCard(
                        receipts = state.receiptHistory,
                        allTimeReclaimedLamports = state.allTimeReclaimedLamports,
                        allTimeClosed = state.allTimeAccountsClosed,
                        onOpenReceipt = onOpenReceipt,
                    )
                }
            }

            state.error?.let { errorMsg ->
                item {
                    ErrorCard(
                        message = errorMsg,
                        onRetry = if (state.activeAddress != null) onRefresh else null,
                    )
                }
            }

            state.message?.let { infoMsg ->
                item {
                    GlowBadge(
                        label = infoMsg,
                        color = SolanaEmerald,
                        icon = Icons.Filled.Verified,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            if (state.activeAddress != null) {
                item(key = "batch_toolbar", contentType = "toolbar") {
                    BatchToolbar(
                        selectedCount = selected.size,
                        watchOnly = state.watchOnly,
                        isActionLoading = state.isActionLoading,
                        isInventoryLoading = state.isInventoryLoading,
                        onReviewSelected = {
                            onReviewSelection(selected.toList().take(HaulSafetyRules.MAX_CLEANUP_BATCH_SIZE))
                        },
                        onRefresh = onRefresh,
                    )
                }

                if (accounts.isNotEmpty()) {
                    item(key = "filter_bar", contentType = "filters") {
                        InboxFilterAndSortBar(
                            accounts = accounts,
                            network = state.network,
                            activeFilter = activeFilter,
                            activeSort = activeSort,
                            onFilterChange = { filter -> activeFilter = filter },
                            onCycleSort = {
                                val entries = InboxSort.entries
                                activeSort = entries[(entries.indexOf(activeSort) + 1) % entries.size]
                            },
                        )
                    }
                }
            }

            if (state.isInventoryLoading && state.inventory == null) {
                items(3) { ShimmerTokenCardSkeleton() }
            } else {
                when {
                    state.activeAddress == null -> item {
                        JudgeOnboardingPathsCard(
                            isWalletLoading = state.isWalletLoading,
                            onConnect = onConnect,
                            onOpenWatch = onOpenWatch,
                            onOpenDemo = onOpenDemo,
                        )
                    }
                    state.inventory == null -> item {
                        EmptyState(
                            title = "Inventory Not Loaded",
                            body = "Haul could not load a wallet inventory snapshot yet. Retry before treating this inbox as empty.",
                            icon = Icons.Filled.Warning,
                            accent = WarmAmber,
                            actionLabel = "Retry Inventory",
                            onAction = onRefresh,
                        )
                    }
                    accounts.isEmpty() -> item {
                        EmptyState(
                            title = "Inbox Zero — Your Wallet Is Clean",
                            body = "No inbound SPL or Token-2022 accounts require action right now. New token arrivals will appear here with CoinGecko evidence and reclaimable rent.",
                            icon = Icons.Filled.AutoAwesome,
                            accent = SolanaEmerald,
                            actionLabel = "Refresh Inventory",
                            onAction = onRefresh,
                        )
                    }
                    displayedAccounts.isEmpty() -> item {
                        EmptyState(
                            title = "No Matches in \"${activeFilter.label}\"",
                            body = "No token accounts match this filter. Reset to All to view your full wallet inbox.",
                            icon = Icons.Filled.AutoAwesome,
                            accent = TitaniumSky,
                            actionLabel = "Show All (${accounts.size})",
                            onAction = { activeFilter = InboxFilter.ALL },
                        )
                    }
                    else -> {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    "SHOWING ${displayedAccounts.size} OF ${accounts.size}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextMuted,
                                    letterSpacing = 1.2.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    if (state.network == "devnet") "Devnet • Mainnet Reference" else "Mainnet • Live Pricing",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (state.network == "devnet") WarmAmber else TextMuted,
                                )
                            }
                        }
                        items(displayedAccounts, key = { it.tokenAccount }, contentType = { "token" }) { token ->
                            InboxTokenCard(
                                token = token,
                                network = state.network,
                                selected = selected.contains(token.tokenAccount),
                                watchOnly = state.watchOnly,
                                actionLoading = state.isActionLoading,
                                onSelectedChange = { checked ->
                                    selected = if (checked) selected + token.tokenAccount else selected - token.tokenAccount
                                },
                                onKeep = { onKeep(token.mint, !token.pinned) },
                                onSell = { onSell(token.tokenAccount) },
                                onReview = { onReviewSelection(listOf(token.tokenAccount)) },
                            )
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp, bottom = 18.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    DataAttribution()
                    Text(
                        if (state.network == "devnet") "Mainnet Reference" else "Live Onchain",
                        color = if (state.network == "devnet") WarmAmber else TextMuted,
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
        }
    }
}

@Composable
private fun InboxFilterAndSortBar(
    accounts: List<TokenAccountDto>,
    network: String,
    activeFilter: InboxFilter,
    activeSort: InboxSort,
    onFilterChange: (InboxFilter) -> Unit,
    onCycleSort: () -> Unit,
) {
    val filterCounts = remember(accounts, network) {
        InboxFilter.entries.associateWith { filter ->
            accounts.count { HaulSafetyRules.matchesFilter(it, filter, network) }
        }
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        LazyRow(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            items(InboxFilter.entries, key = { it.name }) { filter ->
                val count = filterCounts[filter] ?: 0
                val selected = filter == activeFilter
                val accent = when (filter) {
                    InboxFilter.HIGH_RISK -> CoralCrimson
                    InboxFilter.PROTECTED -> WarmAmber
                    InboxFilter.SELLABLE -> TitaniumSky
                    else -> SolanaEmerald
                }
                Row(
                    modifier = Modifier
                        .height(44.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (selected) accent.copy(alpha = 0.16f) else TitaniumElevated)
                        .border(
                            1.dp,
                            if (selected) accent.copy(alpha = 0.55f) else MetallicBorderSubtle,
                            RoundedCornerShape(999.dp),
                        )
                        .clickable { onFilterChange(filter) }
                        .padding(horizontal = 13.dp)
                        .testTag("inbox_filter_${filter.name.lowercase()}"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        filter.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (selected) accent else TextSecondary,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    )
                    Text(
                        "$count",
                        style = HaulMonoStyles.Label,
                        color = if (selected) accent else TextMuted,
                    )
                }
            }
        }

        // Compact Sort Pill
        Row(
            modifier = Modifier
                .height(44.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(TitaniumElevated)
                .border(1.dp, MetallicBorder, RoundedCornerShape(999.dp))
                .clickable(onClick = onCycleSort)
                .padding(horizontal = 12.dp)
                .testTag("inbox_sort_button"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = "Change sort", tint = SolanaEmerald, modifier = Modifier.size(15.dp))
            Text(activeSort.label, style = HaulMonoStyles.Label, color = TextPrimary, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun ReceiptHistoryBannerCard(
    receipts: List<ReceiptDto>,
    allTimeReclaimedLamports: Long,
    allTimeClosed: Int,
    onOpenReceipt: (ReceiptDto) -> Unit,
) {
    PremiumCard(
        accentBorder = SolanaEmerald.copy(alpha = 0.5f),
        modifier = Modifier.testTag("receipt_history_card"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.History, contentDescription = null, tint = SolanaEmerald, modifier = Modifier.size(18.dp))
                Text("All-Time Cleanup Ledger", style = MaterialTheme.typography.titleSmall, color = TextPrimary, fontWeight = FontWeight.Bold)
            }
            GlowBadge("${receipts.size} saved", SolanaEmerald)
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            MetricTile(
                label = "Total Reclaimed",
                value = "+${formatSolPrecision(allTimeReclaimedLamports)} SOL",
                accent = SolanaEmerald,
                modifier = Modifier.weight(1.2f),
            )
            MetricTile(
                label = "Closed",
                value = "$allTimeClosed accts",
                accent = WarmAmber,
                modifier = Modifier.weight(0.8f),
            )
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(receipts, key = { it.signature }) { item ->
                val badgeColor = if (item.status == "confirmed") SolanaEmerald else WarmAmber
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(ObsidianCarbon.copy(alpha = 0.78f))
                        .border(1.dp, badgeColor.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                        .clickable { onOpenReceipt(item) }
                        .padding(horizontal = 12.dp, vertical = 9.dp)
                        .testTag("history_receipt_${item.signature.take(8)}"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        item.confirmedNetSol?.let { formatSolSigned(it) } ?: item.status.uppercase(),
                        style = HaulMonoStyles.Label,
                        color = badgeColor,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        shortAddress(item.signature),
                        style = HaulMonoStyles.Label,
                        color = TextMuted,
                    )
                }
            }
        }
    }
}

@Composable
private fun InboxHeroVaultCard(
    state: HaulUiState,
    emptyEligibleCount: Int,
    emptyEligibleLamports: Long,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
    onNetworkChange: (String) -> Unit,
    onOpenWatch: () -> Unit,
    onCleanEmptyAccounts: () -> Unit,
) {
    val active = state.activeAddress
    val isDevnet = state.network == "devnet"
    val reclaimableLamports = state.inventory?.reclaimableLamports ?: 0L
    val canCleanEmpty = HaulSafetyRules.canQuickCleanEmptyAccounts(
        accounts = state.inventory?.accounts.orEmpty(),
        watchOnly = state.watchOnly,
        isActionLoading = state.isActionLoading,
    )

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("inbox_hero_vault_card"),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = TitaniumBase),
        border = BorderStroke(
            1.dp,
            Brush.linearGradient(
                listOf(SolanaEmerald.copy(alpha = 0.42f), MetallicBorderBright, MetallicBorderSubtle),
            ),
        ),
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Image(
                painter = painterResource(id = R.drawable.img_hero_vault_bg_1796984567356),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alpha = 0.28f,
                modifier = Modifier.matchParentSize(),
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                ObsidianCarbon.copy(alpha = 0.55f),
                                TitaniumBase.copy(alpha = 0.88f),
                                ObsidianCarbon.copy(alpha = 0.96f),
                            ),
                        ),
                    ),
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(ObsidianCarbon)
                                .border(1.dp, SolanaEmerald.copy(alpha = 0.45f), RoundedCornerShape(14.dp)),
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_haul_enterprise_logo_1796986356364),
                                contentDescription = "Haul enterprise emblem",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            ScreenEyebrow("Seeker Vault Inbox")
                            Text(
                                "Haul",
                                style = MaterialTheme.typography.headlineMedium,
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                    NetworkTogglePill(
                        isDevnet = isDevnet,
                        onToggle = { onNetworkChange(if (isDevnet) "mainnet" else "devnet") },
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    when {
                        state.watchOnly -> GlowBadge(
                            label = "Watch Mode — Read-Only",
                            color = TitaniumSky,
                            icon = Icons.Filled.Visibility,
                            modifier = Modifier.testTag("watch_mode_badge"),
                        )
                        active != null && state.isSessionVerified -> GlowBadge(
                            label = "SIWS Verified",
                            color = SolanaEmerald,
                            icon = Icons.Filled.Verified,
                        )
                        active != null -> GlowBadge(
                            label = "Connected • Verify SIWS",
                            color = WarmAmber,
                            icon = Icons.Filled.Security,
                        )
                    }
                    if (isDevnet) {
                        GlowBadge(
                            label = "Mainnet Reference",
                            color = WarmAmber,
                            modifier = Modifier.testTag("devnet_reference_badge"),
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        if (active == null) "RECLAIMABLE TOKEN RENT" else "TOTAL RECLAIMABLE RENT",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted,
                        letterSpacing = 1.2.sp,
                    )
                    Text(
                        if (active == null) "0.000000 SOL" else "${formatSolPrecision(reclaimableLamports)} SOL",
                        style = HaulMonoStyles.Hero,
                        color = if (reclaimableLamports > 0L) SolanaEmerald else TextPrimary,
                        modifier = Modifier.testTag("hero_reclaimable_sol"),
                    )
                    if (active != null) {
                        Text(
                            formatLamports(reclaimableLamports),
                            style = HaulMonoStyles.Label,
                            color = TextSecondary,
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(ObsidianCarbon.copy(alpha = 0.65f))
                        .border(1.dp, MetallicBorderSubtle, RoundedCornerShape(16.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    MetricTile(
                        label = "Market Mark",
                        value = if (active == null) "—" else formatUsd(state.inventory?.totalMarketMarkUsd),
                        accent = TextPrimary,
                        modifier = Modifier.weight(1f),
                    )
                    MetricTile(
                        label = "Priced",
                        value = if (active == null) "—" else "${state.inventory?.pricedTokens ?: 0}",
                        accent = TitaniumSky,
                        modifier = Modifier.weight(0.75f),
                    )
                    MetricTile(
                        label = "SOL Balance",
                        value = if (active == null) "—" else "${formatSol(state.inventory?.solBalanceLamports ?: 0)} SOL",
                        accent = SolanaEmerald,
                        modifier = Modifier.weight(1.1f),
                    )
                }

                if (active != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (state.watchOnly) TitaniumSky.copy(alpha = 0.14f) else SolanaEmerald.copy(alpha = 0.14f))
                                .border(1.dp, if (state.watchOnly) TitaniumSky.copy(alpha = 0.35f) else SolanaEmerald.copy(alpha = 0.35f), RoundedCornerShape(12.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (state.watchOnly) Icons.Filled.Visibility else Icons.Filled.AccountBalanceWallet,
                                contentDescription = null,
                                tint = if (state.watchOnly) TitaniumSky else SolanaEmerald,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                if (state.watchOnly) "Inspecting Address" else "Connected Seeker Wallet",
                                color = TextMuted,
                                style = MaterialTheme.typography.labelSmall,
                            )
                            Text(
                                shortAddress(active),
                                style = HaulMonoStyles.Title,
                                color = TextPrimary,
                            )
                        }
                        if (!state.watchOnly) {
                            if (!state.isSessionVerified) {
                                TextButton(
                                    onClick = onConnect,
                                    enabled = !state.isWalletLoading,
                                    modifier = Modifier.height(48.dp).testTag("verify_siws_button"),
                                ) { Text("Verify", color = WarmAmber, fontWeight = FontWeight.Bold) }
                            }
                            TextButton(
                                onClick = onDisconnect,
                                modifier = Modifier.height(48.dp).testTag("disconnect_wallet_button"),
                            ) { Text("Disconnect", color = TextSecondary) }
                        } else {
                            TextButton(
                                onClick = onOpenWatch,
                                modifier = Modifier.height(48.dp).testTag("change_watch_button"),
                            ) { Text("Change", color = TitaniumSky, fontWeight = FontWeight.SemiBold) }
                        }
                    }

                    Button(
                        onClick = onCleanEmptyAccounts,
                        enabled = canCleanEmpty,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("clean_empty_accounts_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SolanaEmerald,
                            contentColor = SolanaEmeraldOn,
                            disabledContainerColor = TitaniumElevated,
                            disabledContentColor = TextMuted,
                        ),
                    ) {
                        Icon(
                            imageVector = if (state.watchOnly) Icons.Filled.Lock else Icons.Filled.CleaningServices,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = when {
                                state.watchOnly -> "Clean Empty Accounts (Signing Locked)"
                                emptyEligibleCount > 0 -> "Clean $emptyEligibleCount Empty • +${formatSol(emptyEligibleLamports)} SOL"
                                else -> "No Empty Accounts to Clean"
                            },
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        DataAttribution()
                        Text(
                            "Zero keys in APK",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NetworkTogglePill(isDevnet: Boolean, onToggle: () -> Unit) {
    val accent = if (isDevnet) WarmAmber else SolanaEmerald
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(accent.copy(alpha = 0.14f))
            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
            .clickable(onClick = onToggle)
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("network_toggle_pill")
            .semantics { contentDescription = "Switch network. Currently ${if (isDevnet) "Devnet" else "Mainnet"}" },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(accent))
        Text(
            if (isDevnet) "DEVNET" else "MAINNET",
            style = HaulMonoStyles.Label,
            color = accent,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun JudgeOnboardingPathsCard(
    isWalletLoading: Boolean,
    onConnect: () -> Unit,
    onOpenWatch: () -> Unit,
    onOpenDemo: () -> Unit,
) {
    PremiumCard(elevated = true) {
        ScreenEyebrow("Two Ways to Inspect", color = WarmAmber)
        Text(
            "Connect your Seeker wallet or inspect any public Solana address",
            style = MaterialTheme.typography.titleLarge,
            color = TextPrimary,
            fontWeight = FontWeight.Bold,
        )
        Text(
            "Haul prices inbound tokens via CoinGecko, separates Market Mark, Pool Reserve, and Jupiter Exact Quotes, and reclaims locked SPL & Token-2022 rent via local MWA signing.",
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
        )

        Button(
            onClick = onConnect,
            enabled = !isWalletLoading,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("connect_seeker_button"),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = SolanaEmerald, contentColor = SolanaEmeraldOn),
        ) {
            if (isWalletLoading) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = SolanaEmeraldOn)
                Spacer(modifier = Modifier.width(10.dp))
                Text("Opening Seeker / MWA Wallet…", fontWeight = FontWeight.Bold)
            } else {
                Icon(Icons.Filled.AccountBalanceWallet, contentDescription = null, modifier = Modifier.size(19.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Connect Seeker / MWA Wallet", fontWeight = FontWeight.Bold)
            }
        }

        OutlinedButton(
            onClick = onOpenWatch,
            enabled = !isWalletLoading,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("watch_any_address_button"),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, MetallicBorderBright),
        ) {
            Icon(Icons.Filled.Visibility, contentDescription = null, tint = TitaniumSky, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Watch Any Address", color = TextPrimary, fontWeight = FontWeight.SemiBold)
        }

        TextButton(
            onClick = onOpenDemo,
            enabled = !isWalletLoading,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("open_mainnet_demo_button"),
        ) {
            Text(
                "Or load live public Mainnet demo wallet →",
                color = WarmAmber,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun BatchToolbar(
    selectedCount: Int,
    watchOnly: Boolean,
    isActionLoading: Boolean,
    isInventoryLoading: Boolean,
    onReviewSelected: () -> Unit,
    onRefresh: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Button(
            onClick = onReviewSelected,
            enabled = selectedCount > 0 && !watchOnly && !isActionLoading,
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("review_selected_button")
                .semantics { contentDescription = "Review selected cleanup accounts" },
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = SolanaEmerald,
                contentColor = SolanaEmeraldOn,
                disabledContainerColor = TitaniumElevated,
                disabledContentColor = TextMuted,
            ),
        ) {
            Text(
                if (selectedCount == 0) "Select items to batch clean" else "Review $selectedCount Selected",
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        OutlinedButton(
            onClick = onRefresh,
            enabled = !isInventoryLoading,
            modifier = Modifier
                .height(48.dp)
                .testTag("refresh_inventory_button"),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, MetallicBorder),
        ) {
            if (isInventoryLoading) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = SolanaEmerald)
            } else {
                Icon(Icons.Filled.Refresh, contentDescription = "Refresh inventory", tint = TextPrimary, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Sync", color = TextPrimary, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InboxTokenCard(
    token: TokenAccountDto,
    network: String,
    selected: Boolean,
    watchOnly: Boolean,
    actionLoading: Boolean,
    onSelectedChange: (Boolean) -> Unit,
    onKeep: () -> Unit,
    onSell: () -> Unit,
    onReview: () -> Unit,
) {
    var evidenceExpanded by remember(token.tokenAccount) { mutableStateOf(false) }

    val hasBalance = token.balanceRaw != "0"
    val protectedReason = HaulSafetyRules.protectionReason(token)
    val burnEnabled = HaulSafetyRules.canBurnOrClose(token, watchOnly, actionLoading)
    val sellEnabled = HaulSafetyRules.canSell(token, network, watchOnly, actionLoading)
    val keepEnabled = HaulSafetyRules.canKeepOrPin(watchOnly, actionLoading)
    val programLabel = HaulSafetyRules.programDisplayName(token.programId, token.programKind)
    val isToken2022 = HaulSafetyRules.isToken2022(token.programId, token.programKind)

    val jupiterQuoteDisplay = when {
        !hasBalance -> "Empty (0)"
        network != "mainnet" -> "Mainnet only"
        !token.isAssociatedTokenAccount -> "Non-ATA"
        token.quotedProceedsUsd != null -> formatUsd(token.quotedProceedsUsd)
        token.jupiterRoute.available && token.jupiterRoute.outAmountRaw != null -> {
            val outLamports = token.jupiterRoute.outAmountRaw.toLongOrNull()
            if (outLamports != null) "${formatSol(outLamports)} SOL" else "Route ready"
        }
        token.jupiterRoute.status == "not_queried" -> "Fetch on Sell"
        else -> "No route"
    }
    val jupiterQuoteAccent = when {
        token.quotedProceedsUsd != null || token.jupiterRoute.available -> SolanaEmerald
        token.jupiterRoute.status == "not_queried" && hasBalance && network == "mainnet" -> TitaniumSky
        !hasBalance -> TextMuted
        else -> CoralCrimson
    }

    PremiumCard(
        accentBorder = when {
            selected -> SolanaEmerald
            token.honeypot == true -> CoralCrimson
            token.pinned -> WarmAmber
            else -> null
        },
        modifier = Modifier.testTag("token_card_${token.tokenAccount}"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Checkbox(
                checked = selected,
                onCheckedChange = onSelectedChange,
                enabled = burnEnabled,
                colors = CheckboxDefaults.colors(
                    checkedColor = SolanaEmerald,
                    checkmarkColor = SolanaEmeraldOn,
                    uncheckedColor = TextMuted,
                    disabledUncheckedColor = TextMuted.copy(alpha = 0.35f),
                ),
                modifier = Modifier
                    .size(48.dp)
                    .semantics { contentDescription = "Select ${token.symbol ?: token.mint} for cleanup" },
            )
            TokenAvatar(token.name, token.symbol, token.logoUrl)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    token.symbol ?: token.name ?: shortAddress(token.mint),
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    shortAddress(token.mint),
                    style = HaulMonoStyles.Label,
                    color = TextMuted,
                )
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    formatTokenAmount(token.balanceUi),
                    style = HaulMonoStyles.Title,
                    color = TextPrimary,
                )
                Text(
                    token.priceUsd?.let { "${formatUsd(it)}/tok" } ?: "Unpriced",
                    style = HaulMonoStyles.Label,
                    color = TextSecondary,
                )
            }
        }

        // STRICT 3-NUMBER SEPARATION STRIP
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(ObsidianCarbon.copy(alpha = 0.72f))
                .border(1.dp, MetallicBorderSubtle, RoundedCornerShape(16.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MetricTile(
                label = "Market Mark",
                value = formatUsd(token.marketMarkUsd),
                accent = TextPrimary,
                caption = "bal × price",
                modifier = Modifier.weight(1f),
            )
            MetricTile(
                label = "Pool Reserve",
                value = formatUsd(token.reserveUsd),
                accent = TitaniumSky,
                caption = "depth",
                modifier = Modifier.weight(1f),
            )
            MetricTile(
                label = "Jupiter Quote",
                value = jupiterQuoteDisplay,
                accent = jupiterQuoteAccent,
                caption = "exact swap",
                modifier = Modifier.weight(1f),
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(TitaniumElevated.copy(alpha = 0.65f))
                .border(1.dp, MetallicBorderSubtle, RoundedCornerShape(14.dp))
                .clickable { evidenceExpanded = !evidenceExpanded }
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .testTag("evidence_toggle_${token.tokenAccount}"),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("ACCOUNT RENT", style = MaterialTheme.typography.labelSmall, color = TextMuted, letterSpacing = 0.8.sp)
                Text(
                    "${formatSolPrecision(token.lamports)} SOL",
                    style = HaulMonoStyles.Title,
                    color = SolanaEmerald,
                )
                Text(
                    formatLamports(token.lamports),
                    style = HaulMonoStyles.Label,
                    color = TextMuted,
                )
            }
            Column(
                modifier = Modifier.width(120.dp),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                GtScoreMeter(score = token.gtScore)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        if (evidenceExpanded) "Hide evidence" else "Risk evidence",
                        style = MaterialTheme.typography.labelSmall,
                        color = TitaniumSky,
                    )
                    Icon(
                        imageVector = if (evidenceExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = if (evidenceExpanded) "Collapse evidence" else "Expand evidence",
                        tint = TitaniumSky,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            GlowBadge(
                label = programLabel,
                color = if (isToken2022) WarmAmber else TitaniumSky,
            )
            if (token.pinned) {
                GlowBadge(label = "Pinned", color = WarmAmber, icon = Icons.Filled.PushPin)
            }
            if (token.honeypot == true) {
                GlowBadge(label = "Honeypot Warning", color = CoralCrimson, icon = Icons.Filled.Warning)
            } else if (token.honeypot == false) {
                GlowBadge(label = "No Honeypot Flag", color = SolanaEmerald)
            }
            token.mintAuthorityRenounced?.let { renounced ->
                GlowBadge(
                    label = if (renounced) "Mint Renounced" else "Mint Active",
                    color = if (renounced) SolanaEmerald else WarmAmber,
                )
            }
            token.freezeAuthorityRenounced?.let { renounced ->
                GlowBadge(
                    label = if (renounced) "Freeze Renounced" else "Freeze Active",
                    color = if (renounced) SolanaEmerald else CoralCrimson,
                )
            }
            token.topHolderConcentrationPct?.let { pct ->
                val pctColor = when {
                    pct >= 50.0 -> CoralCrimson
                    pct >= 25.0 -> WarmAmber
                    else -> TextSecondary
                }
                GlowBadge(
                    label = "Top Holders ${String.format(Locale.US, "%.1f%%", pct)}",
                    color = pctColor,
                )
            }
        }

        AnimatedVisibility(
            visible = evidenceExpanded,
            enter = fadeIn(spring(stiffness = Spring.StiffnessMediumLow)) + expandVertically(),
            exit = fadeOut() + shrinkVertically(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(ObsidianCarbon.copy(alpha = 0.85f))
                    .border(1.dp, MetallicBorderSubtle, RoundedCornerShape(14.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    "ONCHAIN & LIQUIDITY EVIDENCE",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted,
                    letterSpacing = 1.sp,
                    fontWeight = FontWeight.Bold,
                )
                EvidenceKeyValue("Token Account", shortAddress(token.tokenAccount))
                EvidenceKeyValue("Program", programLabel)
                EvidenceKeyValue("Account State", token.state.uppercase())
                EvidenceKeyValue("Exact Rent", "${formatSolPrecision(token.lamports)} SOL (${formatLamports(token.lamports)})")
                token.holders?.let { EvidenceKeyValue("Holders", String.format(Locale.US, "%,.0f", it)) }
                token.topHolderConcentrationPct?.let {
                    EvidenceKeyValue("Top-Holder Share", String.format(Locale.US, "%.2f%%", it))
                }
                token.jupiterRoute.priceImpactPct?.let {
                    EvidenceKeyValue("Jupiter Price Impact", String.format(Locale.US, "%.3f%%", it))
                }
                if (token.extensions.isNotEmpty()) {
                    EvidenceKeyValue("Extensions", token.extensions.joinToString(", "))
                }
                HorizontalDivider(color = MetallicBorderSubtle)
                DataAttribution()
            }
        }

        if (protectedReason != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(Icons.Filled.Lock, contentDescription = null, tint = WarmAmber, modifier = Modifier.size(14.dp))
                Text(
                    "Protected: $protectedReason",
                    color = WarmAmber,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }

        if (hasBalance && !token.isAssociatedTokenAccount) {
            Text(
                "Non-associated token account: Sell is disabled so Jupiter cannot spend a different holding.",
                color = CoralCrimson,
                style = MaterialTheme.typography.bodySmall,
            )
        } else if (hasBalance && network == "mainnet" && !HaulSafetyRules.routeAllowsSell(token)) {
            Text(
                if (!HaulSafetyRules.isProtectedFromBurn(token)) {
                    "No Jupiter swap route for this exact size. Sell is disabled — Haul never auto-selects Burn."
                } else {
                    "No Jupiter swap route for this exact size. Sell is disabled and this protected holding cannot be burned."
                },
                color = WarmAmber,
                style = MaterialTheme.typography.bodySmall,
            )
        } else if (hasBalance && network != "mainnet") {
            Text(
                "Devnet asset: Jupiter sell is mainnet-only. Pricing reflects Mainnet Reference.",
                color = TitaniumSky,
                style = MaterialTheme.typography.bodySmall,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                onClick = onKeep,
                enabled = keepEnabled,
                modifier = Modifier
                    .weight(0.95f)
                    .height(48.dp)
                    .testTag("keep_button_${token.tokenAccount}"),
                shape = RoundedCornerShape(13.dp),
                contentPadding = PaddingValues(horizontal = 8.dp),
                border = BorderStroke(1.dp, if (token.pinned) WarmAmber.copy(alpha = 0.6f) else MetallicBorder),
            ) {
                Icon(
                    Icons.Filled.PushPin,
                    contentDescription = null,
                    tint = if (keepEnabled) (if (token.pinned) WarmAmber else TextPrimary) else TextMuted,
                    modifier = Modifier.size(15.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    if (token.pinned) "Unpin" else "Keep",
                    color = if (keepEnabled) (if (token.pinned) WarmAmber else TextPrimary) else TextMuted,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
            }

            OutlinedButton(
                onClick = onSell,
                enabled = sellEnabled,
                modifier = Modifier
                    .weight(0.95f)
                    .height(48.dp)
                    .testTag("sell_button_${token.tokenAccount}"),
                shape = RoundedCornerShape(13.dp),
                contentPadding = PaddingValues(horizontal = 8.dp),
                border = BorderStroke(1.dp, if (sellEnabled) SolanaEmerald.copy(alpha = 0.55f) else MetallicBorderSubtle),
            ) {
                Icon(
                    Icons.Filled.SwapHoriz,
                    contentDescription = null,
                    tint = if (sellEnabled) SolanaEmerald else TextMuted,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    "Sell",
                    color = if (sellEnabled) SolanaEmerald else TextMuted,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
            }

            Button(
                onClick = onReview,
                enabled = burnEnabled,
                modifier = Modifier
                    .weight(1.3f)
                    .height(48.dp)
                    .testTag("burn_button_${token.tokenAccount}"),
                shape = RoundedCornerShape(13.dp),
                contentPadding = PaddingValues(horizontal = 10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (!hasBalance) SolanaEmerald else CoralCrimson,
                    contentColor = if (!hasBalance) SolanaEmeraldOn else CoralCrimsonOn,
                    disabledContainerColor = TitaniumElevated,
                    disabledContentColor = TextMuted,
                ),
            ) {
                Icon(
                    imageVector = if (!hasBalance) Icons.Filled.CleaningServices else Icons.Filled.LocalFireDepartment,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp),
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    if (!hasBalance) "Reclaim" else "Burn + Reclaim",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun EvidenceKeyValue(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = TextMuted)
        Text(
            value,
            style = HaulMonoStyles.Label,
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
