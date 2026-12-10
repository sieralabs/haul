package com.sieralabs.haul.work

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.sieralabs.haul.BuildConfig
import com.sieralabs.haul.R
import com.sieralabs.haul.data.HaulRepository
import com.sieralabs.haul.data.ReceiptPipeline
import com.sieralabs.haul.data.api.HaulApiClient
import kotlinx.coroutines.flow.first

class ReconciliationWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val repository = HaulRepository(applicationContext, HaulApiClient(BuildConfig.BACKEND_BASE_URL))
        repository.restoreSessionToken(repository.sessionToken.first())
        val receiptPipeline = ReceiptPipeline(repository)
        val network = repository.network.first()
        repository.pendingReceiptRequests.first().filter { it.network == network }.forEach { request ->
            val submissionAccepted = repository.pendingSignedTransaction(request.signature)?.let { signedTransaction ->
                runCatching { receiptPipeline.submitSignedTransaction(request.owner, request.network, signedTransaction, request.signature) }.getOrDefault(true)
            } != false
            val receipt = if (submissionAccepted) runCatching { receiptPipeline.recordReceiptWithRetry(request) }.getOrNull() else null
            if (receipt != null) {
                val reconciled = receiptPipeline.reconcileReceipt(receipt)
                if (reconciled.status != "pending" && reconciled.status != "expired") {
                    repository.clearPendingRecovery(request.signature)
                }
            }
        }
        val address = repository.lastActiveAddress.first() ?: repository.watchAddress.first() ?: return Result.success()
        fun eventKey(event: com.sieralabs.haul.data.api.InboundEventDto) = "${event.signature}:${event.instructionIndex}:${event.tokenAccount}"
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
            if (freshSinceBaseline.isNotEmpty() && notifyArrival(freshSinceBaseline.first().tokenAccount, freshSinceBaseline.size, address, network)) {
                repository.saveNotificationCursor(address, network, currentKeys)
            } else if (freshSinceBaseline.isEmpty()) {
                repository.saveNotificationCursor(address, network, currentKeys)
            }
            return Result.success()
        }
        val fresh = after.inboundEvents.filterNot { eventKey(it) in cursor }
        if (fresh.isNotEmpty() && notifyArrival(fresh.first().tokenAccount, fresh.size, address, network)) {
            repository.saveNotificationCursor(address, network, currentKeys)
        }
        return Result.success()
    }

    private fun notifyArrival(tokenAccount: String, count: Int, owner: String, network: String): Boolean {
        if (ContextCompat.checkSelfPermission(applicationContext, android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return false
        if (!NotificationManagerCompat.from(applicationContext).areNotificationsEnabled()) return false
        val systemManager = applicationContext.getSystemService(NotificationManager::class.java)
        val channel = systemManager?.getNotificationChannel(CHANNEL_ID)
        if (channel != null && channel.importance == NotificationManager.IMPORTANCE_NONE) return false
        val base = Intent(Intent.ACTION_VIEW, Uri.parse("haul://review/$tokenAccount/burn?owner=$owner&network=$network"), applicationContext, com.sieralabs.haul.MainActivity::class.java)
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        fun actionIntent(action: String): PendingIntent {
            val intent = Intent(base).apply { data = Uri.parse("haul://review/$tokenAccount/$action?owner=$owner&network=$network") }
            return PendingIntent.getActivity(applicationContext, action.hashCode() + tokenAccount.hashCode(), intent, flags)
        }
        val open = PendingIntent.getActivity(applicationContext, tokenAccount.hashCode(), base, flags)
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("$count new token arrival${if (count == 1) "" else "s"}")
            .setContentText("Review live price, evidence, and reclaimable rent. Data by CoinGecko API.")
            .setContentIntent(open)
            .setAutoCancel(true)
            .addAction(0, "Keep", actionIntent("keep"))
            .addAction(0, "Sell", actionIntent("sell"))
            .addAction(0, "Burn + Reclaim", actionIntent("burn"))
            .build()
        NotificationManagerCompat.from(applicationContext).notify(tokenAccount.hashCode(), notification)
        return true
    }

    companion object {
        const val CHANNEL_ID = "wallet-arrivals"
    }
}
