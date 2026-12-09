package com.sieralabs.haul

import android.app.Application
import android.util.Base64
import androidx.activity.ComponentActivity
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewModelScope
import com.funkatronics.encoders.Base58
import com.sieralabs.haul.data.HaulRepository
import com.sieralabs.haul.data.api.BurnClosePlanDto
import com.sieralabs.haul.data.api.GenesisLaneDto
import com.sieralabs.haul.data.api.HaulApiClient
import com.sieralabs.haul.data.api.InventoryResponseDto
import com.sieralabs.haul.data.api.ReceiptDto
import com.sieralabs.haul.data.api.ReceiptRequest
import com.sieralabs.haul.data.api.SellPreparationDto
import com.sieralabs.haul.data.api.SkrPanelDto
import com.solanamobile.seekerconnect.DappIdentity
import com.solanamobile.seekerconnect.SeekerConnect
import com.solanamobile.seekerconnect.SeekerConnectConfig
import com.solanamobile.seekerconnect.SeekerConnectException
import com.solanamobile.seekerconnect.android.MwaSeekerLink
import com.solanamobile.seekerconnect.android.SharedPreferencesAuthorizationCache
import com.solanamobile.seekerconnect.compose.SeekerConnectDialogState
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay

data class HaulUiState(
    val connectedAddress: String? = null,
    val watchAddress: String? = null,
    val network: String = "mainnet",
    val inventory: InventoryResponseDto? = null,
    val genesis: GenesisLaneDto? = null,
    val skr: SkrPanelDto? = null,
    val burnPlan: BurnClosePlanDto? = null,
    val sellPreparation: SellPreparationDto? = null,
    val receipt: ReceiptDto? = null,
    val isWalletLoading: Boolean = false,
    val isInventoryLoading: Boolean = false,
    val isActionLoading: Boolean = false,
    val message: String? = null,
    val error: String? = null,
) {
    val activeAddress: String? get() = connectedAddress ?: watchAddress
    val watchOnly: Boolean get() = connectedAddress == null && watchAddress != null
}

class MainViewModel(application: Application) : AndroidViewModel(application) {
    val dialogs = SeekerConnectDialogState()
    private val repository = HaulRepository(application, HaulApiClient(BuildConfig.BACKEND_BASE_URL))
    private val authCache = SharedPreferencesAuthorizationCache(application)
    private var seekerConnect = newSeekerConnect("mainnet")
    private var authorizationJob: Job? = null

    private val _uiState = MutableStateFlow(HaulUiState())
    val uiState: StateFlow<HaulUiState> = _uiState.asStateFlow()

    init {
        observeAuthorization("mainnet")
        viewModelScope.launch {
            repository.network.distinctUntilChanged().collect { network ->
                if (network != _uiState.value.network) {
                    recreateWalletClient(network)
                }
                _uiState.update { it.copy(network = network) }
            }
        }
        viewModelScope.launch {
            repository.watchAddress.collect { address ->
                _uiState.update { it.copy(watchAddress = address) }
                if (address != null && _uiState.value.connectedAddress == null) refreshInventory()
            }
        }
        viewModelScope.launch { seekerConnect.restore() }
    }

    private fun newSeekerConnect(network: String): SeekerConnect<ComponentActivity> {
        val chain = if (network == "devnet") "solana:devnet" else "solana:mainnet"
        return SeekerConnect(
            SeekerConnectConfig(
                identity = DappIdentity("Haul", "https://haul.sieralabs.com", "favicon.ico"),
                chain = chain,
            ),
            MwaSeekerLink(getApplication()),
            authCache,
            dialogs,
        )
    }

    private fun observeAuthorization(network: String) {
        authorizationJob?.cancel()
        authorizationJob = seekerConnect.authorization
            .onEach { authorization ->
                val address = authorization?.accounts?.first()?.address
                repository.setLastActiveAddress(address)
                _uiState.update { it.copy(connectedAddress = address) }
                if (address != null) refreshInventory()
            }
            .launchIn(viewModelScope)
    }

