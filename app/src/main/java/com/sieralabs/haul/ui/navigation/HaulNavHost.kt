package com.sieralabs.haul.ui.navigation

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.navArgument
import androidx.navigation.navDeepLink
import com.sieralabs.haul.HaulUiState
import com.sieralabs.haul.data.api.ReceiptDto
import com.sieralabs.haul.ui.components.HaulScreenBackground
import com.sieralabs.haul.ui.screens.GenesisScreen
import com.sieralabs.haul.ui.screens.InboxScreen
import com.sieralabs.haul.ui.screens.ReceiptScreen
import com.sieralabs.haul.ui.screens.ReviewScreen
import com.sieralabs.haul.ui.screens.SkrScreen
import com.sieralabs.haul.ui.screens.WatchScreen
import com.sieralabs.haul.ui.theme.MetallicBorder
import com.sieralabs.haul.ui.theme.ObsidianCarbon
import com.sieralabs.haul.ui.theme.SolanaEmerald
import com.sieralabs.haul.ui.theme.TextMuted
import com.sieralabs.haul.ui.theme.TextPrimary
import com.sieralabs.haul.ui.theme.TitaniumBase

object Routes {
    const val Inbox = "inbox"
    const val Genesis = "genesis"
    const val Skr = "skr"
    const val Watch = "watch"
    const val Review = "review/{tokenAccount}/{action}"
    const val Receipt = "receipt"
}

private data class BottomTab(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    BottomTab(Routes.Inbox, "Inbox", Icons.Filled.Inbox),
    BottomTab(Routes.Genesis, "Genesis", Icons.Filled.VerifiedUser),
    BottomTab(Routes.Skr, "SKR Yield", Icons.AutoMirrored.Filled.ShowChart),
    BottomTab(Routes.Watch, "Watch", Icons.Filled.Visibility),
)

