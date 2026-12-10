package com.sieralabs.haul

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.sieralabs.haul.work.ReconciliationWorker
import java.util.concurrent.TimeUnit

class HaulApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        val channel = NotificationChannel(
            ReconciliationWorker.CHANNEL_ID,
            "Wallet arrivals",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply { description = "Keep, Sell, or Burn + Reclaim actions for new token arrivals" }
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "haul-inbox-reconciliation",
            ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<ReconciliationWorker>(15, TimeUnit.MINUTES).build(),
        )
    }
}
