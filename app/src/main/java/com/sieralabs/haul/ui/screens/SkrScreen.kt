package com.sieralabs.haul.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Refresh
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sieralabs.haul.HaulUiState
import com.sieralabs.haul.data.api.SkrEpochDto
import com.sieralabs.haul.domain.HaulSafetyRules
import com.sieralabs.haul.ui.components.DataAttribution
import com.sieralabs.haul.ui.components.EmptyState
import com.sieralabs.haul.ui.components.ErrorCard
import com.sieralabs.haul.ui.components.GlowBadge
import com.sieralabs.haul.ui.components.MetricTile
import com.sieralabs.haul.ui.components.PremiumCard
import com.sieralabs.haul.ui.components.ScreenEyebrow
import com.sieralabs.haul.ui.components.ScreenTitle
import com.sieralabs.haul.ui.components.ShimmerTokenCardSkeleton
import com.sieralabs.haul.ui.components.formatUsd
import com.sieralabs.haul.ui.components.shortAddress
import com.sieralabs.haul.ui.theme.HaulMonoStyles
import com.sieralabs.haul.ui.theme.MetallicBorder
import com.sieralabs.haul.ui.theme.MetallicBorderSubtle
import com.sieralabs.haul.ui.theme.ObsidianCarbon
import com.sieralabs.haul.ui.theme.SolanaEmerald
import com.sieralabs.haul.ui.theme.TextMuted
import com.sieralabs.haul.ui.theme.TextPrimary
import com.sieralabs.haul.ui.theme.TextSecondary
import com.sieralabs.haul.ui.theme.TitaniumHighlight
import com.sieralabs.haul.ui.theme.TitaniumSky
import com.sieralabs.haul.ui.theme.WarmAmber
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SkrScreen(
    state: HaulUiState,
    onLoad: () -> Unit,
    onOpenWatch: () -> Unit = {},
) {
    val haptic = LocalHapticFeedback.current
    var showAllEpochs by remember { mutableStateOf(false) }

    LaunchedEffect(state.activeAddress) {
        if (state.activeAddress != null) onLoad()
    }

    val skr = state.skr

    PullToRefreshBox(
        isRefreshing = state.isActionLoading && skr != null,
        onRefresh = {
            if (state.activeAddress != null) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onLoad()
            }
        },
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("skr_screen"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ScreenEyebrow("SKR Yield Ledger", color = SolanaEmerald)
                if (skr?.spotUsd != null) {
                    GlowBadge("Spot ${formatUsd(skr.spotUsd)}", TitaniumSky)
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            ScreenTitle(
                title = "SKR Position & Yield",
                subtitle = "Live liquid vs. staked split, 48-hour unstake cooldown, and per-epoch historical USD attribution.",
            )
        }

        state.error?.let { err ->
            item { ErrorCard(message = err, onRetry = if (state.activeAddress != null) onLoad else null) }
        }

        if (state.isActionLoading && skr == null) {
            items(2) { ShimmerTokenCardSkeleton() }
        } else {
            when {
                state.activeAddress == null -> item {
                    EmptyState(
                        title = "No Wallet Selected",
                        body = "Connect a Seeker wallet or inspect any public Solana address in Watch Mode to view live SKR liquid, staked, and epoch yield data.",
                        icon = Icons.AutoMirrored.Filled.ShowChart,
                        accent = SolanaEmerald,
                        actionLabel = "Watch Any Address",
                        onAction = onOpenWatch,
                    )
                }
                skr == null -> item {
                    EmptyState(
                        title = "SKR Ledger Ready",
                        body = "Fetch live onchain liquid SKR balances, guardian staking positions, and bounded epoch attribution.",
                        icon = Icons.AutoMirrored.Filled.ShowChart,
                        accent = SolanaEmerald,
                        actionLabel = "Load SKR Ledger",
                        onAction = onLoad,
                    )
                }
                else -> {
                    val totalSkr = (skr.liquid.skr + skr.staking.currentSkr + skr.staking.unstakingSkr).coerceAtLeast(0.0)
                    val liquidFraction = if (totalSkr > 0.0) (skr.liquid.skr / totalSkr).toFloat().coerceIn(0f, 1f) else 0.5f
                    val stakedFraction = if (totalSkr > 0.0) (skr.staking.currentSkr / totalSkr).toFloat().coerceIn(0f, 1f) else 0.5f
                    val cooldownFraction = if (totalSkr > 0.0) (skr.staking.unstakingSkr / totalSkr).toFloat().coerceIn(0f, 1f) else 0f

                    // Liquid vs Staked Split Card
                    item {
                        PremiumCard(elevated = true, accentBorder = SolanaEmerald) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column {
                                    Text("TOTAL SKR POSITION", style = MaterialTheme.typography.labelSmall, color = TextMuted, letterSpacing = 1.sp)
                                    Text(
                                        "${String.format(Locale.US, "%,.4f", totalSkr)} SKR",
                                        style = HaulMonoStyles.Headline,
                                        color = TextPrimary,
                                    )
                                }
                                OutlinedButton(
                                    onClick = onLoad,
                                    enabled = !state.isActionLoading,
                                    modifier = Modifier.height(48.dp).testTag("skr_refresh_button"),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, MetallicBorder),
                                ) {
                                    Icon(Icons.Filled.Refresh, contentDescription = "Refresh SKR", tint = SolanaEmerald, modifier = Modifier.size(16.dp))
                                }
                            }

                            // Visual Liquid vs Staked Split Bar
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(12.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(TitaniumHighlight),
                                ) {
                                    if (totalSkr > 0.0) {
                                        if (liquidFraction > 0.01f) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxHeight()
                                                    .weight(liquidFraction.coerceAtLeast(0.02f))
                                                    .background(SolanaEmerald),
                                            )
                                        }
                                        if (stakedFraction > 0.01f) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxHeight()
                                                    .weight(stakedFraction.coerceAtLeast(0.02f))
                                                    .background(WarmAmber),
                                            )
                                        }
                                        if (cooldownFraction > 0.01f) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxHeight()
                                                    .weight(cooldownFraction.coerceAtLeast(0.02f))
                                                    .background(TitaniumSky),
                                            )
                                        }
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    LegendDot(
                                        label = "Liquid ${String.format(Locale.US, "%.0f%%", liquidFraction * 100f)}",
                                        color = SolanaEmerald,
                                    )
                                    LegendDot(
                                        label = "Staked ${String.format(Locale.US, "%.0f%%", stakedFraction * 100f)}",
                                        color = WarmAmber,
                                    )
                                    if (skr.staking.unstakingSkr > 0.0) {
                                        LegendDot(
                                            label = "Cooldown ${String.format(Locale.US, "%.0f%%", cooldownFraction * 100f)}",
                                            color = TitaniumSky,
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(ObsidianCarbon.copy(alpha = 0.72f))
                                    .border(1.dp, MetallicBorderSubtle, RoundedCornerShape(14.dp))
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                MetricTile(
                                    label = "Liquid",
                                    value = String.format(Locale.US, "%.4f", skr.liquid.skr),
                                    caption = formatUsd(skr.liquid.usd),
                                    accent = SolanaEmerald,
                                    modifier = Modifier.weight(1f),
                                )
                                MetricTile(
                                    label = "Staked",
                                    value = String.format(Locale.US, "%.4f", skr.staking.currentSkr),
                                    caption = "onchain",
                                    accent = WarmAmber,
                                    modifier = Modifier.weight(1f),
                                )
                                MetricTile(
                                    label = "Earned",
                                    value = String.format(Locale.US, "%.4f", skr.staking.earnedSkr),
                                    caption = formatUsd(skr.staking.earnedUsdCurrentPrice),
                                    accent = TitaniumSky,
                                    modifier = Modifier.weight(1f),
                                )
                            }

                            // 48-Hour Unstake Cooldown Indicator Strip
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(WarmAmber.copy(alpha = 0.10f))
                                    .border(1.dp, WarmAmber.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                                    .testTag("skr_cooldown_banner"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(Icons.Filled.HourglassTop, contentDescription = null, tint = WarmAmber, modifier = Modifier.size(18.dp))
                                    Column {
                                        Text(
                                            "${skr.staking.cooldownHours}-Hour Unstake Cooldown",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = WarmAmber,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Text(
                                            if (skr.staking.unstakingSkr > 0.0) {
                                                "${String.format(Locale.US, "%.4f", skr.staking.unstakingSkr)} SKR currently cooling down"
                                            } else {
                                                "No SKR currently in unstake cooldown"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextSecondary,
                                        )
                                    }
                                }
                                GlowBadge("${skr.staking.cooldownHours}h", WarmAmber)
                            }
                        }
                    }

                    // Per-Epoch Yield Ledger + Dated Historical USD Attribution Chart
                    skr.yieldAttribution?.let { attribution ->
                        val datedTotalUsd = HaulSafetyRules.totalDatedEpochUsd(attribution.epochs)
                        item {
                            PremiumCard(modifier = Modifier.testTag("skr_yield_attribution_card")) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            "Per-Epoch Yield Ledger",
                                            style = MaterialTheme.typography.titleLarge,
                                            color = TextPrimary,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Text(
                                            "Dated historical CoinGecko price per epoch — never multiplied by today's spot price.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextSecondary,
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    GlowBadge(
                                        label = if (attribution.complete) "BOUNDED" else "ESTIMATED",
                                        color = if (attribution.complete) SolanaEmerald else WarmAmber,
                                    )
                                }

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(ObsidianCarbon.copy(alpha = 0.72f))
                                        .border(1.dp, MetallicBorderSubtle, RoundedCornerShape(14.dp))
                                        .padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    MetricTile(
                                        label = "Dated USD Sum",
                                        value = if (attribution.epochs.any { it.usdValue != null }) formatUsd(datedTotalUsd) else "—",
                                        accent = SolanaEmerald,
                                        modifier = Modifier.weight(1f),
                                    )
                                    MetricTile(
                                        label = "Epochs",
                                        value = "${attribution.epochs.size}",
                                        caption = "${attribution.epochSeconds / 3600}h window",
                                        accent = TitaniumSky,
                                        modifier = Modifier.weight(1f),
                                    )
                                }

                                if (attribution.epochs.isEmpty()) {
                                    Text(
                                        "No bounded epoch rows are available for this wallet yet.",
                                        color = TextMuted,
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                } else {
                                    DatedYieldAttributionChart(epochs = attribution.epochs.takeLast(12))

                                    HorizontalDivider(color = MetallicBorderSubtle)

                                    val visibleEpochs = if (showAllEpochs) attribution.epochs.reversed() else attribution.epochs.takeLast(6).reversed()
                                    visibleEpochs.forEach { epoch ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 4.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Column {
                                                Text(
                                                    "Epoch ${epoch.epoch}",
                                                    style = HaulMonoStyles.Title,
                                                    color = TextPrimary,
                                                )
                                                Text(
                                                    "Ended ${epoch.endAt.take(10)}",
                                                    style = HaulMonoStyles.Label,
                                                    color = TextMuted,
                                                )
                                            }
                                            Column(horizontalAlignment = Alignment.End) {
                                                Text(
                                                    "+${String.format(Locale.US, "%.4f", epoch.rewardSkr)} SKR",
                                                    style = HaulMonoStyles.Title,
                                                    color = SolanaEmerald,
                                                )
                                                val pricePart = epoch.priceUsd?.let { "@ ${formatUsd(it)}" } ?: "dated price N/A"
                                                Text(
                                                    "$pricePart • ${formatUsd(epoch.usdValue)}",
                                                    style = HaulMonoStyles.Label,
                                                    color = TextSecondary,
                                                )
                                            }
                                        }
                                    }

                                    if (attribution.epochs.size > 6) {
                                        TextButton(
                                            onClick = { showAllEpochs = !showAllEpochs },
                                            modifier = Modifier.fillMaxWidth().height(48.dp),
                                        ) {
                                            Text(
                                                if (showAllEpochs) "Show Recent 6 Epochs" else "Show All ${attribution.epochs.size} Bounded Epochs",
                                                color = SolanaEmerald,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                        }
                                    }
                                }

                                DataAttribution()
                            }
                        }
                    }

                    // Guardian Stake Positions
                    if (skr.staking.positions.isEmpty()) {
                        item {
                            EmptyState(
                                title = "No Active Stake Position",
                                body = "Liquid SKR balances are read live from onchain accounts. No active UserStake guardian accounts were found for this wallet.",
                                icon = Icons.Filled.AccountBalance,
                                accent = WarmAmber,
                            )
                        }
                    } else {
                        item {
                            Text(
                                "GUARDIAN POSITIONS (${skr.staking.positions.size})",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted,
                                letterSpacing = 1.2.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        items(skr.staking.positions, key = { it.account }) { position ->
                            PremiumCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text("Guardian Stake", style = MaterialTheme.typography.titleMedium, color = TextPrimary, fontWeight = FontWeight.Bold)
                                    Text(shortAddress(position.account), style = HaulMonoStyles.Label, color = TextMuted)
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    MetricTile("Deposited", String.format(Locale.US, "%.4f", position.depositedSkr), accent = TextPrimary, modifier = Modifier.weight(1f))
                                    MetricTile("Current", String.format(Locale.US, "%.4f", position.currentSkr), accent = SolanaEmerald, modifier = Modifier.weight(1f))
                                    MetricTile("Unstaking", String.format(Locale.US, "%.4f", position.unstakingSkr), accent = WarmAmber, modifier = Modifier.weight(1f))
                                }
                                position.withdrawAvailableAt?.let { unlock ->
                                    GlowBadge("Withdraw unlocks $unlock", WarmAmber, Icons.Filled.HourglassTop)
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 18.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DataAttribution()
                Text("Dated Historical Pricing", style = MaterialTheme.typography.labelSmall, color = TextMuted)
            }
        }
    }
    }
}

