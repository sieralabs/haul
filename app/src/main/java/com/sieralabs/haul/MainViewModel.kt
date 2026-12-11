package com.sieralabs.haul

import android.app.Application
import android.util.Base64
import androidx.activity.ComponentActivity
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewModelScope
import com.funkatronics.encoders.Base58
import com.sieralabs.haul.data.HaulRepository
import com.sieralabs.haul.data.ReceiptPipeline
import com.sieralabs.haul.data.api.ApiException
import com.sieralabs.haul.data.api.BurnClosePlanDto
import com.sieralabs.haul.data.api.GenesisLaneDto
import com.sieralabs.haul.data.api.HaulApiClient
import com.sieralabs.haul.data.api.InventoryResponseDto
import com.sieralabs.haul.data.api.ReceiptDto
import com.sieralabs.haul.data.api.ReceiptRequest
import com.sieralabs.haul.data.api.SellPreparationDto
import com.sieralabs.haul.data.api.SiwsVerifyRequest
import com.sieralabs.haul.data.api.SkrPanelDto
import com.solanamobile.seekerconnect.DappIdentity
import com.solanamobile.seekerconnect.SeekerConnect
import com.solanamobile.seekerconnect.SeekerConnectConfig
import com.solanamobile.seekerconnect.SeekerConnectException
import com.solanamobile.seekerconnect.SeekerSignInPayload
import com.solanamobile.seekerconnect.android.MwaSeekerLink
import com.solanamobile.seekerconnect.android.SharedPreferencesAuthorizationCache
import com.solanamobile.seekerconnect.compose.SeekerConnectDialogState
import java.io.IOException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class MainViewModel(application: Application) : AndroidViewModel(application) {
    val dialogs = SeekerConnectDialogState()
    private val repository = HaulRepository(application, HaulApiClient(BuildConfig.BACKEND_BASE_URL))
    private val receiptPipeline = ReceiptPipeline(repository)
    private val authCache = SharedPreferencesAuthorizationCache(application)
    private var seekerConnect = newSeekerConnect("mainnet")
    private var authorizationJob: Job? = null
    private var scopeGeneration = 0L
    private val recoveringReceipts = mutableSetOf<String>()
    private val receiptMutexes = mutableMapOf<String, Mutex>()
    private val scheduledReceiptRecoveries = mutableSetOf<String>()
    private val recoveryBackoffAttempts = mutableMapOf<String, Int>()
    private var preparationGeneration = 0L
    private val activeActionCounts = mutableMapOf<Long, Int>()

    private val _uiState = MutableStateFlow(HaulUiState())
    val uiState: StateFlow<HaulUiState> = _uiState.asStateFlow()

    init {
        observeAuthorization("mainnet")
        viewModelScope.launch {
            repository.network.distinctUntilChanged().collect { network ->
                if (network != _uiState.value.network) applyNetwork(network, persist = false)
            }
        }
        viewModelScope.launch {
            repository.watchAddress.collect { address ->
                val previousActive = _uiState.value.activeAddress
                _uiState.update { it.copy(watchAddress = address) }
                if (previousActive != _uiState.value.activeAddress) {
                    clearWalletScopedState()
                    if (address != null) refreshInventory()
                }
            }
        }
        viewModelScope.launch {
            repository.sessionToken.distinctUntilChanged().collect { token ->
                val expiresAt = repository.sessionExpiresAtMillis()
                if (token != null && (expiresAt == null || expiresAt <= System.currentTimeMillis())) {
                    repository.setSessionToken(null)
                    repository.restoreSessionToken(null)
                    _uiState.update { it.copy(isSessionVerified = false) }
                } else {
                    repository.restoreSessionToken(token)
                    _uiState.update { it.copy(isSessionVerified = token != null) }
                    if (token != null) repository.pendingReceiptRequests.first().forEach { request -> recoverPendingReceipt(request) }
                }
            }
        }
        viewModelScope.launch {
            repository.pendingReceiptRequests.collect { requests ->
                requests.forEach { request -> recoverPendingReceipt(request) }
            }
        }
        viewModelScope.launch {
            _uiState
                .map { it.activeAddress to it.network }
                .distinctUntilChanged()
                .collectLatest { (address, network) ->
                    _uiState.update {
                        it.copy(
                            receiptHistory = emptyList(),
                            allTimeReclaimedLamports = 0L,
                            allTimeAccountsClosed = 0,
                        )
                    }
                    if (address != null) {
                        combine(
                            repository.receiptHistory(address, network),
                            repository.receiptLedgerTotals(address, network),
                        ) { history, totals -> history to totals }.collect { (history, totals) ->
                            _uiState.update {
                                it.copy(
                                    receiptHistory = history,
                                    allTimeReclaimedLamports = totals.reclaimedLamports,
                                    allTimeAccountsClosed = totals.accountsClosed,
                                )
                            }
                        }
                    }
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
                val previousActive = _uiState.value.activeAddress
                repository.setLastActiveAddress(address)
                _uiState.update { it.copy(connectedAddress = address) }
                if (previousActive != _uiState.value.activeAddress) {
                    clearWalletScopedState()
                    if (address != null) refreshInventory()
                }
            }
            .launchIn(viewModelScope)
    }

    private fun recreateWalletClient(network: String) {
        seekerConnect = newSeekerConnect(network)
        observeAuthorization(network)
        viewModelScope.launch { seekerConnect.restore() }
    }

    private fun scopeKey(): String = "${_uiState.value.activeAddress ?: "none"}:${_uiState.value.network}"

    private fun isCurrentScope(generation: Long, key: String): Boolean =
        generation == scopeGeneration && key == scopeKey()

    private fun clearWalletScopedState() {
        scopeGeneration += 1
        _uiState.update {
            it.copy(
                isInventoryLoading = false,
                isActionLoading = false,
                inventory = null,
                genesis = null,
                skr = null,
                burnPlan = null,
                sellPreparation = null,
                receipt = null,
                receiptReviewSignature = null,
                error = null,
            )
        }
    }

    private fun applyNetwork(network: String, persist: Boolean) {
        if (persist) viewModelScope.launch { repository.setNetwork(network) }
        recreateWalletClient(network)
        scopeGeneration += 1
        _uiState.update {
            it.copy(
                network = network,
                connectedAddress = null,
                isInventoryLoading = false,
                isActionLoading = false,
                inventory = null,
                genesis = null,
                skr = null,
                burnPlan = null,
                sellPreparation = null,
                receipt = null,
                receiptReviewSignature = null,
                error = null,
            )
        }
        if (persist) viewModelScope.launch { repository.setSessionToken(null) }
        refreshInventory()
    }

    fun connect(host: ComponentActivity) = host.lifecycleScope.launch {
        performWallet {
            val authorization = seekerConnect.connect(host)
            val address = authorization.accounts.first().address
            val network = _uiState.value.network
            repository.setSessionToken(null)
            val nonce = repository.siwsNonce(address, network)
            val result = seekerConnect.signIn(
                host,
                SeekerSignInPayload(
                    domain = nonce.domain,
                    address = address,
                    statement = "Haul wallet verification",
                    uri = "https://${nonce.domain}",
                    version = "1",
                    chainId = "solana:$network",
                    nonce = nonce.nonce,
                    issuedAt = nonce.issuedAt,
                    expirationTime = nonce.expiresAt,
                ),
            )
            val verified = repository.siwsVerify(
                SiwsVerifyRequest(
                    nonce = nonce.nonce,
                    walletAddress = address,
                    signedMessageBase64 = Base64.encodeToString(result.signedMessage, Base64.NO_WRAP),
                    signatureBase64 = Base64.encodeToString(result.signature, Base64.NO_WRAP),
                ),
            )
            repository.setSessionToken(verified.sessionToken, verified.sessionExpiresAt)
            runCatching { repository.subscribeWebhook(address, network) }
            refreshInventory().join()
            "Wallet connected and verified"
        }
    }

    fun disconnect() = viewModelScope.launch {
        performWallet {
            seekerConnect.disconnect()
            repository.setSessionToken(null)
            repository.setLastActiveAddress(null)
            clearWalletScopedState()
            _uiState.update { it.copy(connectedAddress = null) }
            "Wallet disconnected"
        }
    }

    fun setWatchAddress(address: String?) = viewModelScope.launch {
        val normalized = address?.trim()?.takeIf { it.isNotEmpty() }
        repository.setWatchAddress(normalized)
        if (normalized == null) {
            clearWalletScopedState()
            _uiState.update { it.copy(watchAddress = null) }
        }
    }


    fun openMainnetDemoWallet() = viewModelScope.launch {
        if (_uiState.value.connectedAddress != null) {
            _uiState.update { it.copy(error = "Disconnect the connected wallet before opening the read-only demo wallet") }
            return@launch
        }
        val demo = "D2ehKLUQApN8ZxcANjwuTJC7bk7BMJn2voofXy17tCrs"
        repository.setNetwork("mainnet")
        if (_uiState.value.network != "mainnet") applyNetwork("mainnet", persist = false)
        repository.setWatchAddress(demo)
    }

    fun setNetwork(network: String) {
        if (network != _uiState.value.network) applyNetwork(network, persist = true)
    }

    fun refreshInventory() = viewModelScope.launch {
        val state = _uiState.value
        val address = state.activeAddress ?: return@launch
        val generation = scopeGeneration
        val key = scopeKey()
        _uiState.update { it.copy(isInventoryLoading = true, error = null) }
        try {
            val result = repository.refreshInventoryDetailed(address, state.network, state.watchOnly)
            if (isCurrentScope(generation, key)) {
                val retainAuthenticatedInventory = result.fromCache && !state.watchOnly && state.connectedAddress != null
                _uiState.update {
                    it.copy(
                        inventory = if (retainAuthenticatedInventory && it.inventory != null) it.inventory else result.inventory,
                        isInventoryLoading = false,
                        error = if (retainAuthenticatedInventory) "Offline inventory is read-only until refresh succeeds; pinned-state protection was kept from the current session" else null,
                    )
                }
            }
        } catch (error: Exception) {
            if (isCurrentScope(generation, key)) {
                _uiState.update { it.copy(isInventoryLoading = false, error = error.userMessage()) }
            }
        }
    }

    fun loadOfflineInventory() = viewModelScope.launch {
        val state = _uiState.value
        val address = state.activeAddress ?: return@launch
        val generation = scopeGeneration
        val key = scopeKey()
        val cached = repository.cachedInventory(address, state.network)
        if (cached != null && isCurrentScope(generation, key)) _uiState.update { it.copy(inventory = cached) }
    }

    fun keep(mint: String, pinned: Boolean = true) = viewModelScope.launch {
        val address = _uiState.value.activeAddress ?: return@launch
        if (_uiState.value.watchOnly) {
            _uiState.update { it.copy(error = "Watch mode is read-only; connect the wallet before changing pins") }
            return@launch
        }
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
        if (!state.isSessionVerified) {
            _uiState.update { it.copy(error = "Verify the wallet with Sign-In-With-Solana before preparing transactions") }
            return@launch
        }
        val generation = scopeGeneration
        val key = scopeKey()
        val preparation = ++preparationGeneration
        _uiState.update { it.copy(burnPlan = null, sellPreparation = null, receipt = null, receiptReviewSignature = null) }
        performAction(generation, key) {
            val plan = repository.prepareBurnClose(owner, state.network, tokenAccounts, allowNonZeroBurn)
            if (!isCurrentScope(generation, key) || preparation != preparationGeneration) return@performAction null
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
        if (!state.isSessionVerified) {
            _uiState.update { it.copy(error = "Verify the wallet with Sign-In-With-Solana before preparing transactions") }
            return@launch
        }
        val token = state.inventory?.accounts?.firstOrNull { it.tokenAccount == tokenAccount } ?: return@launch
        if (state.network != "mainnet") {
            _uiState.update { it.copy(error = "Jupiter sell quotes are mainnet-only; devnet cleanup can close empty accounts") }
            return@launch
        }
        if (!token.isAssociatedTokenAccount) {
            _uiState.update { it.copy(error = "Selling this non-associated token account is disabled so Jupiter cannot spend the wrong holding") }
            return@launch
        }
        val generation = scopeGeneration
        val key = scopeKey()
        val preparationGenerationAtStart = ++preparationGeneration
        _uiState.update { it.copy(burnPlan = null, sellPreparation = null, receipt = null, receiptReviewSignature = null) }
        performAction(generation, key) {
            val preparation = repository.prepareSell(owner, state.network, token.mint, token.balanceRaw, token.tokenAccount)
            if (!isCurrentScope(generation, key) || preparationGenerationAtStart != preparationGeneration) return@performAction null
            _uiState.update { it.copy(sellPreparation = preparation, burnPlan = null) }
            "Review the Jupiter quote and minimum received before signing"
        }
    }

    private fun receiptMutex(signature: String): Mutex = synchronized(receiptMutexes) {
        receiptMutexes.getOrPut(signature) { Mutex() }
    }

    private fun shouldDisplayReceipt(signature: String): Boolean {
        val state = _uiState.value
        val selectedSignature = state.receiptReviewSignature ?: state.receipt?.signature
        return selectedSignature == null || selectedSignature == signature
    }

    private suspend fun persistReceiptAndMaintainRecovery(receipt: ReceiptDto, request: ReceiptRequest): ReceiptDto? {
        val acceptedReceipt = runCatching { repository.saveReceiptHistory(receipt) }.getOrNull()
        if (acceptedReceipt != null && acceptedReceipt.status != "pending" && acceptedReceipt.status != "expired" && (!acceptedReceipt.detailsRedacted || acceptedReceipt.status == "failed")) {
            repository.clearPendingRecovery(request.signature)
            recoveryBackoffAttempts.remove(request.signature)
        } else if (receipt.status != "pending" && receipt.status != "expired") {
            scheduleReceiptRecovery(request)
        }
        return acceptedReceipt
    }

    fun executeBurnPlan(host: ComponentActivity) = host.lifecycleScope.launch {
        val state = _uiState.value
        val plan = state.burnPlan ?: return@launch
        val owner = state.connectedAddress ?: return@launch
        val generation = scopeGeneration
        val key = scopeKey()
        performAction(generation, key) {
            val signed = signTransaction(host, plan.transactionBase64)
            val signature = signed.signature
            val request = ReceiptRequest(
                signature = signature,
                owner = owner,
                network = plan.network,
                action = "burn-close",
                accountsClosed = plan.items.map { it.tokenAccount },
                retainedHoldings = state.inventory?.accounts?.filter { account -> plan.items.none { it.tokenAccount == account.tokenAccount } }?.map { it.mint } ?: emptyList(),
                grossReclaimLamports = plan.grossReclaimLamports,
            )
            receiptMutex(signature).withLock {
                repository.savePendingRecovery(request, signed.transactionBase64)
                if (isCurrentScope(generation, key)) _uiState.update { it.copy(burnPlan = null, pendingReceiptSignature = signature, receiptReviewSignature = signature) }
                val submissionAccepted = receiptPipeline.submitSignedTransaction(owner, plan.network, signed.transactionBase64, signature)
                if (!submissionAccepted) throw IOException("Transaction expired before its first broadcast. Prepare and sign a fresh cleanup transaction.")
                val receipt = receiptPipeline.recordReceiptWithRetry(request)
                val reconciled = receiptPipeline.reconcileReceipt(receipt)
                val acceptedReceipt = persistReceiptAndMaintainRecovery(reconciled, request) ?: reconciled
                if (isCurrentScope(generation, key)) {
                    if (shouldDisplayReceipt(signature)) {
                        _uiState.update { it.copy(receipt = acceptedReceipt, pendingReceiptSignature = if (acceptedReceipt.status == "pending") signature else null) }
                    }
                    refreshInventory().join()
                }
                when (acceptedReceipt.status) {
                    "confirmed" -> "Cleanup confirmed: $signature"
                    "failed" -> "Cleanup transaction failed on-chain: $signature"
                    "expired" -> "Cleanup submission needs reconciliation: $signature"
                    else -> "Cleanup submitted; confirmation pending: $signature"
                }
            }
        }
    }

    fun executeSell(host: ComponentActivity) = host.lifecycleScope.launch {
        val state = _uiState.value
        val preparation = state.sellPreparation ?: return@launch
        val owner = state.connectedAddress ?: return@launch
        val generation = scopeGeneration
        val key = scopeKey()
        performAction(generation, key) {
            val signed = signTransaction(host, preparation.transactionBase64)
            val signature = signed.signature
            val request = ReceiptRequest(
                signature = signature,
                owner = owner,
                network = state.network,
                action = "sell",
                accountsClosed = emptyList(),
                retainedHoldings = listOf(preparation.quote.inputMint),
            )
            receiptMutex(signature).withLock {
                repository.savePendingRecovery(request, signed.transactionBase64)
                if (isCurrentScope(generation, key)) _uiState.update { it.copy(sellPreparation = null, pendingReceiptSignature = signature, receiptReviewSignature = signature) }
                val submissionAccepted = receiptPipeline.submitSignedTransaction(owner, state.network, signed.transactionBase64, signature)
                if (!submissionAccepted) throw IOException("Transaction expired before its first broadcast. Prepare and sign a fresh sell transaction.")
                val receipt = receiptPipeline.recordReceiptWithRetry(request)
                val reconciled = receiptPipeline.reconcileReceipt(receipt)
                val acceptedReceipt = persistReceiptAndMaintainRecovery(reconciled, request) ?: reconciled
                if (isCurrentScope(generation, key)) {
                    if (shouldDisplayReceipt(signature)) {
                        _uiState.update { it.copy(receipt = acceptedReceipt, pendingReceiptSignature = if (acceptedReceipt.status == "pending") signature else null) }
                    }
                    refreshInventory().join()
                }
                when (acceptedReceipt.status) {
                    "confirmed" -> "Sell confirmed: $signature"
                    "failed" -> "Sell transaction failed on-chain: $signature"
                    "expired" -> "Sell submission needs reconciliation: $signature"
                    else -> "Sell submitted; confirmation pending: $signature"
                }
            }
        }
    }

    fun loadGenesis() = viewModelScope.launch {
        val address = _uiState.value.activeAddress ?: return@launch
        val generation = scopeGeneration
        val key = scopeKey()
        performAction(generation, key) {
            val genesis = repository.genesis(address)
            if (!isCurrentScope(generation, key)) return@performAction null
            _uiState.update { it.copy(genesis = genesis) }
            null
        }
    }

    fun loadSkr() = viewModelScope.launch {
        val address = _uiState.value.activeAddress ?: return@launch
        val generation = scopeGeneration
        val key = scopeKey()
        performAction(generation, key) {
            val skr = repository.skr(address)
            if (!isCurrentScope(generation, key)) return@performAction null
            _uiState.update { it.copy(skr = skr) }
            null
        }
    }

    fun clearReviewPlans() = _uiState.update { it.copy(burnPlan = null, sellPreparation = null, receiptReviewSignature = null) }

    fun openHistoricalReceipt(receipt: ReceiptDto) = _uiState.update {
        it.copy(receipt = receipt, receiptReviewSignature = receipt.signature)
    }

    fun clearReceipt() = _uiState.update { it.copy(receipt = null, receiptReviewSignature = null) }

    fun clearMessage() = _uiState.update { it.copy(message = null, error = null) }

    private data class SignedTransactionPayload(val transactionBase64: String, val signature: String)

    private suspend fun signTransaction(host: ComponentActivity, transactionBase64: String): SignedTransactionPayload {
        val payload = Base64.decode(transactionBase64, Base64.DEFAULT)
        val signed = seekerConnect.signTransactions(host, listOf(payload)).first()
        val signature = if (signed.size > 65 && signed[0].toInt() == 1) {
            Base58.encodeToString(signed.copyOfRange(1, 65))
        } else {
            throw IOException("wallet returned a signed transaction without a readable signature")
        }
        return SignedTransactionPayload(Base64.encodeToString(signed, Base64.NO_WRAP), signature)
    }

    private fun scheduleReceiptRecovery(request: ReceiptRequest) {
        val nextAttempt = (recoveryBackoffAttempts[request.signature] ?: 0) + 1
        if (nextAttempt > 10 || !scheduledReceiptRecoveries.add(request.signature)) return
        recoveryBackoffAttempts[request.signature] = nextAttempt
        viewModelScope.launch {
            delay((30_000L * nextAttempt).coerceAtMost(5 * 60_000L))
            scheduledReceiptRecoveries.remove(request.signature)
            val stillPending = repository.pendingReceiptRequests.first().any { it.signature == request.signature }
            if (stillPending) recoverPendingReceipt(request)
        }
    }

    private suspend fun recoverPendingReceipt(request: ReceiptRequest) {
        if (!recoveringReceipts.add(request.signature)) return
        try {
            receiptMutex(request.signature).withLock {
                val submissionAccepted = repository.pendingSignedTransaction(request.signature)?.let { signedTransaction ->
                    runCatching { receiptPipeline.submitSignedTransaction(request.owner, request.network, signedTransaction, request.signature) }.getOrDefault(true)
                } != false
                val receipt = if (submissionAccepted) runCatching { receiptPipeline.recordReceiptWithRetry(request) }.getOrNull() else null
                if (!submissionAccepted) {
                    val state = _uiState.value
                    if (state.connectedAddress == request.owner && state.network == request.network) {
                        _uiState.update { it.copy(error = "Transaction expired before its first broadcast. Prepare and sign a fresh transaction.") }
                    }
                }
                if (receipt != null) {
                    val reconciled = receiptPipeline.reconcileReceipt(receipt)
                    val acceptedReceipt = persistReceiptAndMaintainRecovery(reconciled, request) ?: reconciled
                    if (acceptedReceipt.status == "pending" || acceptedReceipt.status == "expired") {
                        scheduleReceiptRecovery(request)
                    }
                    val state = _uiState.value
                    if (state.connectedAddress == request.owner && state.network == request.network && shouldDisplayReceipt(request.signature)) {
                        _uiState.update { it.copy(receipt = acceptedReceipt, pendingReceiptSignature = if (acceptedReceipt.status == "pending") request.signature else null) }
                    }
                }
            }
        } finally {
            recoveringReceipts.remove(request.signature)
        }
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

    private suspend fun performAction(generation: Long? = null, key: String? = null, action: suspend () -> String?) {
        fun appliesToCurrentScope() = generation == null || key == null || isCurrentScope(generation, key)
        val actionGeneration = generation ?: scopeGeneration
        activeActionCounts[actionGeneration] = (activeActionCounts[actionGeneration] ?: 0) + 1
        _uiState.update { it.copy(isActionLoading = true, message = null, error = null) }
        try {
            val message = action()
            if (appliesToCurrentScope()) _uiState.update { it.copy(message = message) }
        } catch (error: Exception) {
            if (appliesToCurrentScope()) {
                val message = error.userMessage()
                val apiCode = (error as? ApiException)?.code
                if (apiCode in setOf("SIWS_REQUIRED", "SESSION_WALLET_MISMATCH", "SESSION_NETWORK_MISMATCH") || message.contains("session", ignoreCase = true) && message.contains("match", ignoreCase = true)) {
                    repository.setSessionToken(null)
                    _uiState.update { it.copy(isSessionVerified = false, error = "Wallet verification expired or changed. Tap Verify, then retry the action.") }
                } else {
                    _uiState.update { it.copy(error = message) }
                }
            }
        } finally {
            val remaining = ((activeActionCounts[actionGeneration] ?: 1) - 1).coerceAtLeast(0)
            if (remaining == 0) activeActionCounts.remove(actionGeneration) else activeActionCounts[actionGeneration] = remaining
            if (appliesToCurrentScope() && (activeActionCounts[scopeGeneration] ?: 0) == 0) _uiState.update { it.copy(isActionLoading = false) }
        }
    }

    private fun Exception.userMessage(): String = when (this) {
        is SeekerConnectException -> "Wallet error: ${code}"
        else -> message ?: "Unexpected error"
    }
}
