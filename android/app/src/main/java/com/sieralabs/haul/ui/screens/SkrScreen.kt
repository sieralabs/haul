package com.sieralabs.haul.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sieralabs.haul.HaulUiState
import com.sieralabs.haul.ui.components.EmptyState
import com.sieralabs.haul.ui.components.ErrorCard
import com.sieralabs.haul.ui.components.LoadingRow
import com.sieralabs.haul.ui.components.MetricTile
import com.sieralabs.haul.ui.components.PremiumCard
import com.sieralabs.haul.ui.components.formatUsd
import com.sieralabs.haul.ui.components.shortAddress
import com.sieralabs.haul.ui.theme.Gold400
import com.sieralabs.haul.ui.theme.Mint400
import com.sieralabs.haul.ui.theme.Sky400
import com.sieralabs.haul.ui.theme.TextMuted
import com.sieralabs.haul.ui.theme.TextPrimary
import com.sieralabs.haul.ui.theme.TextSecondary

@Composable
fun SkrScreen(state: HaulUiState, onLoad: () -> Unit) {
    var showAllEpochs by remember { mutableStateOf(false) }
    LaunchedEffect(state.activeAddress) { if (state.activeAddress != null) onLoad() }
    LazyColumn(modifier = Modifier.fillMaxSize().padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Text("SKR position", style = MaterialTheme.typography.headlineMedium, color = Mint400, fontWeight = FontWeight.Bold)
            Text("Liquid balance, staking positions, yield, and cooldowns from onchain state.", color = TextSecondary)
        }
        state.error?.let { item { ErrorCard(it) } }
        if (state.isActionLoading) item { LoadingRow("Reading SKR ledger…") }
        val skr = state.skr
        when {
            state.activeAddress == null -> item { EmptyState("No wallet selected", "Connect or watch a wallet to read its SKR position.") }
            skr == null -> item {
                EmptyState("SKR data not loaded", "Fetch the live liquid and staking split for this wallet.")
                Button(onClick = onLoad) { Text("Load SKR panel") }
            }
            else -> {
                item {
                    PremiumCard {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            MetricTile("Liquid", "${"%.4f".format(skr.liquid.skr)} SKR", accent = Mint400)
                            MetricTile("Staked", "${"%.4f".format(skr.staking.currentSkr)} SKR", accent = Gold400)
                            MetricTile("Earned", "${"%.4f".format(skr.staking.earnedSkr)} SKR", accent = Sky400)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            MetricTile("Liquid USD", formatUsd(skr.liquid.usd))
                            MetricTile("Yield USD", formatUsd(skr.staking.earnedUsdCurrentPrice))
                            MetricTile("Cooldown", "${skr.staking.cooldownHours}h")
                        }
                        Text("Current-price yield is separate from dated epoch valuation below.", color = TextSecondary, style = MaterialTheme.typography.bodySmall)
                    }
                }
                skr.yieldAttribution?.let { attribution ->
                    item {
                        PremiumCard {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Epoch attribution", style = MaterialTheme.typography.titleLarge, color = TextPrimary, fontWeight = FontWeight.Bold)
                                Text(
                                    if (attribution.complete) "BOUNDED" else "ESTIMATED",
                                    color = if (attribution.complete) Mint400 else Gold400,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Text(attribution.method, color = TextSecondary, style = MaterialTheme.typography.bodySmall)
                            if (attribution.epochs.isEmpty()) {
                                Text("No bounded epoch rows are available for this wallet yet.", color = TextMuted, style = MaterialTheme.typography.bodyMedium)
                            } else {
                                val visibleEpochs = if (showAllEpochs) attribution.epochs else attribution.epochs.takeLast(6)
                                visibleEpochs.forEach { epoch ->
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Column {
                                            Text("Epoch ${epoch.epoch}", color = TextPrimary, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                            Text("ends ${epoch.endAt.take(10)}", color = TextMuted, style = MaterialTheme.typography.labelSmall)
                                        }
                                        Column(horizontalAlignment = androidx.compose.ui.Alignment.End) {
                                            val priceLabel = epoch.priceUsd?.let { "@ " + formatUsd(it) } ?: "price unavailable"
                                            Text("${"%.4f".format(epoch.rewardSkr)} SKR", color = Mint400, fontWeight = FontWeight.Bold)
                                            Text(
                                                "$priceLabel • ${formatUsd(epoch.usdValue)}",
                                                color = TextSecondary,
                                                style = MaterialTheme.typography.labelSmall,
                                            )
                                        }
                                    }
                                }
                                if (attribution.epochs.size > 6) {
                                    TextButton(onClick = { showAllEpochs = !showAllEpochs }) {
                                        Text(if (showAllEpochs) "Show recent epochs only" else "Show all ${attribution.epochs.size} bounded epochs")
                                    }
                                }
                            }
                        }
                    }
                }
                if (skr.staking.positions.isEmpty()) {
                    item { EmptyState("No active stake position", "The liquid balance is real. No UserStake accounts were found for this wallet.") }
                } else {
                    items(skr.staking.positions, key = { it.account }) { position ->
                        PremiumCard {
                            Text("Guardian position", style = MaterialTheme.typography.titleMedium)
                            Text(shortAddress(position.account), color = TextMuted, style = MaterialTheme.typography.labelSmall)
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                MetricTile("Deposited", "${"%.4f".format(position.depositedSkr)}")
                                MetricTile("Current", "${"%.4f".format(position.currentSkr)}", accent = Mint400)
                                MetricTile("Unstaking", "${"%.4f".format(position.unstakingSkr)}", accent = Gold400)
                            }
                            position.withdrawAvailableAt?.let { Text("Withdraw available after $it", color = Gold400) }
                        }
                    }
                }
            }
        }
        item { Text("Data by CoinGecko API", color = TextMuted, style = MaterialTheme.typography.labelSmall) }
    }
}
