package com.sieralabs.haul.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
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
import com.sieralabs.haul.ui.theme.Ink850
import com.sieralabs.haul.ui.theme.Ink900
import com.sieralabs.haul.ui.theme.Mint400
import com.sieralabs.haul.ui.theme.TextMuted
import com.sieralabs.haul.ui.theme.TextSecondary

fun formatSol(lamports: Long): String = "%.6f".format(lamports / 1_000_000_000.0).trimEnd('0').trimEnd('.')
fun formatUsd(value: Double?): String = value?.let { "$" + (if (it >= 100) "%.2f".format(it) else "%.4f".format(it)) } ?: "—"
fun shortAddress(value: String): String = if (value.length <= 12) value else value.take(5) + "…" + value.takeLast(5)

@Composable
fun HaulScreenBackground(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier.background(
            Brush.verticalGradient(listOf(Color(0xFF05070D), Color(0xFF09111E), Color(0xFF05070D)))
        ),
    ) { content() }
}

@Composable
fun PremiumCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Ink900.copy(alpha = 0.92f)),
        border = CardDefaults.outlinedCardBorder().copy(width = 1.dp),
    ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
    }
}

@Composable
fun MetricTile(label: String, value: String, modifier: Modifier = Modifier, accent: Color = Mint400) {
    Column(modifier = modifier.padding(vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        Text(value, style = MaterialTheme.typography.titleMedium, color = accent, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun TokenAvatar(name: String?, symbol: String?, logoUrl: String?, modifier: Modifier = Modifier) {
    val label = (symbol ?: name ?: "?").take(2).uppercase()
    Box(
        modifier = modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(Ink850)
            .semantics { contentDescription = "Token icon for ${name ?: symbol ?: "unknown token"}" },
        contentAlignment = Alignment.Center,
    ) {
        if (!logoUrl.isNullOrBlank()) {
            AsyncImage(model = logoUrl, contentDescription = null, modifier = Modifier.size(44.dp).clip(CircleShape), contentScale = ContentScale.Crop)
        } else {
            Text(label, color = Gold400, style = MaterialTheme.typography.labelLarge)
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
        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
        Text(label, color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
fun EmptyState(title: String, body: String) {
    PremiumCard {
        Text(title, style = MaterialTheme.typography.titleLarge)
        Text(body, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
    }
}

@Composable
fun ErrorCard(message: String) {
    PremiumCard {
        Text("Something needs attention", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.error)
        Text(message, style = MaterialTheme.typography.bodyMedium, color = TextSecondary, overflow = TextOverflow.Ellipsis)
    }
}
