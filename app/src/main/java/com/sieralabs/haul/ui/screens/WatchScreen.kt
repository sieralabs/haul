package com.sieralabs.haul.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sieralabs.haul.HaulUiState
import com.sieralabs.haul.domain.HaulSafetyRules
import com.sieralabs.haul.ui.components.DataAttribution
import com.sieralabs.haul.ui.components.GlowBadge
import com.sieralabs.haul.ui.components.PremiumCard
import com.sieralabs.haul.ui.components.ScreenEyebrow
import com.sieralabs.haul.ui.components.ScreenTitle
import com.sieralabs.haul.ui.components.formatSol
import com.sieralabs.haul.ui.components.shortAddress
import com.sieralabs.haul.ui.theme.CoralCrimson
import com.sieralabs.haul.ui.theme.HaulMonoStyles
import com.sieralabs.haul.ui.theme.MetallicBorder
import com.sieralabs.haul.ui.theme.MetallicBorderBright
import com.sieralabs.haul.ui.theme.SolanaEmerald
import com.sieralabs.haul.ui.theme.SolanaEmeraldOn
import com.sieralabs.haul.ui.theme.TextMuted
import com.sieralabs.haul.ui.theme.TextPrimary
import com.sieralabs.haul.ui.theme.TextSecondary
import com.sieralabs.haul.ui.theme.TitaniumSky
import com.sieralabs.haul.ui.theme.WarmAmber
import com.sieralabs.haul.work.ArrivalNotificationHelper

