package com.sieralabs.haul.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sieralabs.haul.HaulUiState
import com.sieralabs.haul.R
import com.sieralabs.haul.ui.components.EmptyState
import com.sieralabs.haul.ui.components.ErrorCard
import com.sieralabs.haul.ui.components.GlowBadge
import com.sieralabs.haul.ui.components.PremiumCard
import com.sieralabs.haul.ui.components.ScreenEyebrow
import com.sieralabs.haul.ui.components.ShimmerTokenCardSkeleton
import com.sieralabs.haul.ui.components.shortAddress
import com.sieralabs.haul.ui.theme.CoralCrimson
import com.sieralabs.haul.ui.theme.HaulMonoStyles
import com.sieralabs.haul.ui.theme.MetallicBorder
import com.sieralabs.haul.ui.theme.MetallicBorderSubtle
import com.sieralabs.haul.ui.theme.ObsidianCarbon
import com.sieralabs.haul.ui.theme.SolanaEmerald
import com.sieralabs.haul.ui.theme.SolanaEmeraldOn
import com.sieralabs.haul.ui.theme.TextMuted
import com.sieralabs.haul.ui.theme.TextPrimary
import com.sieralabs.haul.ui.theme.TextSecondary
import com.sieralabs.haul.ui.theme.TitaniumSky
import com.sieralabs.haul.ui.theme.WarmAmber

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GenesisScreen(
    state: HaulUiState,
    onLoad: () -> Unit,
    onOpenWatch: () -> Unit = {},
) {
    val haptic = LocalHapticFeedback.current
    LaunchedEffect(state.activeAddress) {
        if (state.activeAddress != null) onLoad()
    }

    val genesis = state.genesis
    val verifiedDrops = genesis?.drops?.filter { it.verified }.orEmpty()
    val unverifiedDrops = genesis?.drops?.filterNot { it.verified }.orEmpty()

    PullToRefreshBox(
        isRefreshing = state.isActionLoading && genesis != null,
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
                .testTag("genesis_screen"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
        // Verified Hardware Medallion Header
        item {
            PremiumCard(
                elevated = true,
                accentBorder = if (genesis?.verified == true) SolanaEmerald else WarmAmber,
                modifier = Modifier.testTag("genesis_medallion_header"),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(84.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(ObsidianCarbon)
                            .border(
                                1.5.dp,
                                if (genesis?.verified == true) SolanaEmerald.copy(alpha = 0.55f) else WarmAmber.copy(alpha = 0.45f),
                                RoundedCornerShape(20.dp),
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_genesis_medallion_1796984527001),
                            contentDescription = "Seeker Genesis Token hardware medallion",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        ScreenEyebrow("Seeker Genesis Lane", color = WarmAmber)
                        Text(
                            "Verified Hardware",
                            style = MaterialTheme.typography.headlineSmall,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            "Cryptographic Token-2022 group & member verification isolated from generic wallet spam.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                    }
                }

                HorizontalDivider(color = MetallicBorderSubtle)

                // SIWS & Hardware Status Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    when {
                        state.watchOnly -> GlowBadge("Watch Mode • Read-Only", TitaniumSky, Icons.Filled.Visibility)
                        state.connectedAddress != null && state.isSessionVerified -> GlowBadge("SIWS Verified", SolanaEmerald, Icons.Filled.VerifiedUser)
                        state.connectedAddress != null -> GlowBadge("SIWS Unverified", WarmAmber, Icons.Filled.Security)
                        else -> GlowBadge("No Wallet Active", TextMuted)
                    }
                    if (genesis != null) {
                        GlowBadge(
                            label = if (genesis.verified) "SGT VERIFIED" else "NO SGT FOUND",
                            color = if (genesis.verified) SolanaEmerald else TextMuted,
                            icon = if (genesis.verified) Icons.Filled.Verified else Icons.Filled.Shield,
                        )
                    }
                }

                if (state.activeAddress != null) {
                    OutlinedButton(
                        onClick = onLoad,
                        enabled = !state.isActionLoading,
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("genesis_refresh_button"),
                        shape = RoundedCornerShape(13.dp),
                        border = BorderStroke(1.dp, MetallicBorder),
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = null, tint = SolanaEmerald, modifier = Modifier.size(17.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Re-Verify SGT Extensions", color = TextPrimary, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        state.error?.let { err ->
            item { ErrorCard(message = err, onRetry = if (state.activeAddress != null) onLoad else null) }
        }

        if (state.isActionLoading && genesis == null) {
            items(2) { ShimmerTokenCardSkeleton() }
        } else {
            when {
                state.activeAddress == null -> item {
                    EmptyState(
                        title = "No Wallet Selected",
                        body = "Connect your Seeker wallet or inspect any public Solana address in Watch Mode to verify Seeker Genesis Token ownership.",
                        icon = Icons.Filled.VerifiedUser,
                        accent = WarmAmber,
                        actionLabel = "Watch Any Address",
                        onAction = onOpenWatch,
                    )
                }
                genesis == null -> item {
                    EmptyState(
                        title = "Verification Ready",
                        body = "Read mainnet Token-2022 group membership and metadata pointers for this wallet.",
                        icon = Icons.Filled.Security,
                        accent = SolanaEmerald,
                        actionLabel = "Verify SGT Ownership",
                        onAction = onLoad,
                    )
                }
                else -> {
                    // Verified SGT Hardware Tokens
                    if (genesis.tokens.isNotEmpty()) {
                        item {
                            Text(
                                "VERIFIED SEEKER GENESIS TOKENS (${genesis.tokens.size})",
                                style = MaterialTheme.typography.labelSmall,
                                color = SolanaEmerald,
                                letterSpacing = 1.2.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        items(genesis.tokens, key = { it.tokenAccount }) { sgt ->
                            PremiumCard(accentBorder = SolanaEmerald) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        "Seeker Genesis #${sgt.memberNumber}",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = TextPrimary,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    GlowBadge("Burn Protected", WarmAmber, Icons.Filled.Lock)
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("MINT", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                                    Text(shortAddress(sgt.mint), style = HaulMonoStyles.Label, color = TextPrimary)
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("TOKEN ACCOUNT", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                                    Text(shortAddress(sgt.tokenAccount), style = HaulMonoStyles.Label, color = TextSecondary)
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("GROUP", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                                    Text(shortAddress(genesis.groupAddress), style = HaulMonoStyles.Label, color = SolanaEmerald)
                                }
                            }
                        }
                    }

                    // Issuer-Verified Genesis Drops
                    item {
                        Text(
                            "ISSUER-VERIFIED DROPS (${verifiedDrops.size})",
                            style = MaterialTheme.typography.labelSmall,
                            color = WarmAmber,
                            letterSpacing = 1.2.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }

                    if (verifiedDrops.isEmpty()) {
                        item {
                            EmptyState(
                                title = "No Verified Genesis Drops",
                                body = "This wallet does not currently hold a verified Seeker Genesis Token drop. Generic unsolicited wallet tokens remain isolated in the Inbox tab.",
                                icon = Icons.Filled.Shield,
                                accent = WarmAmber,
                            )
                        }
                    } else {
                        items(verifiedDrops, key = { it.id }) { drop ->
                            PremiumCard(accentBorder = WarmAmber) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        drop.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = WarmAmber,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f),
                                    )
                                    GlowBadge("VERIFIED", SolanaEmerald, Icons.Filled.Verified)
                                }
                                Text(drop.issuer, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                                Text("Mint ${shortAddress(drop.mint)}", style = HaulMonoStyles.Label, color = TextMuted)
                                Text(genesis.verificationMethod, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            }
                        }
                    }

                    // Explicitly isolated unverified entries if any ever appear
                    if (unverifiedDrops.isNotEmpty()) {
                        item {
                            Text(
                                "UNVERIFIED / QUARANTINED (${unverifiedDrops.size})",
                                style = MaterialTheme.typography.labelSmall,
                                color = CoralCrimson,
                                letterSpacing = 1.2.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        items(unverifiedDrops, key = { it.id }) { drop ->
                            PremiumCard(accentBorder = CoralCrimson) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(drop.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary, modifier = Modifier.weight(1f))
                                    GlowBadge("UNVERIFIED", CoralCrimson, Icons.Filled.Warning)
                                }
                                Text(drop.issuer, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                Text(shortAddress(drop.mint), style = HaulMonoStyles.Label, color = TextMuted)
                            }
                        }
                    }
                }
            }
        }

        item {
            PremiumCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.Shield, contentDescription = null, tint = SolanaEmerald, modifier = Modifier.size(18.dp))
                    Text("Spam Isolation Guarantee", style = MaterialTheme.typography.titleSmall, color = TextPrimary, fontWeight = FontWeight.Bold)
                }
                Text(
                    "Haul verifies Token-2022 group & member extensions onchain rather than trusting token names or logos. Verified SGT holdings are automatically excluded from bulk burn.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
            }
        }
    }
    }
}
