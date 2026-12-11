package com.sieralabs.haul.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.sieralabs.haul.ui.theme.CoralCrimson
import com.sieralabs.haul.ui.theme.HaulMonoStyles
import com.sieralabs.haul.ui.theme.MetallicBorder
import com.sieralabs.haul.ui.theme.MetallicBorderBright
import com.sieralabs.haul.ui.theme.MetallicBorderSubtle
import com.sieralabs.haul.ui.theme.ObsidianCarbon
import com.sieralabs.haul.ui.theme.SolanaEmerald
import com.sieralabs.haul.ui.theme.SolanaEmeraldOn
import com.sieralabs.haul.ui.theme.TextMuted
import com.sieralabs.haul.ui.theme.TextPrimary
import com.sieralabs.haul.ui.theme.TextSecondary
import com.sieralabs.haul.ui.theme.TitaniumBase
import com.sieralabs.haul.ui.theme.TitaniumElevated
import com.sieralabs.haul.ui.theme.TitaniumHighlight
import com.sieralabs.haul.ui.theme.TitaniumSky
import com.sieralabs.haul.ui.theme.WarmAmber
import java.util.Locale

fun formatSol(lamports: Long): String {
    val value = lamports / 1_000_000_000.0
    val formatted = String.format(Locale.US, "%.6f", value).trimEnd('0').trimEnd('.')
    return if (formatted == "-0" || formatted.isEmpty()) "0" else formatted
}

fun formatSolPrecision(lamports: Long): String =
    String.format(Locale.US, "%.6f", lamports / 1_000_000_000.0)

fun formatSolSigned(sol: Double): String {
    val sign = if (sol >= 0.0) "+" else ""
    return "$sign${String.format(Locale.US, "%.6f", sol)} SOL"
}

fun formatLamports(lamports: Long): String = String.format(Locale.US, "%,d lamports", lamports)

fun formatTokenAmount(value: Double): String = when {
    value == 0.0 -> "0"
    value >= 1_000_000.0 -> String.format(Locale.US, "%.2fM", value / 1_000_000.0)
    value >= 1_000.0 -> String.format(Locale.US, "%,.2f", value)
    value >= 1.0 -> String.format(Locale.US, "%.4f", value).trimEnd('0').trimEnd('.')
    else -> String.format(Locale.US, "%.6f", value).trimEnd('0').trimEnd('.')
}

fun formatUsd(value: Double?): String = value?.let {
    when {
        it >= 1_000_000 -> "$" + String.format(Locale.US, "%.2fM", it / 1_000_000)
        it >= 1_000 -> "$" + String.format(Locale.US, "%,.2fK", it / 1_000)
        it >= 1 -> "$" + String.format(Locale.US, "%.2f", it)
        it >= 0.0001 || it == 0.0 -> "$" + String.format(Locale.US, "%.4f", it)
        else -> "$" + String.format(Locale.US, "%.6f", it)
    }
} ?: "—"

fun shortAddress(value: String): String =
    if (value.length <= 12) value else value.take(5) + "…" + value.takeLast(5)

private val ScreenBackgroundBrush = Brush.verticalGradient(
    colors = listOf(
        Color(0xFF0D1420),
        ObsidianCarbon,
        ObsidianCarbon,
    ),
)

@Composable
fun HaulScreenBackground(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ScreenBackgroundBrush),
        contentAlignment = Alignment.TopCenter,
    ) {
        Box(modifier = Modifier.fillMaxSize().widthIn(max = 680.dp)) {
            content()
        }
    }
}

@Composable
fun PremiumCard(
    modifier: Modifier = Modifier,
    accentBorder: Color? = null,
    elevated: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val borderColor = accentBorder?.copy(alpha = 0.45f) ?: MetallicBorder
    val containerColor = if (elevated) TitaniumElevated else TitaniumBase
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = BorderStroke(1.dp, borderColor),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
    }
}

@Composable
fun ScreenEyebrow(text: String, color: Color = SolanaEmerald) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(color),
        )
        Text(
            text.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = color,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.6.sp,
        )
    }
}

@Composable
fun ScreenTitle(title: String, subtitle: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            title,
            style = MaterialTheme.typography.headlineMedium,
            color = TextPrimary,
            fontWeight = FontWeight.Bold,
        )
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
    }
}

