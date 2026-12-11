package com.sieralabs.haul.work

import android.Manifest
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.sieralabs.haul.MainActivity
import com.sieralabs.haul.R

object ArrivalNotificationHelper {
    const val CHANNEL_ID = "wallet-arrivals"

    fun hasNotificationPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < 33) return true
        return ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    }

    /**
     * Posts a real Android notification with Keep, Sell, and Burn + Reclaim deep-link actions
     * that open Haul directly into ReviewScreen.
     */
    fun showArrivalNotification(
        context: Context,
        tokenAccount: String,
        count: Int,
        owner: String,
        network: String,
        titleOverride: String? = null,
        bodyOverride: String? = null,
        includeActions: Boolean = true,
    ): Boolean {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return false
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return false
        val systemManager = context.getSystemService(NotificationManager::class.java)
        val channel = systemManager?.getNotificationChannel(CHANNEL_ID)
        if (channel != null && channel.importance == NotificationManager.IMPORTANCE_NONE) return false

        val base = if (includeActions) {
            Intent(
                Intent.ACTION_VIEW,
                Uri.parse("haul://review/$tokenAccount/burn?owner=$owner&network=$network"),
                context,
                MainActivity::class.java,
            )
        } else {
            Intent(context, MainActivity::class.java)
        }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE

        fun actionIntent(action: String): PendingIntent {
            val intent = Intent(base).apply {
                data = Uri.parse("haul://review/$tokenAccount/$action?owner=$owner&network=$network")
            }
            return PendingIntent.getActivity(context, action.hashCode() + tokenAccount.hashCode(), intent, flags)
        }

        val open = PendingIntent.getActivity(context, tokenAccount.hashCode(), base, flags)
        val title = titleOverride ?: "$count new token arrival${if (count == 1) "" else "s"}"
        val body = bodyOverride ?: "Review live price, evidence, and reclaimable rent. Data by CoinGecko API."

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_haul_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(open)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
        if (includeActions) {
            builder
                .addAction(0, "Keep", actionIntent("keep"))
                .addAction(0, "Sell", actionIntent("sell"))
                .addAction(0, "Burn + Reclaim", actionIntent("burn"))
        }
        val notification = builder.build()

        NotificationManagerCompat.from(context).notify(tokenAccount.hashCode(), notification)
        return true
    }
}