    private fun recreateWalletClient(network: String) {
        seekerConnect = newSeekerConnect(network)
        observeAuthorization(network)
        viewModelScope.launch { seekerConnect.restore() }
    }

    fun connect(host: ComponentActivity) = host.lifecycleScope.launch {
        performWallet {
            seekerConnect.connect(host)
            "Wallet connected"
        }
    }

    fun disconnect() = viewModelScope.launch {
        performWallet {
            seekerConnect.disconnect()
            "Wallet disconnected"
        }
    }

    fun setWatchAddress(address: String?) = viewModelScope.launch {
        repository.setWatchAddress(address?.trim()?.takeIf { it.isNotEmpty() })
        refreshInventory()
    }

    fun setNetwork(network: String) = viewModelScope.launch {
        repository.setNetwork(network)
        recreateWalletClient(network)
        _uiState.update { it.copy(network = network, connectedAddress = null, inventory = null, burnPlan = null, sellPreparation = null, receipt = null) }
        refreshInventory()
    }

    fun refreshInventory() = viewModelScope.launch {
        val state = _uiState.value
        val address = state.activeAddress ?: return@launch
        _uiState.update { it.copy(isInventoryLoading = true, error = null) }
        try {
            val inventory = repository.refreshInventory(address, state.network, state.watchOnly)
            _uiState.update { it.copy(inventory = inventory, isInventoryLoading = false, error = null) }
        } catch (error: Exception) {
            _uiState.update { it.copy(isInventoryLoading = false, error = error.userMessage()) }
        }
    }

    fun loadOfflineInventory() = viewModelScope.launch {
        val state = _uiState.value
        val address = state.activeAddress ?: return@launch
        val cached = repository.cachedInventory(address, state.network)
        if (cached != null) _uiState.update { it.copy(inventory = cached) }
    }

    fun keep(mint: String, pinned: Boolean = true) = viewModelScope.launch {
        val address = _uiState.value.activeAddress ?: return@launch
        performAction {
            repository.setPin(address, mint, pinned)
            refreshInventory().join()
            if (pinned) "Holding pinned; excluded from future burn suggestions" else "Holding unpinned"
        }
    }

    fun prepareBurnClose(tokenAccounts: List<String>, allowNonZeroBurn: Boolean) = viewModelScope.launch {
        val state = _uiState.value
        val owner = state.connectedAddress ?: run {
            _uiState.update { it.copy(error = "Connect a wallet before signing") }
            return@launch
        }
        _uiState.update { it.copy(burnPlan = null, sellPreparation = null, receipt = null) }
        performAction {
            val plan = repository.prepareBurnClose(owner, state.network, tokenAccounts, allowNonZeroBurn)
            _uiState.update { it.copy(burnPlan = plan, sellPreparation = null) }
            "Review the exact fee and expected net SOL before signing"
        }
    }

    fun prepareSell(tokenAccount: String) = viewModelScope.launch {
        val state = _uiState.value
        val owner = state.connectedAddress ?: run {
            _uiState.update { it.copy(error = "Connect a wallet before signing") }
            return@launch
        }
        val token = state.inventory?.accounts?.firstOrNull { it.tokenAccount == tokenAccount } ?: return@launch
        if (!token.jupiterRoute.available) {
            _uiState.update { it.copy(error = "No Jupiter route exists for this exact size; the token stays unselected") }
            return@launch
        }
        _uiState.update { it.copy(burnPlan = null, sellPreparation = null, receipt = null) }
        performAction {
            val preparation = repository.prepareSell(owner, token.mint, token.balanceRaw)
            _uiState.update { it.copy(sellPreparation = preparation, burnPlan = null) }
            "Review the Jupiter quote and minimum received before signing"
        }
    }

