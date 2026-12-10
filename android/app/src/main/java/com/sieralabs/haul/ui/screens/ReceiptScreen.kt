package com.sieralabs.haul.ui.screens

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sieralabs.haul.HaulUiState
import com.sieralabs.haul.ui.components.EmptyState
import com.sieralabs.haul.ui.components.MetricTile
import com.sieralabs.haul.ui.components.PremiumCard
import com.sieralabs.haul.ui.components.formatSol
import com.sieralabs.haul.ui.components.shortAddress
import com.sieralabs.haul.ui.theme.Gold400
import com.sieralabs.haul.ui.theme.Mint400
import com.sieralabs.haul.ui.theme.TextMuted
import com.sieralabs.haul.ui.theme.TextSecondary

@Composable
fun ReceiptScreen(state: HaulUiState, onDone: () -> Unit) {
    val context = LocalContext.current
    val receipt = state.receipt
    LazyColumn(modifier = Modifier.fillMaxSize().padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        if (receipt == null) {
            item { EmptyState("No receipt yet", "Confirmed cleanups produce a verifiable receipt here.") }
        } else {
            item {
                PremiumCard {
                    Text("You got back", style = MaterialTheme.typography.titleMedium, color = TextSecondary)
                    Text(
                        receipt.confirmedNetSol?.let { "%.6f SOL".format(it) } ?: "Pending confirmation",
                        style = MaterialTheme.typography.displaySmall,
                        color = Mint400,
                        fontWeight = FontWeight.Bold,
                    )
                    Text("Status: ${receipt.status}", color = if (receipt.status == "confirmed") Mint400 else Gold400)
                    Text(shortAddress(receipt.signature), color = TextMuted, style = MaterialTheme.typography.labelSmall)
                }
            }
            item {
                PremiumCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        MetricTile("Fee", receipt.feeLamports?.let { "${formatSol(it)} SOL" } ?: "—")
                        MetricTile(if (receipt.status == "confirmed") "Closed (verified)" else "Closed (reported)", "${receipt.accountsClosed.size}", accent = Gold400)
                        MetricTile("Retained (reported)", "${receipt.retainedHoldings.size}")
                    }
                    Text("Transaction", color = TextSecondary, style = MaterialTheme.typography.labelSmall)
                    Text(receipt.explorerUrl, color = Mint400, style = MaterialTheme.typography.bodySmall)
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = onDone, modifier = Modifier.weight(1f)) { Text("Back to inbox") }
                    Button(
                        onClick = {
                            val amount = receipt.confirmedNetSol?.let { "%.6f SOL returned".format(it) } ?: "confirmation is still pending"
                            val text = "Haul cleanup receipt: $amount. Tx ${receipt.signature}. ${receipt.explorerUrl}\nData by CoinGecko API"
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, text)
                            }
                            context.startActivity(Intent.createChooser(intent, "Share cleanup receipt"))
                        },
                        modifier = Modifier.weight(1f),
                    ) { Text("Share receipt") }
                }
            }
        }
    }
}