@Composable
private fun DatedYieldAttributionChart(epochs: List<SkrEpochDto>) {
    val haptic = LocalHapticFeedback.current
    var selectedIndex by remember(epochs) { mutableIntStateOf((epochs.size - 1).coerceAtLeast(0)) }
    val selectedEpoch = epochs.getOrNull(selectedIndex)
    val values = epochs.map { it.rewardSkr }
    val maxVal = (values.maxOrNull() ?: 0.0).coerceAtLeast(0.0001)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(ObsidianCarbon.copy(alpha = 0.78f))
            .border(1.dp, MetallicBorderSubtle, RoundedCornerShape(16.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "EPOCH SKR YIELD CHART",
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted,
                letterSpacing = 0.9.sp,
            )
            Text(
                "Tap any bar to inspect",
                style = HaulMonoStyles.Label,
                color = SolanaEmerald,
            )
        }

        // Interactive Floating Inspection Tooltip for Tapped Epoch
        selectedEpoch?.let { ep ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(TitaniumHighlight.copy(alpha = 0.65f))
                    .border(1.dp, SolanaEmerald.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .testTag("skr_selected_epoch_tooltip"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text("Epoch ${ep.epoch} • ${ep.endAt.take(10)}", style = HaulMonoStyles.Label, color = TextPrimary, fontWeight = FontWeight.Bold)
                    Text(
                        ep.priceUsd?.let { "Dated price ${formatUsd(it)}" } ?: "Dated price unavailable",
                        style = HaulMonoStyles.Label,
                        color = TextSecondary,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("+${String.format(Locale.US, "%.4f", ep.rewardSkr)} SKR", style = HaulMonoStyles.Body, color = SolanaEmerald, fontWeight = FontWeight.Bold)
                    Text(formatUsd(ep.usdValue), style = HaulMonoStyles.Label, color = WarmAmber, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(124.dp)
                .pointerInput(epochs) {
                    detectTapGestures { offset ->
                        if (epochs.isNotEmpty() && size.width > 0) {
                            val idx = ((offset.x / size.width.toFloat()) * epochs.size)
                                .toInt()
                                .coerceIn(0, epochs.size - 1)
                            if (idx != selectedIndex) {
                                selectedIndex = idx
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        }
                    }
                }
                .testTag("skr_dated_yield_chart"),
        ) {
            val count = epochs.size.coerceAtLeast(1)
            val gap = 8.dp.toPx()
            val barWidth = ((size.width - gap * (count - 1)) / count).coerceAtLeast(6.dp.toPx())
            val baselineY = size.height - 6.dp.toPx()

            listOf(0.25f, 0.5f, 0.75f, 1.0f).forEach { fraction ->
                val y = baselineY - (baselineY - 12.dp.toPx()) * fraction
                drawLine(
                    color = MetallicBorderSubtle,
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1.dp.toPx(),
                )
            }

            epochs.forEachIndexed { index, epoch ->
                val isSelected = index == selectedIndex
                val metric = epoch.rewardSkr
                val heightRatio = (metric / maxVal).toFloat().coerceIn(0.08f, 1f)
                val barHeight = (baselineY - 12.dp.toPx()) * heightRatio
                val x = index * (barWidth + gap)
                val top = baselineY - barHeight
                val alphaScale = if (isSelected) 1f else 0.48f
                val baseColor = if (epoch.usdValue != null) SolanaEmerald else WarmAmber
                val brush = Brush.verticalGradient(
                    listOf(baseColor.copy(alpha = alphaScale), baseColor.copy(alpha = alphaScale * 0.35f)),
                    startY = top,
                    endY = baselineY,
                )
                drawRoundRect(
                    brush = brush,
                    topLeft = Offset(x, top),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                )
                if (isSelected) {
                    drawCircle(
                        color = WarmAmber,
                        radius = 3.5.dp.toPx(),
                        center = Offset(x + barWidth / 2f, (top - 6.dp.toPx()).coerceAtLeast(4.dp.toPx())),
                    )
                }
            }
        }

        if (epochs.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("Ep ${epochs.first().epoch}", style = HaulMonoStyles.Label, color = TextMuted)
                Text("Ep ${epochs.last().epoch}", style = HaulMonoStyles.Label, color = SolanaEmerald)
            }
        }
    }
}

@Composable
private fun LegendDot(label: String, color: androidx.compose.ui.graphics.Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(color))
        Text(label, style = HaulMonoStyles.Label, color = TextSecondary)
    }
}
