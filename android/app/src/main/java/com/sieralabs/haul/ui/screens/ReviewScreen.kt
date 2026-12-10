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
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sieralabs.haul.HaulUiState
import com.sieralabs.haul.ui.components.EmptyState
import com.sieralabs.haul.ui.components.ErrorCard
import com.sieralabs.haul.ui.components.LoadingRow
import com.sieralabs.haul.ui.components.MetricTile
import com.sieralabs.haul.ui.components.PremiumCard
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
fun ReviewScreen(
    state: HaulUiState,
    tokenAccount: String,
    action: String,
    onSignBurn: () -> Unit,
    onSignSell: () -> Unit,
    canConfirmKeep: Boolean,
    onKeep: (String, Boolean) -> Unit,
    onBack: () -> Unit,
    onReceipt: (String) -> Unit,
    onConnect: () -> Unit,
) {
    var deliveredReceiptKey by rememberSaveable(tokenAccount, action) { mutableStateOf<String?>(null) }
    var burnAcknowledged by rememberSaveable(tokenAccount, action, state.burnPlan?.expiresAt) { mutableStateOf(false) }
    val receipt = state.receipt
    val receiptBelongsToReview = receipt != null && receipt.signature == state.receiptReviewSignature && when (action) {
        "burn" -> receipt.action == "burn-close"
        "sell" -> receipt.action == "sell"
        else -> false
    }
    LaunchedEffect(receipt?.signature, tokenAccount, action, state.receiptReviewSignature) {
        if (receipt != null && receiptBelongsToReview) {
            val key = "$tokenAccount:$action:${receipt.signature}"
            if (deliveredReceiptKey != key) {
                deliveredReceiptKey = key
                onReceipt(receipt.signature)
            }
        }
    }
    val keepToken = if (action == "keep") state.inventory?.accounts?.firstOrNull { it.tokenAccount == tokenAccount } else null
    LazyColumn(modifier = Modifier.fillMaxSize().padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Text("Review before signing", style = MaterialTheme.typography.headlineMedium, color = Mint400, fontWeight = FontWeight.Bold)
            Text("No value moves until the wallet prompt is approved.", color = TextSecondary)
        }
        state.error?.let { item { ErrorCard(it) } }
        if (state.isActionLoading) item { LoadingRow("Preparing or submitting the transaction…") }
        state.burnPlan?.let { plan ->
            item {
                PremiumCard {
                    Text("Burn + Reclaim review", style = MaterialTheme.typography.titleLarge)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        MetricTile("Gross rent", "${formatSol(plan.grossReclaimLamports)} SOL", accent = Gold400)
                        MetricTile("Network fee", "${formatSol(plan.estimatedNetworkFeeLamports)} SOL", accent = Coral400)
                        MetricTile("Expected net", "${formatSol(plan.expectedNetLamports)} SOL", accent = Mint400)
                    }
                    Text("Simulation: ${if (plan.simulation.success) "passed" else plan.simulation.error ?: "failed"}", color = if (plan.simulation.success) Mint400 else Coral400)
                    Text("Blockhash valid through height ${plan.lastValidBlockHeight}. Plan expires ${plan.expiresAt}.", color = TextMuted, style = MaterialTheme.typography.labelSmall)
                    val includesBurn = plan.items.any { it.action != "close" }
                    if (includesBurn) {
                        Text("Destructive action: nonzero token balances will be permanently burned before their empty accounts are closed. This cannot be undone.", color = Coral400, style = MaterialTheme.typography.bodySmall)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = burnAcknowledged,
                                onCheckedChange = { burnAcknowledged = it },
                                modifier = Modifier.semantics { contentDescription = "Acknowledge permanent token burn" },
                            )
                            Text("I understand the nonzero token balances will be permanently destroyed.", color = TextSecondary, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
            items(plan.items, key = { it.tokenAccount }) { item ->
                PremiumCard {
                    Text(if (item.action == "close") "Close empty account" else "Checked burn then close", style = MaterialTheme.typography.titleMedium)
                    Text(shortAddress(item.tokenAccount), color = TextSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                        MetricTile("Balance", item.balanceRaw)
                        MetricTile("Rent", "${formatSol(item.rentLamports)} SOL", accent = Gold400)
                    }
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = onBack, modifier = Modifier.weight(1f)) { Text("Back") }
                    Button(
                        onClick = onSignBurn,
                        enabled = !state.isActionLoading && plan.simulation.success && (plan.items.none { it.action != "close" } || burnAcknowledged),
                        modifier = Modifier.weight(1.4f).semantics { contentDescription = "Sign burn and close cleanup transaction" },
                    ) { Text("Approve and sign") }
                }
            }
        }
        state.sellPreparation?.let { preparation ->
            item {
                PremiumCard {
                    Text("Sell review", style = MaterialTheme.typography.titleLarge)
                    Text("Jupiter exact-size quote", color = TextSecondary)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        MetricTile("Input", preparation.quote.inAmountRaw)
                        MetricTile("Quoted", "${formatSol(preparation.quote.outAmountRaw.toLongOrNull() ?: 0)} SOL", accent = Sky400)
                        MetricTile("Minimum", "${formatSol(preparation.quote.minimumReceivedRaw.toLongOrNull() ?: 0)} SOL", accent = Mint400)
                    }
                    preparation.quote.priceImpactPct?.let { Text("Price impact: ${"%.4f".format(it)}%", color = if (it > 3) Coral400 else Gold400) }
                    Text("The quote was fresh when this transaction was built. Confirm the wallet prompt only if the amounts still match.", color = TextSecondary)
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = onBack, modifier = Modifier.weight(1f)) { Text("Back") }
                    Button(onClick = onSignSell, enabled = !state.isActionLoading, modifier = Modifier.weight(1.4f)) { Text("Approve and sign") }
                }
            }
        }
        if (state.burnPlan == null && state.sellPreparation == null && keepToken != null && !state.isActionLoading) {
            item {
                PremiumCard {
                    Text("Keep this holding?", style = MaterialTheme.typography.titleLarge)
                    Text(keepToken.symbol ?: keepToken.name ?: shortAddress(keepToken.mint), color = TextSecondary)
                    Text("Pinning marks this mint as intentionally kept and excludes it from cleanup suggestions. Confirm only if you meant to keep it.", color = TextSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(onClick = onBack, modifier = Modifier.weight(1f)) { Text("Back") }
                        if (state.connectedAddress == null || !state.isSessionVerified) {
                            Button(onClick = onConnect, modifier = Modifier.weight(1.4f)) {
                                Text(if (state.connectedAddress == null) "Connect wallet" else "Verify wallet")
                            }
                        } else {
                            Button(
                                onClick = {
                                    onKeep(keepToken.mint, true)
                                    onBack()
                                },
                                enabled = !keepToken.pinned && canConfirmKeep,
                                modifier = Modifier.weight(1.4f),
                            ) { Text(if (keepToken.pinned) "Already kept" else "Pin this holding") }
                        }
                    }
                }
            }
        }
        if (state.burnPlan == null && state.sellPreparation == null && keepToken == null && !state.isActionLoading) {
            item { EmptyState("Nothing is ready to sign", "Choose Keep, Sell, or Burn + Reclaim from the inbox. Haul will show exact fees and amounts here first.") }
            if (state.connectedAddress == null || !state.isSessionVerified) {
                item {
                    Button(onClick = onConnect, modifier = Modifier.fillMaxWidth()) {
                        Text(if (state.connectedAddress == null) "Connect wallet to continue" else "Verify wallet to continue")
                    }
                }
            }
        }
        item { Text("Data by CoinGecko API", color = TextMuted, style = MaterialTheme.typography.labelSmall) }
    }
}
