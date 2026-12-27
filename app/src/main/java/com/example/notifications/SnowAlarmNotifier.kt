package com.example.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.model.NotificationSoundOption

object SnowAlarmNotifier {
    private const val CHANNEL_BASE_ID = "snowtracker_alarm_"
    private const val NOTIFICATION_ID = 4207

    fun soundUriFor(option: NotificationSoundOption): Uri = when (option) {
        NotificationSoundOption.DEFAULT ->
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        NotificationSoundOption.WINTER_CHIME ->
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        NotificationSoundOption.GENTLE_FROST ->
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        NotificationSoundOption.STORM_SIREN ->
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
    }

    fun previewSound(context: Context, option: NotificationSoundOption) {
        try {
            val uri = soundUriFor(option)
            val ringtone = RingtoneManager.getRingtone(context.applicationContext, uri)
            ringtone?.play()
        } catch (_: Exception) {
            // Gracefully ignore preview playback issues on headless devices
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
    }

    fun sendConfirmedSnowAlert(
        context: Context,
        locationName: String,
        bodyText: String,
        soundOption: NotificationSoundOption,
    ): Boolean {
        if (!hasNotificationPermission(context)) return false

        val appCtx = context.applicationContext
        val channelId = "$CHANNEL_BASE_ID${soundOption.name.lowercase()}"
        val soundUri = soundUriFor(soundOption)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = appCtx.getSystemService(NotificationManager::class.java)
            val existing = manager.getNotificationChannel(channelId)
            if (existing == null) {
                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                val channel = NotificationChannel(
                    channelId,
                    "Snow Alarm (${soundOption.displayName})",
                    NotificationManager.IMPORTANCE_HIGH,
                ).apply {
                    description = "Confirmed snowfall alerts from live observations and SnowTracker Admin."
                    enableVibration(true)
                    setSound(soundUri, attrs)
                }
                manager.createNotificationChannel(channel)
            }
        }

        val intent = Intent(appCtx, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            appCtx,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val shortCity = locationName.substringBefore(",").trim().uppercase()
        val title = if (shortCity.isNotBlank()) "IT'S SNOWING IN $shortCity!" else "IT'S SNOWING IN SOPORE!"

        val notification = NotificationCompat.Builder(appCtx, channelId)
            .setSmallIcon(R.mipmap.ic_launcher_round)
            .setContentTitle(title)
            .setContentText(bodyText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bodyText))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setSound(soundUri)
            .setContentIntent(pendingIntent)
            .build()

        return try {
            NotificationManagerCompat.from(appCtx).notify(NOTIFICATION_ID, notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }
}
