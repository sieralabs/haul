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
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sieralabs.haul.HaulUiState
import com.sieralabs.haul.data.api.TokenAccountDto
import com.sieralabs.haul.ui.components.EmptyState
import com.sieralabs.haul.ui.components.ErrorCard
import com.sieralabs.haul.ui.components.LoadingRow
import com.sieralabs.haul.ui.components.MetricTile
import com.sieralabs.haul.ui.components.PremiumCard
import com.sieralabs.haul.ui.components.TokenAvatar
import com.sieralabs.haul.ui.components.formatSol
import com.sieralabs.haul.ui.components.formatUsd
import com.sieralabs.haul.ui.components.shortAddress
import com.sieralabs.haul.ui.theme.Coral400
import com.sieralabs.haul.ui.theme.Gold400
import com.sieralabs.haul.ui.theme.Mint400
import com.sieralabs.haul.ui.theme.Sky400
import com.sieralabs.haul.ui.theme.TextMuted
import com.sieralabs.haul.ui.theme.TextSecondary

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
) {
    var selected by remember { mutableStateOf(setOf<String>()) }
    LaunchedEffect(state.inventory?.fetchedAt) {
        val valid = state.inventory?.accounts?.map { it.tokenAccount }?.toSet() ?: emptySet()
        selected = selected.intersect(valid)
    }
    PullToRefreshBox(
        isRefreshing = state.isInventoryLoading,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item { InboxHero(state, onConnect, onDisconnect, onNetworkChange) }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Button(
                        onClick = { onReviewSelection(selected.toList().take(12)) },
                        enabled = selected.isNotEmpty() && !state.watchOnly && !state.isActionLoading,
                        modifier = Modifier.weight(1f).semantics { contentDescription = "Review selected cleanup accounts" },
                    ) { Text(if (selected.isEmpty()) "Select accounts" else "Review ${selected.size} selected") }
                    OutlinedButton(onClick = onRefresh, enabled = !state.isInventoryLoading) { Text("Refresh") }
                }
            }
            state.error?.let { item { ErrorCard(it) } }
            state.message?.let {
                item {
                    Text(it, color = Mint400, style = MaterialTheme.typography.bodyMedium)
                }
            }
            val inventory = state.inventory
            when {
                inventory == null && state.isInventoryLoading -> item { LoadingRow("Loading wallet inventory…") }
                inventory == null -> item { EmptyState("Connect or watch a wallet", "Haul will price inbound tokens and show the exact SOL locked in token-account rent.") }
                inventory.accounts.isEmpty() -> item { EmptyState("No new arrivals — your wallet is clean", "There are no token accounts in this inventory snapshot.") }
                else -> {
                    items(inventory.accounts, key = { it.tokenAccount }) { token ->
                        InboxTokenCard(
                            token = token,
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
            item {
                Text(
                    state.inventory?.attribution ?: "Data by CoinGecko API",
                    modifier = Modifier.padding(vertical = 18.dp),
                    color = TextMuted,
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        }
    }
}

@Composable
private fun InboxHero(
    state: HaulUiState,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
    onNetworkChange: (String) -> Unit,
) {
    PremiumCard(modifier = Modifier.padding(top = 16.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Haul", style = MaterialTheme.typography.displaySmall, color = Mint400, fontWeight = FontWeight.Bold)
                Text("Seeker inbox for wallet arrivals", color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
            }
            FilterChip(
                selected = state.network == "devnet",
                onClick = { onNetworkChange(if (state.network == "devnet") "mainnet" else "devnet") },
                label = { Text(if (state.network == "devnet") "Devnet" else "Mainnet") },
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            MetricTile("Reclaimable", "${formatSol(state.inventory?.reclaimableLamports ?: 0)} SOL", accent = Gold400)
            MetricTile("Market mark", formatUsd(state.inventory?.totalMarketMarkUsd), accent = Mint400)
            MetricTile("Priced", "${state.inventory?.pricedTokens ?: 0}", accent = Sky400)
        }
        val active = state.activeAddress
        if (active == null) {
            Button(onClick = onConnect, enabled = !state.isWalletLoading, modifier = Modifier.fillMaxWidth()) {
                Text(if (state.isWalletLoading) "Opening wallet…" else "Connect Seeker wallet")
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(if (state.watchOnly) "Watch-only wallet" else "Connected wallet", color = TextSecondary, style = MaterialTheme.typography.labelSmall)
                    Text(shortAddress(active), style = MaterialTheme.typography.titleMedium)
                }
                if (!state.watchOnly) TextButton(onClick = onDisconnect) { Text("Disconnect") }
            }
            if (state.watchOnly) Text("Read-only mode: prices and inventory are live, signing is disabled.", color = Gold400, style = MaterialTheme.typography.bodySmall)
        }
        if (state.inventory?.priceReferenceOnly == true) {
            Text("Devnet inventory with mainnet prices shown as reference data.", color = Sky400, style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun InboxTokenCard(
    token: TokenAccountDto,
    selected: Boolean,
    watchOnly: Boolean,
    actionLoading: Boolean,
    onSelectedChange: (Boolean) -> Unit,
    onKeep: () -> Unit,
    onSell: () -> Unit,
    onReview: () -> Unit,
) {
    PremiumCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Checkbox(
                checked = selected,
                onCheckedChange = onSelectedChange,
                enabled = !token.excluded && token.state == "initialized",
                modifier = Modifier.semantics { contentDescription = "Select ${token.symbol ?: token.mint} for cleanup" },
            )
            TokenAvatar(token.name, token.symbol, token.logoUrl)
            Column(modifier = Modifier.weight(1f)) {
                Text(token.symbol ?: token.name ?: shortAddress(token.mint), style = MaterialTheme.typography.titleMedium)
                Text(shortAddress(token.mint), color = TextMuted, style = MaterialTheme.typography.labelSmall)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("${token.balanceUi} ${token.symbol ?: ""}".trim(), color = Mint400, style = MaterialTheme.typography.labelLarge)
                Text(formatUsd(token.marketMarkUsd), color = TextSecondary, style = MaterialTheme.typography.bodySmall)
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            MetricTile("Rent", "${formatSol(token.lamports)} SOL", accent = Gold400)
            MetricTile("Reserve", formatUsd(token.reserveUsd), accent = Sky400)
            MetricTile("GT", token.gtScore?.let { "%.0f".format(it) } ?: "—")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            EvidencePill(if (token.honeypot == true) "Honeypot risk" else "No honeypot flag", token.honeypot == true)
            EvidencePill(if (token.freezeAuthorityRenounced == true) "Freeze renounced" else "Freeze unknown", token.freezeAuthorityRenounced != true)
            EvidencePill("${token.holders?.toInt() ?: 0} holders", false)
        }
        token.exclusionReason?.let {
            Text("Protected: $it", color = Gold400, style = MaterialTheme.typography.bodySmall)
        }
        if (token.balanceRaw != "0" && !token.jupiterRoute.available) {
            Text("No Jupiter route for the exact size. This token remains unselected; Burn is not available.", color = Coral400, style = MaterialTheme.typography.bodySmall)
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onKeep, enabled = !actionLoading, modifier = Modifier.weight(1f)) {
                Text(if (token.pinned) "Unpin" else "Keep")
            }
            OutlinedButton(
                onClick = onSell,
                enabled = !watchOnly && !actionLoading && token.balanceRaw != "0" && token.jupiterRoute.available,
                modifier = Modifier.weight(1f),
            ) { Text("Sell") }
            Button(
                onClick = onReview,
                enabled = !watchOnly && !actionLoading && !token.excluded && token.state == "initialized" && (token.balanceRaw == "0" || token.jupiterRoute.available),
                colors = ButtonDefaults.buttonColors(containerColor = Coral400, contentColor = MaterialTheme.colorScheme.onError),
                modifier = Modifier.weight(1.2f),
            ) { Text(if (token.balanceRaw == "0") "Reclaim" else "Burn + reclaim") }
        }
    }
}

@Composable
private fun EvidencePill(label: String, danger: Boolean) {
    Text(
        label,
        color = if (danger) Coral400 else TextSecondary,
        style = MaterialTheme.typography.labelSmall,
        modifier = Modifier.padding(vertical = 2.dp),
    )
}
