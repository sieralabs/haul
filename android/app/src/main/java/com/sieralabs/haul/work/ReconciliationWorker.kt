package com.sieralabs.haul.work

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
import com.sieralabs.haul.data.api.HaulApiClient
import kotlinx.coroutines.flow.first

class ReconciliationWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val repository = HaulRepository(applicationContext, HaulApiClient(BuildConfig.BACKEND_BASE_URL))
        val network = repository.network.first()
        val address = repository.lastActiveAddress.first() ?: repository.watchAddress.first() ?: return Result.success()
        val before = repository.cachedInventory(address, network)
        val after = runCatching { repository.refreshInventory(address, network, true) }.getOrNull() ?: return Result.retry()
        val beforeKeys = before?.inboundEvents?.map { "${it.signature}:${it.instructionIndex}:${it.tokenAccount}" }?.toSet() ?: emptySet()
        val fresh = after.inboundEvents.filterNot { "${it.signature}:${it.instructionIndex}:${it.tokenAccount}" in beforeKeys }
        if (fresh.isNotEmpty() && before != null) notifyArrival(fresh.first().tokenAccount, fresh.size)
        return Result.success()
    }

    private fun notifyArrival(tokenAccount: String, count: Int) {
        if (ContextCompat.checkSelfPermission(applicationContext, android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val base = Intent(Intent.ACTION_VIEW, Uri.parse("haul://review/$tokenAccount/burn"), applicationContext, com.sieralabs.haul.MainActivity::class.java)
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        fun actionIntent(action: String): PendingIntent {
            val intent = Intent(base).apply { data = Uri.parse("haul://review/$tokenAccount/$action") }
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
    }

    companion object {
        const val CHANNEL_ID = "wallet-arrivals"
    }
}
