package com.sieralabs.haul

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.rememberNavController
import com.sieralabs.haul.ui.navigation.HaulNavHost
import com.sieralabs.haul.ui.theme.HaulTheme
import com.solanamobile.seekerconnect.compose.SeekerConnectDialogs

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        requestNotificationPermissionIfNeeded()
        setContent {
            HaulTheme {
                val viewModel: MainViewModel = viewModel()
                val state by viewModel.uiState.collectAsStateWithLifecycle()
                val navController = rememberNavController()
                HaulNavHost(
                    navController = navController,
                    state = state,
                    onConnect = { viewModel.connect(this) },
                    onDisconnect = { viewModel.disconnect() },
                    onRefresh = { viewModel.refreshInventory() },
                    onKeep = { mint, pinned -> viewModel.keep(mint, pinned) },
                    onPrepareBurn = { accounts, allowBurn -> viewModel.prepareBurnClose(accounts, allowBurn) },
                    onPrepareSell = { tokenAccount -> viewModel.prepareSell(tokenAccount) },
                    onClearReviewPlans = { viewModel.clearReviewPlans() },
                    onSignBurn = { viewModel.executeBurnPlan(this) },
                    onSignSell = { viewModel.executeSell(this) },
                    onNetworkChange = { viewModel.setNetwork(it) },
                    onWatch = { viewModel.setWatchAddress(it) },
                    onOpenDemo = { viewModel.openMainnetDemoWallet() },
                    onLoadGenesis = { viewModel.loadGenesis() },
                    onLoadSkr = { viewModel.loadSkr() },
                )
                SeekerConnectDialogs(viewModel.dialogs)
            }
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 42)
        }
    }
}
