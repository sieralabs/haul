package com.sieralabs.haul.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sieralabs.haul.R
import com.sieralabs.haul.ui.theme.HaulMonoStyles
import com.sieralabs.haul.ui.theme.MetallicBorderBright
import com.sieralabs.haul.ui.theme.ObsidianCarbon
import com.sieralabs.haul.ui.theme.SolanaEmerald
import com.sieralabs.haul.ui.theme.TextMuted
import com.sieralabs.haul.ui.theme.TextPrimary
import com.sieralabs.haul.ui.theme.TextSecondary
import com.sieralabs.haul.ui.theme.TitaniumHighlight
import com.sieralabs.haul.ui.theme.WarmAmber
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull

@Composable
fun HaulLaunchSplashOverlay(
    visible: Boolean,
    onFinished: () -> Unit,
) {
    val logoScale = remember { Animatable(0.86f) }
    val contentAlpha = remember { Animatable(0f) }
    val progress = remember { Animatable(0f) }

    LaunchedEffect(visible) {
        if (!visible) return@LaunchedEffect
        contentAlpha.animateTo(1f, animationSpec = tween(220))
        logoScale.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMediumLow,
            ),
        )
    }

    LaunchedEffect(visible) {
        if (!visible) return@LaunchedEffect
        try {
            withTimeoutOrNull(1450L) {
                progress.animateTo(0.45f, animationSpec = tween(320, easing = FastOutSlowInEasing))
                progress.animateTo(0.84f, animationSpec = tween(360, easing = FastOutSlowInEasing))
                progress.animateTo(1f, animationSpec = tween(240, easing = FastOutSlowInEasing))
                delay(120)
            }
        } finally {
            onFinished()
        }
    }

    AnimatedVisibility(
        visible = visible,
        exit = fadeOut(tween(280)) + scaleOut(targetScale = 1.03f, animationSpec = tween(280)),
    ) {
        val pulseTransition = rememberInfiniteTransition(label = "splash_aura")
        val auraAlpha by pulseTransition.animateFloat(
            initialValue = 0.16f,
            targetValue = 0.34f,
            animationSpec = infiniteRepeatable(
                animation = tween(900, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "aura_alpha",
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ObsidianCarbon)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onFinished,
                )
                .testTag("launch_splash_overlay"),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(340.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            listOf(
                                SolanaEmerald.copy(alpha = auraAlpha),
                                WarmAmber.copy(alpha = 0.04f),
                                Color.Transparent,
                            ),
                        ),
                    ),
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 36.dp)
                    .alpha(contentAlpha.value),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(116.dp)
                        .scale(logoScale.value)
                        .clip(RoundedCornerShape(30.dp))
                        .background(ObsidianCarbon)
                        .border(
                            width = 1.5.dp,
                            brush = Brush.linearGradient(
                                listOf(
                                    SolanaEmerald.copy(alpha = 0.72f),
                                    MetallicBorderBright,
                                    SolanaEmerald.copy(alpha = 0.25f),
                                ),
                            ),
                            shape = RoundedCornerShape(30.dp),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_haul_enterprise_logo_1796986356364),
                        contentDescription = "Haul enterprise emblem",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))

                Text(
                    text = "HAUL",
                    style = MaterialTheme.typography.displayMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 6.sp,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "SEEKER VAULT INBOX",
                    style = MaterialTheme.typography.labelSmall,
                    color = SolanaEmerald,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 3.sp,
                )

                Spacer(modifier = Modifier.height(34.dp))

                Box(
                    modifier = Modifier
                        .width(210.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(TitaniumHighlight),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress.value.coerceIn(0f, 1f))
                            .height(4.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(
                                Brush.horizontalGradient(
                                    listOf(SolanaEmerald.copy(alpha = 0.7f), SolanaEmerald),
                                ),
                            ),
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                val statusText = when {
                    progress.value < 0.45f -> "Initializing Seeker security vault…"
                    progress.value < 0.85f -> "Syncing Solana & CoinGecko telemetry…"
                    else -> "Ready • Zero keys on device"
                }
                Text(
                    text = statusText,
                    style = HaulMonoStyles.Label,
                    color = TextSecondary,
                )
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                DataAttribution()
                Text(
                    text = "SOLANA MOBILE • SEEKER EDITION",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted,
                    letterSpacing = 1.6.sp,
                )
            }
        }
    }
}
