package com.sieralabs.haul.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sieralabs.haul.HaulUiState
import com.sieralabs.haul.data.api.TokenAccountDto
import com.sieralabs.haul.ui.components.DataAttribution
import com.sieralabs.haul.ui.components.EmptyState
import com.sieralabs.haul.ui.components.ErrorCard
import com.sieralabs.haul.ui.components.GlowBadge
import com.sieralabs.haul.ui.components.LoadingRow
import com.sieralabs.haul.ui.components.MetricTile
import com.sieralabs.haul.ui.components.PremiumCard
import com.sieralabs.haul.ui.components.ScreenEyebrow
import com.sieralabs.haul.ui.components.TokenAvatar
import com.sieralabs.haul.ui.components.formatSol
import com.sieralabs.haul.ui.components.formatUsd
import com.sieralabs.haul.ui.components.shortAddress
import com.sieralabs.haul.ui.theme.Coral400
import com.sieralabs.haul.ui.theme.Gold400
import com.sieralabs.haul.ui.theme.Ink850
import com.sieralabs.haul.ui.theme.Mint400
import com.sieralabs.haul.ui.theme.Sky400
import com.sieralabs.haul.ui.theme.TextMuted
import com.sieralabs.haul.ui.theme.TextPrimary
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
    onOpenDemo: () -> Unit,
) {
    var selected by remember { mutableStateOf(setOf<String>()) }
    LaunchedEffect(state.inventory?.accounts, state.activeAddress, state.network) {
        val valid = state.inventory?.accounts?.filter { !it.excluded && it.state != "frozen" }?.map { it.tokenAccount }?.toSet() ?: emptySet()
        selected = selected.intersect(valid)
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { Spacer(modifier = Modifier.height(4.dp)) }
        item {
            InboxHero(
                state = state,
                onConnect = onConnect,
                onDisconnect = onDisconnect,
                onNetworkChange = onNetworkChange,
                onRefresh = onRefresh,
                onOpenDemo = onOpenDemo,
            )
        }
        state.error?.let { item { ErrorCard(it) } }
        state.message?.let { item { GlowBadge(it, Mint400) } }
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
                    colors = ButtonDefaults.buttonColors(containerColor = Mint400, contentColor = Color(0xFF03110C)),
                ) { Text(if (selected.isEmpty()) "Select accounts" else "Review ${selected.size} selected", fontWeight = FontWeight.Bold) }
                OutlinedButton(onClick = onRefresh, enabled = !state.isInventoryLoading && state.activeAddress != null) {
                    if (state.isInventoryLoading) CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    else Text("Refresh")
                }
            }
        }
        if (state.isInventoryLoading && state.inventory == null) {
            item { LoadingRow("Reading token accounts, prices, evidence, and rent…") }
        }
        when {
            state.activeAddress == null -> item {
                EmptyState(
                    "Connect or watch a wallet",
                    "Haul prices inbound tokens, separates market mark from exact quoted proceeds, and shows the exact SOL locked in token-account rent.",
                )
            }
            state.inventory?.accounts?.isEmpty() == true -> item {
                EmptyState("No new arrivals — your wallet is clean", "There are no token accounts in this inventory snapshot. New inbound tokens will appear here with evidence and rent.")
            }
            else -> {
                items(state.inventory?.accounts.orEmpty(), key = { it.tokenAccount }) { token ->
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
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 22.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DataAttribution()
                Text(
                    if (state.network == "devnet") "Devnet • prices are reference only" else "Mainnet • live market data",
                    color = if (state.network == "devnet") Sky400 else TextMuted,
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
    onRefresh: () -> Unit,
    onOpenDemo: () -> Unit,
) {
    PremiumCard {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                ScreenEyebrow("Seeker inbox")
                Text("Haul", style = MaterialTheme.typography.displaySmall, color = TextPrimary, fontWeight = FontWeight.ExtraBold)
            }
            FilterChip(
                selected = state.network == "devnet",
                onClick = { onNetworkChange(if (state.network == "devnet") "mainnet" else "devnet") },
                label = { Text(if (state.network == "devnet") "Devnet" else "Mainnet") },
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = Color.White.copy(alpha = 0.04f),
                    labelColor = TextSecondary,
                    selectedContainerColor = Sky400.copy(alpha = 0.16f),
                    selectedLabelColor = Sky400,
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = state.network == "devnet",
                    borderColor = Color.White.copy(alpha = 0.10f),
                    selectedBorderColor = Sky400.copy(alpha = 0.45f),
                ),
            )
        }
        val active = state.activeAddress
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(if (active == null) "Wallet inventory" else "Reclaimable rent", color = TextMuted, style = MaterialTheme.typography.labelSmall)
            Text(
                if (active == null) "Ready to recover" else "${formatSol(state.inventory?.reclaimableLamports ?: 0)} SOL",
                style = MaterialTheme.typography.displaySmall,
                color = Gold400,
                fontWeight = FontWeight.ExtraBold,
            )
            if (active == null) {
                Text(
                    "Connect your Seeker wallet or inspect a live public wallet with real market data.",
                    color = TextSecondary,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            MetricTile("Market mark", if (active == null) "—" else formatUsd(state.inventory?.totalMarketMarkUsd), accent = Mint400)
            MetricTile("Priced", if (active == null) "—" else "${state.inventory?.pricedTokens ?: 0}", accent = Sky400)
            MetricTile("SOL balance", if (active == null) "—" else formatSol(state.inventory?.solBalanceLamports ?: 0), accent = TextPrimary)
        }
        if (active == null) {
            Button(
                onClick = onConnect,
                enabled = !state.isWalletLoading,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Mint400, contentColor = Color(0xFF03110C)),
            ) {
                Text(if (state.isWalletLoading) "Opening wallet…" else "Connect Seeker wallet", fontWeight = FontWeight.ExtraBold)
            }
            OutlinedButton(
                onClick = onOpenDemo,
                enabled = !state.isWalletLoading,
                modifier = Modifier.fillMaxWidth().height(48.dp),
            ) {
                Text("Explore live mainnet demo", fontWeight = FontWeight.Bold)
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(if (state.watchOnly) Sky400.copy(alpha = 0.14f) else Mint400.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) { Text(if (state.watchOnly) "WA" else "SC", color = if (state.watchOnly) Sky400 else Mint400, fontWeight = FontWeight.Bold) }
                Column(modifier = Modifier.weight(1f)) {
                    Text(if (state.watchOnly) "Watch-only wallet" else if (state.isSessionVerified) "Verified wallet" else "Connected wallet", color = TextMuted, style = MaterialTheme.typography.labelSmall)
                    Text(shortAddress(active), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                if (!state.watchOnly) {
                    if (!state.isSessionVerified) TextButton(onClick = onConnect, enabled = !state.isWalletLoading) { Text("Verify") }
                    TextButton(onClick = onDisconnect) { Text("Disconnect") }
                } else TextButton(onClick = onRefresh) { Text("Refresh") }
            }
            if (state.watchOnly) {
                GlowBadge("Read-only • signing disabled", Sky400)
            } else if (!state.isSessionVerified) {
                GlowBadge("Wallet needs verification before transactions", Gold400)
            }
        }
        if (state.inventory?.priceReferenceOnly == true) {
            Text("Devnet inventory with mainnet prices shown as reference data.", color = Sky400, style = MaterialTheme.typography.labelSmall)
        }
    }
}

private fun routeAllowsAction(token: TokenAccountDto): Boolean =
    token.jupiterRoute.available || token.jupiterRoute.status == "not_queried"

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
    val hasBalance = token.balanceRaw != "0"
    val sellEnabled = !watchOnly && !actionLoading && hasBalance && network == "mainnet" && token.isAssociatedTokenAccount && routeAllowsAction(token)
    val burnEligible = !token.excluded && token.state == "initialized"
    val burnEnabled = !watchOnly && !actionLoading && burnEligible
    PremiumCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Checkbox(
                checked = selected,
                onCheckedChange = onSelectedChange,
                enabled = burnEnabled,
                colors = CheckboxDefaults.colors(checkedColor = Mint400, uncheckedColor = TextMuted),
                modifier = Modifier.semantics { contentDescription = "Select ${token.symbol ?: token.mint} for cleanup" },
            )
            TokenAvatar(token.name, token.symbol, token.logoUrl)
            Column(modifier = Modifier.weight(1f)) {
                Text(token.symbol ?: token.name ?: shortAddress(token.mint), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(shortAddress(token.mint), color = TextMuted, style = MaterialTheme.typography.labelSmall)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("${"%.6f".format(token.balanceUi).trimEnd('0').trimEnd('.')} ${token.symbol ?: ""}".trim(), color = Mint400, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(formatUsd(token.marketMarkUsd), color = TextSecondary, style = MaterialTheme.typography.bodySmall)
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(Color.White.copy(alpha = 0.035f))
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            MetricTile("Rent", "${formatSol(token.lamports)} SOL", accent = Gold400)
            MetricTile("Reserve", formatUsd(token.reserveUsd), accent = Sky400)
            MetricTile("GT", token.gtScore?.let { "%.0f".format(it) } ?: "—")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            GlowBadge(if (token.honeypot == true) "Honeypot risk" else "No honeypot flag", if (token.honeypot == true) Coral400 else Mint400)
            GlowBadge(if (token.pinned) "Pinned" else token.programKind, if (token.pinned) Gold400 else Sky400)
        }
        token.exclusionReason?.let {
            Text("Protected: $it", color = Gold400, style = MaterialTheme.typography.bodySmall)
        }
        if (hasBalance && !token.isAssociatedTokenAccount) {
            Text("Non-associated token account: Sell is disabled so Jupiter cannot spend the wrong holding.", color = Coral400, style = MaterialTheme.typography.bodySmall)
        } else if (hasBalance && network == "mainnet" && token.jupiterRoute.status == "not_queried") {
            Text("Quote deferred; Sell will request a fresh exact-size Jupiter quote.", color = Sky400, style = MaterialTheme.typography.bodySmall)
        } else if (hasBalance && network == "mainnet" && !token.jupiterRoute.available) {
            Text(
                if (burnEligible) {
                    "Jupiter route unavailable for this exact size. Sell is unavailable, but Burn + Reclaim remains available after explicit destructive review."
                } else {
                    "Jupiter route unavailable for this exact size. Sell is unavailable; Burn + Reclaim is not available for this protected or ineligible account."
                },
                color = Coral400,
                style = MaterialTheme.typography.bodySmall,
            )
        } else if (hasBalance && network != "mainnet") {
            Text("Devnet token. Jupiter sell is mainnet-only; empty-account cleanup remains testable.", color = Sky400, style = MaterialTheme.typography.bodySmall)
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onKeep, enabled = !actionLoading && !watchOnly, modifier = Modifier.weight(1f)) {
                Text(if (token.pinned) "Unpin" else "Keep")
            }
            OutlinedButton(onClick = onSell, enabled = sellEnabled, modifier = Modifier.weight(1f)) { Text("Sell") }
            Button(
                onClick = onReview,
                enabled = burnEnabled,
                colors = ButtonDefaults.buttonColors(containerColor = Coral400, contentColor = Color(0xFF1B0505)),
                modifier = Modifier.weight(1.2f),
            ) { Text(if (!hasBalance) "Reclaim" else "Burn + reclaim", fontWeight = FontWeight.Bold) }
        }
    }
}
