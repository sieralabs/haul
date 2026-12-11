package com.sieralabs.haul

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.rememberNavController
import com.sieralabs.haul.ui.components.HaulLaunchSplashOverlay
import com.sieralabs.haul.ui.navigation.HaulNavHost
import com.sieralabs.haul.ui.theme.HaulTheme
import com.solanamobile.seekerconnect.compose.SeekerConnectDialogs

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        setContent {
            HaulTheme {
                val viewModel: MainViewModel = viewModel()
                val state by viewModel.uiState.collectAsStateWithLifecycle()
                val navController = rememberNavController()
                var showLaunchSplash by rememberSaveable { mutableStateOf(true) }

                Box(modifier = Modifier.fillMaxSize()) {
                    HaulNavHost(
                        navController = navController,
                        state = state,
                        onConnect = { viewModel.connect(this@MainActivity) },
                        onDisconnect = { viewModel.disconnect() },
                        onRefresh = { viewModel.refreshInventory() },
                        onKeep = { mint, pinned -> viewModel.keep(mint, pinned) },
                        onPrepareBurn = { accounts, allowBurn -> viewModel.prepareBurnClose(accounts, allowBurn) },
                        onPrepareSell = { tokenAccount -> viewModel.prepareSell(tokenAccount) },
                        onClearReviewPlans = { viewModel.clearReviewPlans() },
                        onSignBurn = { viewModel.executeBurnPlan(this@MainActivity) },
                        onSignSell = { viewModel.executeSell(this@MainActivity) },
                        onNetworkChange = { viewModel.setNetwork(it) },
                        onWatch = { viewModel.setWatchAddress(it) },
                        onOpenDemo = { viewModel.openMainnetDemoWallet() },
                        onLoadGenesis = { viewModel.loadGenesis() },
                        onLoadSkr = { viewModel.loadSkr() },
                        onOpenHistoricalReceipt = { receipt -> viewModel.openHistoricalReceipt(receipt) },
                        onClearReceipt = { viewModel.clearReceipt() },
                    )
                    SeekerConnectDialogs(viewModel.dialogs)
                    HaulLaunchSplashOverlay(
                        visible = showLaunchSplash,
                        onFinished = {
                            showLaunchSplash = false
                            requestNotificationPermissionIfNeeded()
                        },
                    )
                }
            }
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 42)
        }
    }
}
