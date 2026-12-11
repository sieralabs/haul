package com.sieralabs.haul.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sieralabs.haul.HaulUiState
import com.sieralabs.haul.ui.components.DataAttribution
import com.sieralabs.haul.ui.components.EmptyState
import com.sieralabs.haul.ui.components.GlowBadge
import com.sieralabs.haul.ui.components.MetricTile
import com.sieralabs.haul.ui.components.PremiumCard
import com.sieralabs.haul.ui.components.ScreenEyebrow
import com.sieralabs.haul.ui.components.formatLamports
import com.sieralabs.haul.ui.components.formatSolPrecision
import com.sieralabs.haul.ui.components.formatSolSigned
import com.sieralabs.haul.ui.components.shortAddress
import com.sieralabs.haul.ui.share.shareReceiptImage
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
import com.sieralabs.haul.ui.theme.TitaniumBase
import com.sieralabs.haul.ui.theme.TitaniumElevated
import com.sieralabs.haul.ui.theme.TitaniumSky
import com.sieralabs.haul.ui.theme.WarmAmber

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReceiptScreen(state: HaulUiState, onDone: () -> Unit) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val haptic = LocalHapticFeedback.current
    val receipt = state.receipt

    val pulseTransition = rememberInfiniteTransition(label = "receipt_pulse")
    val glowAlpha by pulseTransition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.65f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "receipt_glow_alpha",
    )

    LaunchedEffect(receipt?.signature, receipt?.status) {
        if (receipt?.status == "confirmed") {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("receipt_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (receipt == null) {
            item {
                EmptyState(
                    title = "No Cleanup Receipt Yet",
                    body = "Confirmed burn-close cleanups and Jupiter sells generate a chain-reconciled metallic receipt card here.",
                    icon = Icons.Filled.ReceiptLong,
                    accent = SolanaEmerald,
                    actionLabel = "Back to Inbox",
                    onAction = onDone,
                )
            }
        } else {
            val isConfirmed = receipt.status == "confirmed"
            val isFailed = receipt.status == "failed"
            val isSell = receipt.action == "sell"
            val statusColor = when {
                isConfirmed -> SolanaEmerald
                isFailed -> CoralCrimson
                else -> WarmAmber
            }
            val statusIcon = when {
                isConfirmed -> Icons.Filled.CheckCircle
                isFailed -> Icons.Filled.ErrorOutline
                else -> Icons.Filled.Schedule
            }
            val heroHeadline = when {
                isFailed && isSell -> "Sale failed"
                isFailed -> "Cleanup failed"
                receipt.confirmedNetSol != null && isSell -> formatSolSigned(receipt.confirmedNetSol)
                receipt.confirmedNetSol != null -> "${formatSolSigned(receipt.confirmedNetSol)} Reclaimed"
                receipt.confirmedNetLamports != null -> "${formatSolSigned(receipt.confirmedNetLamports / 1_000_000_000.0)} Reclaimed"
                else -> "Awaiting Confirmation"
            }
            val hasVerifiedClosureDetails = isConfirmed && !receipt.detailsRedacted
            val closureCountLabel = when {
                hasVerifiedClosureDetails -> "Closed"
                isFailed -> "Verified"
                else -> "Requested"
            }
            val closureListLabel = when {
                hasVerifiedClosureDetails -> "CLOSED ACCOUNTS"
                isFailed -> "VERIFIED CLOSED ACCOUNTS"
                else -> "REQUESTED ACCOUNTS (UNVERIFIED)"
            }

            // Hero Metallic Receipt Card
            item {
                PremiumCard(
                    elevated = true,
                    accentBorder = statusColor,
                    modifier = Modifier.testTag("hero_receipt_card"),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        statusColor.copy(alpha = if (isConfirmed) glowAlpha * 0.28f else 0.14f),
                                        TitaniumElevated,
                                        TitaniumBase,
                                    ),
                                ),
                            )
                            .border(
                                width = if (isConfirmed) 1.5.dp else 1.dp,
                                color = statusColor.copy(alpha = if (isConfirmed) glowAlpha else 0.35f),
                                shape = RoundedCornerShape(18.dp),
                            )
                            .padding(16.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                ScreenEyebrow(if (isSell) "Sale Receipt" else "Cleanup Receipt", color = statusColor)
                                GlowBadge(
                                    label = if (isConfirmed) "CONFIRMED ON SOLANA" else receipt.status.uppercase(),
                                    color = statusColor,
                                    icon = statusIcon,
                                )
                            }

                            Text(
                                text = heroHeadline,
                                style = HaulMonoStyles.Hero,
                                color = statusColor,
                                modifier = Modifier.testTag("receipt_reclaimed_amount"),
                            )

                            receipt.confirmedNetLamports?.let { netLamports ->
                                Text(
                                    "Post-tx balance delta: ${formatLamports(netLamports)}",
                                    style = HaulMonoStyles.Label,
                                    color = TextSecondary,
                                )
                            }

                            HorizontalDivider(color = MetallicBorderSubtle)

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                MetricTile(
                                    label = "Fee Paid",
                                    value = receipt.feeLamports?.let { "${formatSolPrecision(it)} SOL" } ?: "—",
                                    caption = receipt.feeLamports?.let { formatLamports(it) },
                                    accent = WarmAmber,
                                    modifier = Modifier.weight(1.1f),
                                )
                                MetricTile(
                                    label = closureCountLabel,
                                    value = "${receipt.accountsClosed.size}",
                                    caption = "accounts",
                                    accent = TextPrimary,
                                    modifier = Modifier.weight(0.75f),
                                )
                                MetricTile(
                                    label = "Retained",
                                    value = "${receipt.retainedHoldings.size}",
                                    caption = "assets",
                                    accent = TitaniumSky,
                                    modifier = Modifier.weight(0.75f),
                                )
                            }
                        }
                    }
                }
            }

            // Explorer Link & Signature Verification Card
            item {
                PremiumCard {
                    Text("ONCHAIN SIGNATURE", style = MaterialTheme.typography.labelSmall, color = TextMuted, letterSpacing = 1.sp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(ObsidianCarbon.copy(alpha = 0.78f))
                            .border(1.dp, MetallicBorderSubtle, RoundedCornerShape(14.dp))
                            .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            shortAddress(receipt.signature),
                            style = HaulMonoStyles.Title,
                            color = TextPrimary,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(receipt.signature))
                                Toast.makeText(context, "Signature copied", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.size(48.dp).testTag("copy_signature_button"),
                        ) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = "Copy signature", tint = TextSecondary, modifier = Modifier.size(18.dp))
                        }
                    }

                    // Clickable Solana Explorer Link
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(SolanaEmerald.copy(alpha = 0.08f))
                            .border(1.dp, SolanaEmerald.copy(alpha = 0.30f), RoundedCornerShape(14.dp))
                            .clickable {
                                runCatching {
                                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(receipt.explorerUrl))
                                    context.startActivity(intent)
                                }
                            }
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                            .testTag("explorer_link_button"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("View on Solana Explorer", style = MaterialTheme.typography.labelMedium, color = SolanaEmerald, fontWeight = FontWeight.Bold)
                            Text(
                                receipt.explorerUrl,
                                style = HaulMonoStyles.Label,
                                color = TextSecondary,
                                textDecoration = TextDecoration.Underline,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = "Open Solana Explorer", tint = SolanaEmerald, modifier = Modifier.size(18.dp))
                    }

                    if (receipt.accountsClosed.isNotEmpty()) {
                        HorizontalDivider(color = MetallicBorderSubtle)
                        Text(closureListLabel, style = MaterialTheme.typography.labelSmall, color = TextMuted, letterSpacing = 0.8.sp)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            receipt.accountsClosed.take(8).forEach { acct ->
                                GlowBadge(shortAddress(acct), SolanaEmerald)
                            }
                            if (receipt.accountsClosed.size > 8) {
                                GlowBadge("+${receipt.accountsClosed.size - 8} more", TextMuted)
                            }
                        }
                    }

                    if (receipt.retainedHoldings.isNotEmpty()) {
                        HorizontalDivider(color = MetallicBorderSubtle)
                        Text("RETAINED ASSETS", style = MaterialTheme.typography.labelSmall, color = TextMuted, letterSpacing = 0.8.sp)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            receipt.retainedHoldings.take(8).forEach { mint ->
                                GlowBadge(shortAddress(mint), TitaniumSky)
                            }
                            if (receipt.retainedHoldings.size > 8) {
                                GlowBadge("+${receipt.retainedHoldings.size - 8} more", TextMuted)
                            }
                        }
                    }
                }
            }

            // Primary Actions: Share Receipt PNG + Back to Inbox
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = onDone,
                        modifier = Modifier.weight(0.95f).height(52.dp).testTag("receipt_done_button"),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MetallicBorder),
                    ) {
                        Text("Back to Inbox", color = TextPrimary, fontWeight = FontWeight.SemiBold)
                    }
                    Button(
                        onClick = { shareReceiptImage(context, receipt) },
                        modifier = Modifier.weight(1.35f).height(52.dp).testTag("share_receipt_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = SolanaEmerald, contentColor = SolanaEmeraldOn),
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Share Receipt", fontWeight = FontWeight.Bold)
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
                    Text(receipt.network.uppercase(), style = HaulMonoStyles.Label, color = TextMuted)
                }
            }
        }
    }
}
