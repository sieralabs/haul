package com.sieralabs.haul.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.sieralabs.haul.ui.theme.Gold400
import com.sieralabs.haul.ui.theme.Ink800
import com.sieralabs.haul.ui.theme.Ink850
import com.sieralabs.haul.ui.theme.Ink900
import com.sieralabs.haul.ui.theme.Mint400
import com.sieralabs.haul.ui.theme.Sky400
import com.sieralabs.haul.ui.theme.TextMuted
import com.sieralabs.haul.ui.theme.TextPrimary
import com.sieralabs.haul.ui.theme.TextSecondary

fun formatSol(lamports: Long): String = "%.9f".format(lamports / 1_000_000_000.0).trimEnd('0').trimEnd('.')
fun formatUsd(value: Double?): String = value?.let {
    when {
        it >= 1_000_000 -> "$" + "%.2fM".format(it / 1_000_000)
        it >= 1_000 -> "$" + "%,.2fK".format(it / 1_000)
        it >= 1 -> "$" + "%.2f".format(it)
        else -> "$" + "%.4f".format(it)
    }
} ?: "—"
fun shortAddress(value: String): String = if (value.length <= 12) value else value.take(5) + "…" + value.takeLast(5)

@Composable
fun HaulScreenBackground(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF03050B), Color(0xFF08111F), Color(0xFF03050B)))),
    ) {
        Box(
            modifier = Modifier
                .size(360.dp)
                .align(Alignment.TopEnd)
                .background(
                    Brush.radialGradient(
                        listOf(Mint400.copy(alpha = 0.13f), Color.Transparent),
                    ),
                ),
        )
        Box(
            modifier = Modifier
                .size(420.dp)
                .align(Alignment.BottomStart)
                .background(
                    Brush.radialGradient(
                        listOf(Gold400.copy(alpha = 0.10f), Color.Transparent),
                    ),
                ),
        )
        content()
    }
}

@Composable
fun PremiumCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.10f)),
    ) {
        Column(
            modifier = Modifier
                .background(Brush.linearGradient(listOf(Ink900.copy(alpha = 0.96f), Ink850.copy(alpha = 0.88f))))
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
    }
}

@Composable
fun ScreenEyebrow(text: String) {
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = Gold400,
        fontWeight = FontWeight.Bold,
        letterSpacing = androidx.compose.ui.unit.TextUnit(1.8f, androidx.compose.ui.unit.TextUnitType.Sp),
    )
}

@Composable
fun ScreenTitle(title: String, subtitle: String) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = MaterialTheme.typography.headlineMedium, color = TextPrimary, fontWeight = FontWeight.ExtraBold)
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
    }
}

@Composable
fun GlowBadge(label: String, color: Color = Mint400) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(color.copy(alpha = 0.12f))
            .border(1.dp, color.copy(alpha = 0.35f), RoundedCornerShape(999.dp))
            .padding(horizontal = 10.dp, vertical = 5.dp),
    ) {
        Text(label, color = color, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun MetricTile(label: String, value: String, modifier: Modifier = Modifier, accent: Color = Mint400) {
    Column(modifier = modifier.padding(vertical = 2.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextMuted)
        Text(value, style = MaterialTheme.typography.titleMedium, color = accent, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun TokenAvatar(name: String?, symbol: String?, logoUrl: String?, modifier: Modifier = Modifier) {
    val label = (symbol ?: name ?: "?").take(2).uppercase()
    Box(
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(Brush.linearGradient(listOf(Ink800, Ink850)))
            .border(1.dp, Color.White.copy(alpha = 0.10f), CircleShape)
            .semantics { contentDescription = "Token icon for ${name ?: symbol ?: "unknown token"}" },
        contentAlignment = Alignment.Center,
    ) {
        if (!logoUrl.isNullOrBlank()) {
            AsyncImage(model = logoUrl, contentDescription = null, modifier = Modifier.size(48.dp).clip(CircleShape), contentScale = ContentScale.Crop)
        } else {
            Text(label, color = Gold400, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold)
        }
    }
}

@Composable
fun LoadingRow(label: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(20.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = Mint400)
        Text(label, color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
fun EmptyState(title: String, body: String) {
    PremiumCard {
        Box(
            modifier = Modifier
                .size(54.dp)
                .clip(CircleShape)
                .background(Mint400.copy(alpha = 0.10f)),
            contentAlignment = Alignment.Center,
        ) {
            Text("◎", color = Mint400, style = MaterialTheme.typography.headlineSmall)
        }
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(body, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
    }
}

@Composable
fun ErrorCard(message: String) {
    PremiumCard {
        GlowBadge("Attention", MaterialTheme.colorScheme.error)
        Text("Something needs attention", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.error)
        Text(message, style = MaterialTheme.typography.bodyMedium, color = TextSecondary, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun DataAttribution() {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(Sky400))
        Text("Data by CoinGecko API", color = TextMuted, style = MaterialTheme.typography.labelSmall)
    }
}