    fun executeBurnPlan(host: ComponentActivity) = host.lifecycleScope.launch {
        val state = _uiState.value
        val plan = state.burnPlan ?: return@launch
        val owner = state.connectedAddress ?: return@launch
        performAction {
            val signature = signAndSend(host, plan.transactionBase64)
            val receipt = repository.recordReceipt(
                ReceiptRequest(
                    signature = signature,
                    owner = owner,
                    network = plan.network,
                    action = "burn-close",
                    accountsClosed = plan.items.map { it.tokenAccount },
                    retainedHoldings = state.inventory?.accounts?.filter { account -> plan.items.none { it.tokenAccount == account.tokenAccount } }?.map { it.mint } ?: emptyList(),
                    grossReclaimLamports = plan.grossReclaimLamports,
                ),
            )
            val reconciled = reconcileReceipt(receipt)
            _uiState.update { it.copy(receipt = reconciled, burnPlan = null) }
            refreshInventory().join()
            "Cleanup confirmed: $signature"
        }
    }

    fun executeSell(host: ComponentActivity) = host.lifecycleScope.launch {
        val state = _uiState.value
        val preparation = state.sellPreparation ?: return@launch
        val owner = state.connectedAddress ?: return@launch
        performAction {
            val signature = signAndSend(host, preparation.transactionBase64)
            val receipt = repository.recordReceipt(
                ReceiptRequest(
                    signature = signature,
                    owner = owner,
                    network = state.network,
                    action = "sell",
                    accountsClosed = emptyList(),
                    retainedHoldings = listOf(preparation.quote.inputMint),
                ),
            )
            val reconciled = reconcileReceipt(receipt)
            _uiState.update { it.copy(receipt = reconciled, sellPreparation = null) }
            refreshInventory().join()
            "Sell confirmed: $signature"
        }
    }

    fun loadGenesis() = viewModelScope.launch {
        val address = _uiState.value.activeAddress ?: return@launch
        performAction {
            val genesis = repository.genesis(address)
            _uiState.update { it.copy(genesis = genesis) }
            null
        }
    }

    fun loadSkr() = viewModelScope.launch {
        val address = _uiState.value.activeAddress ?: return@launch
        performAction {
            val skr = repository.skr(address)
            _uiState.update { it.copy(skr = skr) }
            null
        }
    }

    fun clearReceipt() = _uiState.update { it.copy(receipt = null) }

    private suspend fun reconcileReceipt(initial: ReceiptDto): ReceiptDto {
        var receipt = initial
        repeat(8) {
            if (receipt.status != "pending") return receipt
            delay(2_000)
            receipt = runCatching {
                repository.refreshReceipt(receipt.signature, receipt.walletAddress, receipt.network)
            }.getOrDefault(receipt)
        }
        return receipt
    }

    fun clearMessage() = _uiState.update { it.copy(message = null, error = null) }

    private suspend fun signAndSend(host: ComponentActivity, transactionBase64: String): String {
        val payload = Base64.decode(transactionBase64, Base64.DEFAULT)
        val signatures = seekerConnect.signAndSendTransactions(host, listOf(payload))
        return Base58.encodeToString(signatures.first())
    }

    private suspend fun performWallet(action: suspend () -> String?) {
        _uiState.update { it.copy(isWalletLoading = true, message = null, error = null) }
        try {
            val message = action()
            _uiState.update { it.copy(message = message) }
        } catch (error: Exception) {
            _uiState.update { it.copy(error = error.userMessage()) }
        } finally {
            _uiState.update { it.copy(isWalletLoading = false) }
        }
    }

    private suspend fun performAction(action: suspend () -> String?) {
        _uiState.update { it.copy(isActionLoading = true, message = null, error = null) }
        try {
            val message = action()
            _uiState.update { it.copy(message = message) }
        } catch (error: Exception) {
            _uiState.update { it.copy(error = error.userMessage()) }
        } finally {
            _uiState.update { it.copy(isActionLoading = false) }
        }
    }

    private fun Exception.userMessage(): String = when (this) {
        is SeekerConnectException -> "Wallet error: ${code}"
        else -> message ?: "Unexpected error"
    }
}
