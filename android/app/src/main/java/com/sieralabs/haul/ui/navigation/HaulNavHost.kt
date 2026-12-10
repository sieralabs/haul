package com.sieralabs.haul.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.NavType
import androidx.navigation.navArgument
import androidx.navigation.navDeepLink
import com.sieralabs.haul.HaulUiState
import com.sieralabs.haul.ui.components.HaulScreenBackground
import com.sieralabs.haul.ui.theme.Gold400
import com.sieralabs.haul.ui.theme.Ink900
import com.sieralabs.haul.ui.theme.Mint400
import com.sieralabs.haul.ui.theme.TextMuted
import com.sieralabs.haul.ui.theme.TextSecondary
import com.sieralabs.haul.ui.screens.GenesisScreen
import com.sieralabs.haul.ui.screens.InboxScreen
import com.sieralabs.haul.ui.screens.ReceiptScreen
import com.sieralabs.haul.ui.screens.ReviewScreen
import com.sieralabs.haul.ui.screens.SkrScreen
import com.sieralabs.haul.ui.screens.WatchScreen

object Routes {
    const val Inbox = "inbox"
    const val Genesis = "genesis"
    const val Skr = "skr"
    const val Watch = "watch"
    const val Review = "review/{tokenAccount}/{action}"
    const val Receipt = "receipt"
}

private val tabs = listOf(
    Triple(Routes.Inbox, "Inbox", "IN"),
    Triple(Routes.Genesis, "Genesis", "GT"),
    Triple(Routes.Skr, "SKR", "SK"),
    Triple(Routes.Watch, "Watch", "WA"),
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
) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    Scaffold(
        bottomBar = {
            Surface(color = Ink900.copy(alpha = 0.96f), tonalElevation = 8.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    tabs.forEach { (route, label, short) ->
                        val selected = currentRoute == route
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(18.dp))
                                .clickable {
                                    navController.navigate(route) {
                                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                                .padding(horizontal = 14.dp, vertical = 4.dp)
                                .semantics { contentDescription = "$label tab" },
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(if (selected) Mint400.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.04f))
                                    .border(1.dp, if (selected) Mint400.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.06f), CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(short, color = if (selected) Mint400 else TextSecondary, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                            }
                            Text(label, color = if (selected) Gold400 else TextMuted, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        },
    ) { padding ->
        HaulScreenBackground {
            NavHost(navController = navController, startDestination = Routes.Inbox, modifier = Modifier.padding(padding)) {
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
                            if (state.connectedAddress != null && state.isSessionVerified) navController.navigate("review/selection/burn")
                        },
                        onSell = { tokenAccount ->
                            navController.navigate("review/$tokenAccount/sell")
                        },
                        onNetworkChange = onNetworkChange,
                    )
                }
                composable(Routes.Genesis) { GenesisScreen(state, onLoadGenesis) }
                composable(Routes.Skr) { SkrScreen(state, onLoadSkr) }
                composable(Routes.Watch) { WatchScreen(state, onWatch, onOpenDemo) }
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