@Composable
fun GlowBadge(
    label: String,
    color: Color = SolanaEmerald,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(color.copy(alpha = 0.13f))
            .border(1.dp, color.copy(alpha = 0.36f), RoundedCornerShape(999.dp))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(13.dp),
            )
        }
        Text(
            label,
            color = color,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun MetricTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    accent: Color = SolanaEmerald,
    caption: String? = null,
) {
    Column(
        modifier = modifier.padding(vertical = 2.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = TextMuted,
            letterSpacing = 0.7.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            value,
            style = HaulMonoStyles.Title,
            color = accent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (!caption.isNullOrBlank()) {
            Text(
                caption,
                style = HaulMonoStyles.Label,
                color = TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun GtScoreMeter(score: Double?, modifier: Modifier = Modifier) {
    val normalized = ((score ?: 0.0) / 100.0).coerceIn(0.0, 1.0).toFloat()
    val color = when {
        score == null -> TextMuted
        score >= 70.0 -> SolanaEmerald
        score >= 45.0 -> WarmAmber
        else -> CoralCrimson
    }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("GT SCORE", style = MaterialTheme.typography.labelSmall, color = TextMuted, letterSpacing = 0.7.sp)
            Text(
                score?.let { String.format(Locale.US, "%.0f/100", it) } ?: "N/A",
                style = HaulMonoStyles.Label,
                color = color,
                fontWeight = FontWeight.Bold,
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(TitaniumHighlight),
        ) {
            if (score != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(normalized)
                        .height(5.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(color),
                )
            }
        }
    }
}

@Composable
fun TokenAvatar(name: String?, symbol: String?, logoUrl: String?, modifier: Modifier = Modifier) {
    val label = (symbol ?: name ?: "?").take(2).uppercase()
    Box(
        modifier = modifier
            .size(46.dp)
            .clip(CircleShape)
            .background(TitaniumElevated)
            .border(1.dp, MetallicBorder, CircleShape)
            .semantics { contentDescription = "Token icon for ${name ?: symbol ?: "unknown token"}" },
        contentAlignment = Alignment.Center,
    ) {
        if (!logoUrl.isNullOrBlank()) {
            AsyncImage(
                model = logoUrl,
                contentDescription = null,
                modifier = Modifier.size(46.dp).clip(CircleShape),
                contentScale = ContentScale.Crop,
            )
        } else {
            Text(label, color = WarmAmber, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun ShimmerBox(modifier: Modifier = Modifier, shape: RoundedCornerShape = RoundedCornerShape(12.dp)) {
    val transition = rememberInfiniteTransition(label = "shimmer")
    val alpha by transition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.90f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "shimmer_alpha",
    )
    Box(modifier = modifier.clip(shape).background(TitaniumHighlight.copy(alpha = alpha)))
}

@Composable
fun ShimmerTokenCardSkeleton(modifier: Modifier = Modifier) {
    PremiumCard(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ShimmerBox(modifier = Modifier.size(44.dp), shape = RoundedCornerShape(999.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                ShimmerBox(modifier = Modifier.fillMaxWidth(0.45f).height(16.dp))
                ShimmerBox(modifier = Modifier.fillMaxWidth(0.32f).height(12.dp))
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                ShimmerBox(modifier = Modifier.width(72.dp).height(16.dp))
                ShimmerBox(modifier = Modifier.width(52.dp).height(12.dp))
            }
        }
        ShimmerBox(modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(16.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ShimmerBox(modifier = Modifier.weight(1f).height(44.dp), shape = RoundedCornerShape(14.dp))
            ShimmerBox(modifier = Modifier.weight(1f).height(44.dp), shape = RoundedCornerShape(14.dp))
            ShimmerBox(modifier = Modifier.weight(1.2f).height(44.dp), shape = RoundedCornerShape(14.dp))
        }
    }
}

@Composable
fun LoadingRow(label: String) {
    PremiumCard {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = SolanaEmerald)
            Text(label, color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
fun EmptyState(
    title: String,
    body: String,
    icon: ImageVector = Icons.Filled.Verified,
    accent: Color = SolanaEmerald,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    PremiumCard(modifier = modifier) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(accent.copy(alpha = 0.12f))
                .border(1.dp, accent.copy(alpha = 0.3f), RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = accent, modifier = Modifier.size(24.dp))
        }
        Text(title, style = MaterialTheme.typography.titleLarge, color = TextPrimary, fontWeight = FontWeight.Bold)
        Text(body, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
        if (!actionLabel.isNullOrBlank() && onAction != null) {
            Spacer(modifier = Modifier.height(2.dp))
            Button(
                onClick = onAction,
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = SolanaEmerald, contentColor = SolanaEmeraldOn),
            ) {
                Text(actionLabel, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun ErrorCard(
    message: String,
    onRetry: (() -> Unit)? = null,
    retryLabel: String = "Retry",
) {
    PremiumCard(accentBorder = CoralCrimson) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GlowBadge("Attention", CoralCrimson, icon = Icons.Filled.ErrorOutline)
            if (onRetry != null) {
                OutlinedButton(
                    onClick = onRetry,
                    modifier = Modifier.height(48.dp).testTag("error_retry_button"),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, CoralCrimson.copy(alpha = 0.45f)),
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, tint = CoralCrimson, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(retryLabel, color = CoralCrimson, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        Text(
            message,
            style = MaterialTheme.typography.bodyMedium,
            color = TextPrimary,
            maxLines = 4,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun DataAttribution(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(TitaniumElevated.copy(alpha = 0.85f))
            .border(1.dp, MetallicBorderSubtle, RoundedCornerShape(999.dp))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(SolanaEmerald))
        Text("Data by CoinGecko API", color = TextSecondary, style = MaterialTheme.typography.labelSmall)
    }
}
