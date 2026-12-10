package com.sieralabs.haul.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sieralabs.haul.HaulUiState
import com.sieralabs.haul.ui.components.PremiumCard
import com.sieralabs.haul.ui.components.shortAddress
import com.sieralabs.haul.ui.theme.Gold400
import com.sieralabs.haul.ui.theme.Mint400
import com.sieralabs.haul.ui.theme.TextMuted
import com.sieralabs.haul.ui.theme.TextSecondary

@Composable
fun WatchScreen(state: HaulUiState, onWatch: (String?) -> Unit, onOpenDemo: () -> Unit) {
    var input by remember { mutableStateOf(state.watchAddress.orEmpty()) }
    val valid = input.matches(Regex("^[1-9A-HJ-NP-Za-km-z]{32,64}$"))
    LazyColumn(modifier = Modifier.fillMaxSize().padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Text("Watch any wallet", style = MaterialTheme.typography.headlineMedium, color = Mint400, fontWeight = FontWeight.Bold)
            Text("Read-only inventory, prices, rent, Genesis, and SKR. Signing is unavailable until a wallet connects.", color = TextSecondary)
        }
        item {
            PremiumCard {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it.trim() },
                    label = { Text("Solana address") },
                    supportingText = { Text(if (input.isEmpty() || valid) "Paste a public address; no seed phrase is ever requested." else "Enter a valid base58 Solana address") },
                    isError = input.isNotEmpty() && !valid,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Button(onClick = { onWatch(input) }, enabled = valid && state.connectedAddress == null, modifier = Modifier.fillMaxWidth()) { Text("Watch address") }
                if (state.connectedAddress != null) Text("Disconnect the connected wallet before watch mode can become active.", color = TextMuted, style = MaterialTheme.typography.labelSmall)
                OutlinedButton(
                    onClick = {
                        input = "D2ehKLUQApN8ZxcANjwuTJC7bk7BMJn2voofXy17tCrs"
                        onOpenDemo()
                    },
                    enabled = state.connectedAddress == null,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Open mainnet demo wallet") }
                Text(
                    if (state.connectedAddress == null) "The demo shortcut uses a real public mainnet wallet; it is read-only and never signs." else "Disconnect the connected wallet before opening the read-only demo wallet.",
                    color = TextMuted,
                    style = MaterialTheme.typography.labelSmall,
                )
                state.watchAddress?.let {
                    Text("Watching ${shortAddress(it)}", color = Gold400)
                    OutlinedButton(onClick = { input = ""; onWatch(null) }, modifier = Modifier.fillMaxWidth()) { Text("Clear watch mode") }
                }
                Text("Watch mode is read-only. The Android wallet signs locally only after explicit connection.", color = TextMuted, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
