package com.sieralabs.haul.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sieralabs.haul.HaulUiState
import com.sieralabs.haul.domain.HaulSafetyRules
import com.sieralabs.haul.ui.components.DataAttribution
import com.sieralabs.haul.ui.components.EmptyState
import com.sieralabs.haul.ui.components.ErrorCard
import com.sieralabs.haul.ui.components.GlowBadge
import com.sieralabs.haul.ui.components.LoadingRow
import com.sieralabs.haul.ui.components.MetricTile
import com.sieralabs.haul.ui.components.PremiumCard
import com.sieralabs.haul.ui.components.ScreenEyebrow
import com.sieralabs.haul.ui.components.ScreenTitle
import com.sieralabs.haul.ui.components.ShimmerTokenCardSkeleton
import com.sieralabs.haul.ui.components.formatLamports
import com.sieralabs.haul.ui.components.formatSolPrecision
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
import com.sieralabs.haul.ui.theme.TitaniumElevated
import com.sieralabs.haul.ui.theme.TitaniumSky
import com.sieralabs.haul.ui.theme.WarmAmber
import java.util.Locale

private fun formatRawSolExact(raw: String?): String {
    val lamports = raw?.toLongOrNull() ?: return "Unavailable"
    val amount = String.format(Locale.US, "%.9f", lamports / 1_000_000_000.0).trimEnd('0').trimEnd('.')
    return "${if (amount.isEmpty()) "0" else amount} SOL"
}

