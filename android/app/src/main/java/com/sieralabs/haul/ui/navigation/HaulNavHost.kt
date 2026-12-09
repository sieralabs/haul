package com.sieralabs.haul.ui.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.navDeepLink
import com.sieralabs.haul.HaulUiState
import com.sieralabs.haul.ui.components.HaulScreenBackground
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
    onSignBurn: () -> Unit,
    onSignSell: () -> Unit,
    onNetworkChange: (String) -> Unit,
    onWatch: (String?) -> Unit,
    onLoadGenesis: () -> Unit,
    onLoadSkr: () -> Unit,
) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    Scaffold(
        bottomBar = {
            NavigationBar {
                tabs.forEach { (route, label, short) ->
                    NavigationBarItem(
                        selected = currentRoute == route,
                        onClick = {
                            navController.navigate(route) {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Text(short) },
                        label = { Text(label) },
                        modifier = Modifier.semantics { contentDescription = "$label tab" },
                    )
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
                            navController.navigate("review/selection/burn")
                        },
                        onSell = { tokenAccount ->
                            onPrepareSell(tokenAccount)
                            navController.navigate("review/$tokenAccount/sell")
                        },
                        onNetworkChange = onNetworkChange,
                    )
                }
                composable(Routes.Genesis) { GenesisScreen(state, onLoadGenesis) }
                composable(Routes.Skr) { SkrScreen(state, onLoadSkr) }
                composable(Routes.Watch) { WatchScreen(state, onWatch) }
                composable(
                    route = Routes.Review,
                    deepLinks = listOf(navDeepLink { uriPattern = "haul://review/{tokenAccount}/{action}" }),
                ) { entry ->
                    val tokenAccount = entry.arguments?.getString("tokenAccount").orEmpty()
                    val action = entry.arguments?.getString("action").orEmpty()
                    LaunchedEffect(tokenAccount, action, state.connectedAddress) {
                        if (tokenAccount != "selection" && state.connectedAddress != null) {
                            when (action) {
                                "sell" -> onPrepareSell(tokenAccount)
                                "burn" -> {
                                    val token = state.inventory?.accounts?.firstOrNull { it.tokenAccount == tokenAccount }
                                    onPrepareBurn(listOf(tokenAccount), token?.balanceRaw != "0")
                                }
                                "keep" -> {
                                    val token = state.inventory?.accounts?.firstOrNull { it.tokenAccount == tokenAccount }
                                    if (token != null) onKeep(token.mint, true)
                                }
                            }
                        }
                    }
                    ReviewScreen(
                        state = state,
                        onSignBurn = onSignBurn,
                        onSignSell = onSignSell,
                        onBack = { navController.popBackStack() },
                        onReceipt = { navController.navigate(Routes.Receipt) },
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