@Composable
fun WatchScreen(
    state: HaulUiState,
    onWatch: (String?) -> Unit,
    onOpenDemo: () -> Unit,
    onNavigateToInbox: () -> Unit = {},
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val haptic = LocalHapticFeedback.current
    var input by remember(state.watchAddress) { mutableStateOf(state.watchAddress.orEmpty()) }
    var notificationStatus by remember { mutableStateOf<String?>(null) }

    val valid = HaulSafetyRules.isValidSolanaAddress(input)
    val walletConnected = state.connectedAddress != null

    fun triggerLiveArrivalPreview() {
        val sampleToken = state.inventory?.accounts?.firstOrNull()
        val targetOwner = state.activeAddress ?: HaulSafetyRules.MAINNET_DEMO_WALLET
        val targetAccount = sampleToken?.tokenAccount ?: "preview"
        val symbol = sampleToken?.symbol ?: "Token"
        val rentSol = sampleToken?.let { "${formatSol(it.lamports)} SOL" } ?: "0.002039 SOL"

        val posted = ArrivalNotificationHelper.showArrivalNotification(
            context = context,
            tokenAccount = targetAccount,
            count = 1,
            owner = targetOwner,
            network = state.network,
            titleOverride = if (sampleToken == null) "Haul Arrival Alerts" else "New Seeker Arrival • $symbol",
            bodyOverride = if (sampleToken == null) {
                "Load a wallet inventory to preview Keep, Sell, and Burn + Reclaim action links. Data by CoinGecko API."
            } else {
                "Locked rent $rentSol • Tap Keep, Sell, or Burn + Reclaim. Data by CoinGecko API."
            },
            includeActions = sampleToken != null,
        )
        notificationStatus = if (posted && sampleToken != null) {
            "Live arrival notification sent — pull down your notification shade to test Keep / Sell / Burn + Reclaim deep-links."
        } else if (posted) {
            "Read-only notification preview sent. Load an inventory first to enable action deep-links."
        } else {
            "Enable notifications for Haul in Android settings to preview arrival alerts."
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            triggerLiveArrivalPreview()
        } else {
            notificationStatus = "Notification permission denied. Grant permission to test live arrival alerts."
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("watch_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            ScreenEyebrow("Read-Only Inspector", color = TitaniumSky)
            Spacer(modifier = Modifier.height(4.dp))
            ScreenTitle(
                title = "Watch Any Address",
                subtitle = "Inspect live Solana inventory, CoinGecko evidence, reclaimable rent, SGT verification, and SKR yield without connecting a wallet.",
            )
        }

        item {
            PremiumCard(elevated = true) {
                GlowBadge(
                    label = "Read-Only • Signing Disabled",
                    color = TitaniumSky,
                    icon = Icons.Filled.Lock,
                )

                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it.trim() },
                    label = { Text("Solana public address (Base58)") },
                    textStyle = HaulMonoStyles.Body.copy(color = TextPrimary),
                    supportingText = {
                        Text(
                            if (input.isEmpty() || valid) {
                                "Public address only — Haul never requests a seed phrase or private key."
                            } else {
                                "Enter a valid 32–64 character Base58 Solana address."
                            },
                            color = if (input.isNotEmpty() && !valid) CoralCrimson else TextMuted,
                        )
                    },
                    isError = input.isNotEmpty() && !valid,
                    singleLine = true,
                    trailingIcon = {
                        Row {
                            if (input.isNotEmpty()) {
                                IconButton(
                                    onClick = { input = "" },
                                    modifier = Modifier.size(48.dp),
                                ) {
                                    Icon(Icons.Filled.Clear, contentDescription = "Clear address", tint = TextMuted)
                                }
                            } else {
                                IconButton(
                                    onClick = {
                                        clipboard.getText()?.text?.trim()?.let { pasted ->
                                            if (pasted.isNotEmpty()) input = pasted
                                        }
                                    },
                                    modifier = Modifier.size(48.dp).testTag("paste_address_button"),
                                ) {
                                    Icon(Icons.Filled.ContentPaste, contentDescription = "Paste address", tint = TitaniumSky)
                                }
                            }
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = SolanaEmerald,
                        unfocusedBorderColor = MetallicBorder,
                        errorBorderColor = CoralCrimson,
                        focusedLabelColor = SolanaEmerald,
                        unfocusedLabelColor = TextSecondary,
                        cursorColor = SolanaEmerald,
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("watch_address_input"),
                )

                Button(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onWatch(input)
                        onNavigateToInbox()
                    },
                    enabled = valid && !walletConnected,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("watch_submit_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SolanaEmerald,
                        contentColor = SolanaEmeraldOn,
                    ),
                ) {
                    Icon(Icons.Filled.Visibility, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Inspect Address in Inbox", fontWeight = FontWeight.Bold)
                }

                if (walletConnected) {
                    Text(
                        "A Seeker wallet is currently connected. Disconnect it in Inbox before switching to read-only watch mode.",
                        color = WarmAmber,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }

                OutlinedButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        input = HaulSafetyRules.MAINNET_DEMO_WALLET
                        onOpenDemo()
                        onNavigateToInbox()
                    },
                    enabled = !walletConnected,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("watch_demo_button"),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MetallicBorderBright),
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = WarmAmber, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Open Live Mainnet Demo Wallet", color = TextPrimary, fontWeight = FontWeight.SemiBold)
                }

                Text(
                    "Uses a live public mainnet wallet for instant read-only judging. All signing and mutations remain locked.",
                    color = TextMuted,
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        }

        state.watchAddress?.let { activeWatch ->
            item {
                PremiumCard(accentBorder = WarmAmber) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("CURRENTLY WATCHING", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                            Text(shortAddress(activeWatch), style = HaulMonoStyles.Title, color = WarmAmber)
                        }
                        GlowBadge("Active", WarmAmber)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(
                            onClick = onNavigateToInbox,
                            modifier = Modifier.weight(1f).height(48.dp),
                            shape = RoundedCornerShape(13.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = SolanaEmerald, contentColor = SolanaEmeraldOn),
                        ) { Text("View Inbox", fontWeight = FontWeight.Bold) }
                        OutlinedButton(
                            onClick = {
                                input = ""
                                onWatch(null)
                            },
                            modifier = Modifier.weight(1f).height(48.dp).testTag("clear_watch_button"),
                            shape = RoundedCornerShape(13.dp),
                            border = BorderStroke(1.dp, MetallicBorder),
                        ) { Text("Clear Watch", color = TextPrimary) }
                    }
                }
            }
        }

        // Live Arrival Notification Preview for 3-Minute Hackathon Demo
        item {
            PremiumCard(accentBorder = SolanaEmerald.copy(alpha = 0.45f)) {
                ScreenEyebrow("Seeker Inbox Alerts", color = SolanaEmerald)
                Text(
                    "Preview Arrival Notification",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    "WorkManager polls every 15 minutes in the background. Trigger a live Android arrival notification right now to test the Keep, Sell, and Burn + Reclaim deep-link actions.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
                OutlinedButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        if (ArrivalNotificationHelper.hasNotificationPermission(context)) {
                            triggerLiveArrivalPreview()
                        } else if (Build.VERSION.SDK_INT >= 33) {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            triggerLiveArrivalPreview()
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("preview_arrival_notification_button"),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, SolanaEmerald.copy(alpha = 0.55f)),
                ) {
                    Icon(Icons.Filled.NotificationsActive, contentDescription = null, tint = SolanaEmerald, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Send Live Arrival Notification", color = SolanaEmerald, fontWeight = FontWeight.Bold)
                }
                notificationStatus?.let { msg ->
                    Text(msg, style = MaterialTheme.typography.bodySmall, color = WarmAmber)
                }
                DataAttribution()
            }
        }
    }
}