@OptIn(ExperimentalLayoutApi::class)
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
    val haptic = LocalHapticFeedback.current
    var deliveredReceiptKey by rememberSaveable(tokenAccount, action) { mutableStateOf<String?>(null) }
    var reviewApproved by rememberSaveable(tokenAccount, action, state.burnPlan?.expiresAt, state.sellPreparation?.transactionBase64) {
        mutableStateOf(false)
    }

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

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("review_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ScreenEyebrow("Pre-Sign Verification", color = WarmAmber)
                GlowBadge(state.network.uppercase(), if (state.network == "devnet") WarmAmber else SolanaEmerald)
            }
            Spacer(modifier = Modifier.height(4.dp))
            ScreenTitle(
                title = "Review Before Signing",
                subtitle = "Inspect exact fees, program IDs, and retained assets. Nothing moves until you approve and sign locally in your wallet.",
            )
        }

        state.error?.let { err ->
            item { ErrorCard(message = err, onRetry = onBack, retryLabel = "Back") }
        }

        if (state.isActionLoading) {
            item { LoadingRow("Simulating & preparing Solana transaction…") }
            if (state.burnPlan == null && state.sellPreparation == null) {
                item { ShimmerTokenCardSkeleton() }
            }
        }

        // BURN + RECLAIM PRE-SIGN BREAKDOWN
        state.burnPlan?.let { plan ->
            val includesBurn = plan.items.any { it.action != "close" }
            val closedSet = plan.items.map { it.tokenAccount }.toSet()
            val retainedAccounts = state.inventory?.accounts?.filter { it.tokenAccount !in closedSet }.orEmpty()

            item {
                PremiumCard(
                    elevated = true,
                    accentBorder = if (plan.simulation.success) SolanaEmerald else CoralCrimson,
                    modifier = Modifier.testTag("burn_plan_summary_card"),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            if (includesBurn) "Burn + Reclaim Plan" else "Empty Account Reclaim",
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold,
                        )
                        GlowBadge(
                            label = if (plan.simulation.success) "SIMULATION PASSED" else "SIMULATION FAILED",
                            color = if (plan.simulation.success) SolanaEmerald else CoralCrimson,
                            icon = if (plan.simulation.success) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                        )
                    }

                    // Expected Net SOL Hero Box
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(ObsidianCarbon.copy(alpha = 0.78f))
                            .border(1.dp, MetallicBorderSubtle, RoundedCornerShape(16.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("EXPECTED NET SOL RETURNED", style = MaterialTheme.typography.labelSmall, color = TextMuted, letterSpacing = 1.sp)
                            Text(
                                "+${formatSolPrecision(plan.expectedNetLamports)} SOL",
                                style = HaulMonoStyles.Headline,
                                color = SolanaEmerald,
                                modifier = Modifier.testTag("review_expected_net_sol"),
                            )
                            Text(formatLamports(plan.expectedNetLamports), style = HaulMonoStyles.Label, color = TextSecondary)
                        }
                        HorizontalDivider(color = MetallicBorderSubtle)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            MetricTile(
                                label = "Gross Rent",
                                value = "${formatSolPrecision(plan.grossReclaimLamports)} SOL",
                                caption = formatLamports(plan.grossReclaimLamports),
                                accent = TextPrimary,
                                modifier = Modifier.weight(1f),
                            )
                            MetricTile(
                                label = "Network Fee",
                                value = "-${formatSolPrecision(plan.estimatedNetworkFeeLamports)} SOL",
                                caption = formatLamports(plan.estimatedNetworkFeeLamports),
                                accent = WarmAmber,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }

                    if (!plan.simulation.success && !plan.simulation.error.isNullOrBlank()) {
                        Text("Simulation error: ${plan.simulation.error}", color = CoralCrimson, style = MaterialTheme.typography.bodySmall)
                    }
                    Text(
                        "Blockhash valid through height ${plan.lastValidBlockHeight} • Expires ${plan.expiresAt.take(19)}",
                        style = HaulMonoStyles.Label,
                        color = TextMuted,
                    )
                }
            }

            item {
                Text(
                    "ACCOUNTS TO ${if (includesBurn) "BURN & CLOSE" else "CLOSE"} (${plan.items.size})",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted,
                    letterSpacing = 1.2.sp,
                    fontWeight = FontWeight.Bold,
                )
            }

            items(plan.items, key = { it.tokenAccount }) { item ->
                val isCloseOnly = item.action == "close"
                val programLabel = HaulSafetyRules.programDisplayName(item.programId)
                val isToken2022 = HaulSafetyRules.isToken2022(item.programId)
                val tokenMeta = state.inventory?.accounts?.firstOrNull { it.tokenAccount == item.tokenAccount }

                PremiumCard(accentBorder = if (isCloseOnly) null else CoralCrimson.copy(alpha = 0.6f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        GlowBadge(
                            label = if (isCloseOnly) "Close Empty Account" else "Checked Burn + Close",
                            color = if (isCloseOnly) SolanaEmerald else CoralCrimson,
                            icon = if (isCloseOnly) Icons.Filled.CleaningServices else Icons.Filled.LocalFireDepartment,
                        )
                        GlowBadge(
                            label = programLabel,
                            color = if (isToken2022) WarmAmber else TitaniumSky,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                tokenMeta?.symbol ?: tokenMeta?.name ?: shortAddress(item.mint),
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                "${if (tokenMeta?.isAssociatedTokenAccount == true) "ATA" else "Token account"} ${shortAddress(item.tokenAccount)}",
                                style = HaulMonoStyles.Label,
                                color = TextMuted,
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                "+${formatSolPrecision(item.rentLamports)} SOL",
                                style = HaulMonoStyles.Title,
                                color = SolanaEmerald,
                            )
                            Text(
                                "Bal raw: ${item.balanceRaw}",
                                style = HaulMonoStyles.Label,
                                color = TextSecondary,
                            )
                        }
                    }
                }
            }

            // Retained Holdings Protection Card
            item {
                PremiumCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Filled.Shield, contentDescription = null, tint = SolanaEmerald, modifier = Modifier.size(18.dp))
                            Text(
                                "Retained Holdings (${retainedAccounts.size})",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        GlowBadge("Untouched", SolanaEmerald)
                    }
                    if (retainedAccounts.isEmpty()) {
                        Text(
                            "No other SPL/Token-2022 accounts remain in this snapshot. Native SOL stays in your wallet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                    } else {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            retainedAccounts.take(10).forEach { acct ->
                                GlowBadge(
                                    label = acct.symbol ?: shortAddress(acct.mint),
                                    color = if (acct.pinned || acct.excluded) WarmAmber else TextSecondary,
                                )
                            }
                            if (retainedAccounts.size > 10) {
                                GlowBadge("+${retainedAccounts.size - 10} more", TextMuted)
                            }
                        }
                    }
                }
            }

            // Explicit Pre-Sign Approval Gate
            item {
                PremiumCard(accentBorder = if (includesBurn) CoralCrimson else WarmAmber) {
                    if (includesBurn) {
                        Text(
                            "Destructive Action: Nonzero token balances listed above will be permanently burned before closing their accounts. This cannot be reversed.",
                            color = CoralCrimson,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                reviewApproved = !reviewApproved
                            }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = reviewApproved,
                            onCheckedChange = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                reviewApproved = it
                            },
                            colors = CheckboxDefaults.colors(
                                checkedColor = SolanaEmerald,
                                checkmarkColor = SolanaEmeraldOn,
                            ),
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("review_approval_checkbox")
                                .semantics { contentDescription = "Approve transaction review before wallet signing" },
                        )
                        Text(
                            if (includesBurn) {
                                "I reviewed the itemized accounts and approve permanently burning nonzero balances and reclaiming rent."
                            } else {
                                "I reviewed the itemized empty accounts, exact fee, and expected net SOL before signing."
                            },
                            color = TextPrimary,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedButton(
                            onClick = onBack,
                            modifier = Modifier.weight(0.9f).height(50.dp).testTag("review_back_button"),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, MetallicBorder),
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Back", color = TextPrimary)
                        }
                        Button(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onSignBurn()
                            },
                            enabled = !state.isActionLoading && !state.watchOnly && plan.simulation.success && reviewApproved,
                            modifier = Modifier
                                .weight(1.4f)
                                .height(50.dp)
                                .testTag("approve_sign_burn_button")
                                .semantics { contentDescription = "Sign burn and close cleanup transaction" },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SolanaEmerald,
                                contentColor = SolanaEmeraldOn,
                                disabledContainerColor = TitaniumElevated,
                                disabledContentColor = TextMuted,
                            ),
                        ) {
                            Text("Approve & Sign", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // JUPITER SELL PRE-SIGN REVIEW
        state.sellPreparation?.let { preparation ->
            item {
                PremiumCard(elevated = true, accentBorder = SolanaEmerald, modifier = Modifier.testTag("sell_review_card")) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Jupiter Exact-Size Sell", style = MaterialTheme.typography.titleLarge, color = TextPrimary, fontWeight = FontWeight.Bold)
                        GlowBadge("Swap Quote", SolanaEmerald, icon = Icons.Filled.SwapHoriz)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(ObsidianCarbon.copy(alpha = 0.78f))
                            .border(1.dp, MetallicBorderSubtle, RoundedCornerShape(14.dp))
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        MetricTile("Input Raw", preparation.quote.inAmountRaw, accent = TextPrimary, modifier = Modifier.weight(1f))
                        MetricTile(
                            "Quoted Out",
                            formatRawSolExact(preparation.quote.outAmountRaw),
                            accent = TitaniumSky,
                            modifier = Modifier.weight(1f),
                        )
                        MetricTile(
                            "Min Received",
                            formatRawSolExact(preparation.quote.minimumReceivedRaw),
                            accent = SolanaEmerald,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    preparation.quote.priceImpactPct?.let { impact ->
                        val impactColor = if (impact > 3.0) CoralCrimson else WarmAmber
                        GlowBadge("Price Impact: ${String.format(Locale.US, "%.4f%%", impact)}", impactColor)
                    }
                    Text(
                        "Quote is exact for your token account balance. Confirm the Seeker / MWA signing prompt only if amounts match.",
                        color = TextSecondary,
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                reviewApproved = !reviewApproved
                            }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = reviewApproved,
                            onCheckedChange = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                reviewApproved = it
                            },
                            colors = CheckboxDefaults.colors(checkedColor = SolanaEmerald, checkmarkColor = SolanaEmeraldOn),
                            modifier = Modifier.size(48.dp).testTag("sell_approval_checkbox"),
                        )
                        Text(
                            "I reviewed the Jupiter exact-size quote and minimum received SOL.",
                            color = TextPrimary,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = onBack,
                            modifier = Modifier.weight(0.9f).height(50.dp),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, MetallicBorder),
                        ) { Text("Back", color = TextPrimary) }
                        Button(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onSignSell()
                            },
                            enabled = !state.isActionLoading && !state.watchOnly && reviewApproved,
                            modifier = Modifier.weight(1.4f).height(50.dp).testTag("approve_sign_sell_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = SolanaEmerald, contentColor = SolanaEmeraldOn),
                        ) { Text("Approve & Sign Swap", fontWeight = FontWeight.Bold) }
                    }
                }
            }
        }

        // KEEP / PIN CONFIRMATION
        if (state.burnPlan == null && state.sellPreparation == null && keepToken != null && !state.isActionLoading) {
            item {
                PremiumCard(accentBorder = WarmAmber) {
                    Text("Pin & Protect Holding?", style = MaterialTheme.typography.titleLarge, color = TextPrimary, fontWeight = FontWeight.Bold)
                    Text(keepToken.symbol ?: keepToken.name ?: shortAddress(keepToken.mint), style = HaulMonoStyles.Title, color = WarmAmber)
                    Text(
                        "Pinning permanently excludes this mint from bulk cleanup and Burn + Reclaim actions until you unpin it.",
                        color = TextSecondary,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(onClick = onBack, modifier = Modifier.weight(1f).height(48.dp), shape = RoundedCornerShape(14.dp)) {
                            Text("Back", color = TextPrimary)
                        }
                        if (state.connectedAddress == null || !state.isSessionVerified) {
                            Button(
                                onClick = onConnect,
                                modifier = Modifier.weight(1.4f).height(48.dp),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = SolanaEmerald, contentColor = SolanaEmeraldOn),
                            ) {
                                Text(if (state.connectedAddress == null) "Connect Wallet" else "Verify SIWS", fontWeight = FontWeight.Bold)
                            }
                        } else {
                            Button(
                                onClick = {
                                    onKeep(keepToken.mint, true)
                                    onBack()
                                },
                                enabled = !keepToken.pinned && canConfirmKeep,
                                modifier = Modifier.weight(1.4f).height(48.dp),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = SolanaEmerald, contentColor = SolanaEmeraldOn),
                            ) { Text(if (keepToken.pinned) "Already Pinned" else "Pin Holding", fontWeight = FontWeight.Bold) }
                        }
                    }
                }
            }
        }

        // EMPTY / LOCKED STATE
        if (state.burnPlan == null && state.sellPreparation == null && keepToken == null && !state.isActionLoading) {
            item {
                EmptyState(
                    title = "Nothing Ready to Sign",
                    body = "Select Keep, Sell, or Burn + Reclaim from the Inbox to simulate and inspect exact fees here first.",
                    icon = Icons.Filled.Lock,
                    accent = TitaniumSky,
                    actionLabel = if (state.connectedAddress == null) "Connect Seeker Wallet" else if (!state.isSessionVerified) "Verify Wallet (SIWS)" else "Back to Inbox",
                    onAction = if (state.connectedAddress == null || !state.isSessionVerified) onConnect else onBack,
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DataAttribution()
                Text("Local MWA Signing Only", style = MaterialTheme.typography.labelSmall, color = TextMuted)
            }
        }
    }
}
