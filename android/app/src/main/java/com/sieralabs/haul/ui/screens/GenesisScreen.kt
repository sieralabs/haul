package com.sieralabs.haul.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sieralabs.haul.HaulUiState
import com.sieralabs.haul.ui.components.EmptyState
import com.sieralabs.haul.ui.components.ErrorCard
import com.sieralabs.haul.ui.components.LoadingRow
import com.sieralabs.haul.ui.components.PremiumCard
import com.sieralabs.haul.ui.components.shortAddress
import com.sieralabs.haul.ui.theme.Gold400
import com.sieralabs.haul.ui.theme.Mint400
import com.sieralabs.haul.ui.theme.TextMuted
import com.sieralabs.haul.ui.theme.TextSecondary

@Composable
fun GenesisScreen(state: HaulUiState, onLoad: () -> Unit) {
    LaunchedEffect(state.activeAddress) { if (state.activeAddress != null) onLoad() }
    LazyColumn(modifier = Modifier.fillMaxSize().padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Text("SGT verification", style = MaterialTheme.typography.headlineMedium, color = Mint400, fontWeight = FontWeight.Bold)
            Text("Verify Seeker Genesis Token ownership and protect those assets from cleanup actions.", color = TextSecondary)
        }
        state.error?.let { item { ErrorCard(it) } }
        if (state.isActionLoading) item { LoadingRow("Verifying SGT extensions…") }
        val genesis = state.genesis
        when {
            state.activeAddress == null -> item { EmptyState("No wallet selected", "Connect a Seeker wallet or paste an address in watch mode to verify Genesis ownership.") }
            genesis == null -> item {
                EmptyState("Verification not loaded", "Check Token-2022 group membership and metadata pointers for this wallet.")
                Button(onClick = onLoad) { Text("Verify SGT ownership") }
            }
            genesis.drops.isEmpty() -> item { EmptyState("No verified Genesis drop", "This wallet does not currently hold a verified Seeker Genesis Token.") }
            else -> items(genesis.drops, key = { it.id }) { drop ->
                PremiumCard {
                    Row(horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(drop.title, style = MaterialTheme.typography.titleLarge, color = Gold400)
                        Text(if (drop.verified) "VERIFIED" else "UNVERIFIED", color = if (drop.verified) Mint400 else MaterialTheme.colorScheme.error)
                    }
                    Text(drop.issuer, color = TextSecondary)
                    Text(shortAddress(drop.mint), color = TextMuted, style = MaterialTheme.typography.labelSmall)
                    Text(genesis.verificationMethod, color = TextSecondary, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        item { Text("Genesis verification reads mainnet Token-2022 extensions directly.", color = TextMuted, style = MaterialTheme.typography.labelSmall) }
    }
}
