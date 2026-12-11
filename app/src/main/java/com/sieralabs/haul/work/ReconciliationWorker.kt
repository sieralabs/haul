package com.sieralabs.haul.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.sieralabs.haul.BuildConfig
import com.sieralabs.haul.data.HaulRepository
import com.sieralabs.haul.data.ReceiptPipeline
import com.sieralabs.haul.data.api.HaulApiClient
import com.sieralabs.haul.data.api.InboundEventDto
import kotlinx.coroutines.flow.first

class ReconciliationWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val repository = HaulRepository(applicationContext, HaulApiClient(BuildConfig.BACKEND_BASE_URL))
        repository.restoreSessionToken(repository.sessionToken.first())
        runCatching { repository.restoreReceiptHistoryBackup() }
        val receiptPipeline = ReceiptPipeline(repository)
        val network = repository.network.first()
        repository.pendingReceiptRequests.first().filter { it.network == network }.forEach { request ->
            val submissionAccepted = repository.pendingSignedTransaction(request.signature)?.let { signedTransaction ->
                runCatching { receiptPipeline.submitSignedTransaction(request.owner, request.network, signedTransaction, request.signature) }.getOrDefault(true)
            } != false
            val receipt = if (submissionAccepted) runCatching { receiptPipeline.recordReceiptWithRetry(request) }.getOrNull() else null
            if (receipt != null) {
                val reconciled = receiptPipeline.reconcileReceipt(receipt)
                val acceptedReceipt = runCatching { repository.saveReceiptHistory(reconciled) }.getOrNull()
                if (acceptedReceipt != null && acceptedReceipt.status != "pending" && acceptedReceipt.status != "expired" && (!acceptedReceipt.detailsRedacted || acceptedReceipt.status == "failed")) {
                    repository.clearPendingRecovery(request.signature)
                }
            }
        }
        val address = repository.lastActiveAddress.first() ?: repository.watchAddress.first() ?: return Result.success()
        fun eventKey(event: InboundEventDto) = "${event.signature}:${event.instructionIndex}:${event.tokenAccount}"
        val cachedBeforeRefresh = repository.cachedInventory(address, network)
        if (repository.notificationCursor(address, network) == null && cachedBeforeRefresh != null) {
            val baselineKeys = cachedBeforeRefresh.inboundEvents.map(::eventKey).toSet()
            repository.saveNotificationCursor(address, network, baselineKeys)
        }
        val after = runCatching { repository.refreshInventory(address, network, true) }.getOrNull() ?: return Result.retry()
        val currentKeys = after.inboundEvents.map(::eventKey).toSet()
        val cursor = repository.notificationCursor(address, network)
        if (cursor == null) {
            if (cachedBeforeRefresh == null) {
                repository.saveNotificationCursor(address, network, currentKeys)
                return Result.success()
            }
            val baselineKeys = cachedBeforeRefresh.inboundEvents.map(::eventKey).toSet()
            val freshSinceBaseline = after.inboundEvents.filterNot { eventKey(it) in baselineKeys }
            if (freshSinceBaseline.isNotEmpty() && ArrivalNotificationHelper.showArrivalNotification(
                    applicationContext,
                    freshSinceBaseline.first().tokenAccount,
                    freshSinceBaseline.size,
                    address,
                    network,
                )
            ) {
                repository.saveNotificationCursor(address, network, currentKeys)
            } else if (freshSinceBaseline.isEmpty()) {
                repository.saveNotificationCursor(address, network, currentKeys)
            }
            return Result.success()
        }
        val fresh = after.inboundEvents.filterNot { eventKey(it) in cursor }
        if (fresh.isNotEmpty() && ArrivalNotificationHelper.showArrivalNotification(
                applicationContext,
                fresh.first().tokenAccount,
                fresh.size,
                address,
                network,
            )
        ) {
            repository.saveNotificationCursor(address, network, currentKeys)
        }
        return Result.success()
    }

    companion object {
        const val CHANNEL_ID = ArrivalNotificationHelper.CHANNEL_ID
    }
}