@Composable
fun HaulNavHost(
    navController: NavHostController,
    state: HaulUiState,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
    onRefresh: () -> Unit,
    onKeep: (String, Boolean) -> Unit,
    onPrepareBurn: (List<String>, Boolean) -> Unit,
    onPrepareSell: (String) -> Unit,
    onClearReviewPlans: () -> Unit,
    onSignBurn: () -> Unit,
    onSignSell: () -> Unit,
    onNetworkChange: (String) -> Unit,
    onWatch: (String?) -> Unit,
    onOpenDemo: () -> Unit,
    onLoadGenesis: () -> Unit,
    onLoadSkr: () -> Unit,
    onOpenHistoricalReceipt: (ReceiptDto) -> Unit = {},
    onClearReceipt: () -> Unit = {},
) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    fun navigateToTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        containerColor = ObsidianCarbon,
        bottomBar = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 10.dp),
            ) {
                Surface(
                    color = TitaniumBase,
                    tonalElevation = 0.dp,
                    shadowElevation = 2.dp,
                    shape = RoundedCornerShape(24.dp),
                    border = BorderStroke(1.dp, MetallicBorder),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(6.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        tabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            val iconTint by animateColorAsState(
                                targetValue = if (selected) SolanaEmerald else TextMuted,
                                animationSpec = tween(durationMillis = 90),
                                label = "tab_icon_tint",
                            )
                            val pillColor by animateColorAsState(
                                targetValue = if (selected) SolanaEmerald.copy(alpha = 0.14f) else Color.Transparent,
                                animationSpec = tween(durationMillis = 90),
                                label = "tab_pill_bg",
                            )
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 52.dp)
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(pillColor)
                                    .clickable { navigateToTab(tab.route) }
                                    .padding(horizontal = 4.dp, vertical = 6.dp)
                                    .testTag("nav_tab_${tab.route}")
                                    .semantics { contentDescription = "${tab.label} tab" },
                            ) {
                                Icon(
                                    imageVector = tab.icon,
                                    contentDescription = null,
                                    tint = iconTint,
                                    modifier = Modifier.size(21.dp),
                                )
                                Text(
                                    tab.label,
                                    color = if (selected) TextPrimary else TextMuted,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
        },
    ) { padding ->
        HaulScreenBackground {
            NavHost(
                navController = navController,
                startDestination = Routes.Inbox,
                modifier = Modifier.padding(padding),
            ) {
                composable(Routes.Inbox) {
                    InboxScreen(
                        state = state,
                        onConnect = onConnect,
                        onDisconnect = onDisconnect,
                        onRefresh = onRefresh,
                        onKeep = onKeep,
                        onReviewSelection = { accounts ->
                            val allowBurn = state.inventory?.accounts?.any { it.tokenAccount in accounts && it.balanceRaw != "0" } == true
                            onPrepareBurn(accounts, allowBurn)
                            if (state.connectedAddress != null && state.isSessionVerified) {
                                navController.navigate("review/selection/burn")
                            }
                        },
                        onSell = { tokenAccount ->
                            navController.navigate("review/$tokenAccount/sell")
                        },
                        onNetworkChange = onNetworkChange,
                        onOpenDemo = onOpenDemo,
                        onOpenWatch = { navigateToTab(Routes.Watch) },
                        onOpenReceipt = { receipt ->
                            onOpenHistoricalReceipt(receipt)
                            navController.navigate(Routes.Receipt)
                        },
                    )
                }
                composable(Routes.Genesis) {
                    GenesisScreen(
                        state = state,
                        onLoad = onLoadGenesis,
                        onOpenWatch = { navigateToTab(Routes.Watch) },
                    )
                }
                composable(Routes.Skr) {
                    SkrScreen(
                        state = state,
                        onLoad = onLoadSkr,
                        onOpenWatch = { navigateToTab(Routes.Watch) },
                    )
                }
                composable(Routes.Watch) {
                    WatchScreen(
                        state = state,
                        onWatch = onWatch,
                        onOpenDemo = onOpenDemo,
                        onNavigateToInbox = { navigateToTab(Routes.Inbox) },
                    )
                }
                composable(
                    route = Routes.Review,
                    arguments = listOf(
                        navArgument("owner") { type = NavType.StringType; nullable = true; defaultValue = null },
                        navArgument("network") { type = NavType.StringType; nullable = true; defaultValue = null },
                    ),
                    deepLinks = listOf(navDeepLink { uriPattern = "haul://review/{tokenAccount}/{action}?owner={owner}&network={network}" }),
                ) { entry ->
                    val tokenAccount = entry.arguments?.getString("tokenAccount").orEmpty()
                    val action = entry.arguments?.getString("action").orEmpty()
                    val originOwner = entry.arguments?.getString("owner")
                    val originNetwork = entry.arguments?.getString("network")
                    var actionConsumed by remember(tokenAccount, action, originOwner, originNetwork) { mutableStateOf(false) }
                    val scopeMatches = originOwner == null || (originOwner == state.connectedAddress && originNetwork == state.network)
                    LaunchedEffect(tokenAccount, action, originOwner, originNetwork, state.connectedAddress, state.network, state.inventory, state.isSessionVerified) {
                        if (originOwner != null && state.connectedAddress == null) return@LaunchedEffect
                        if (tokenAccount != "selection" && state.inventory != null && (!scopeMatches || state.inventory?.accounts?.none { it.tokenAccount == tokenAccount } == true)) {
                            if (!actionConsumed) {
                                actionConsumed = true
                                onClearReviewPlans()
                            }
                        } else if (!actionConsumed && scopeMatches && tokenAccount != "selection" && state.connectedAddress != null && state.isSessionVerified) {
                            val token = state.inventory?.accounts?.firstOrNull { it.tokenAccount == tokenAccount }
                            if (token != null) {
                                actionConsumed = true
                                when (action) {
                                    "sell" -> onPrepareSell(tokenAccount)
                                    "burn" -> onPrepareBurn(listOf(tokenAccount), token.balanceRaw != "0")
                                    "keep" -> Unit
                                }
                            }
                        }
                    }
                    val displayState = if (tokenAccount == "selection") state else state.copy(
                        burnPlan = state.burnPlan?.takeIf { action == "burn" && it.items.any { item -> item.tokenAccount == tokenAccount } },
                        sellPreparation = state.sellPreparation?.takeIf { action == "sell" && it.sourceTokenAccount == tokenAccount },
                    )
                    ReviewScreen(
                        state = displayState,
                        tokenAccount = tokenAccount,
                        action = action,
                        onSignBurn = onSignBurn,
                        onSignSell = onSignSell,
                        canConfirmKeep = scopeMatches,
                        onKeep = onKeep,
                        onBack = { navController.popBackStack() },
                        onReceipt = { navController.navigate(Routes.Receipt) },
                        onConnect = onConnect,
                    )
                }
                composable(Routes.Receipt) {
                    ReceiptScreen(
                        state = state,
                        onDone = {
                            onClearReceipt()
                            navController.navigate(Routes.Inbox) {
                                popUpTo(Routes.Inbox) { inclusive = true }
                            }
                        },
                    )
                }
            }
        }
    }
}
