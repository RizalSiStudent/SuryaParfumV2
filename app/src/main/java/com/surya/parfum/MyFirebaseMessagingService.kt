package com.surya.parfum

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.RingtoneManager
import android.os.Build
import android.util.Log
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

class MyFirebaseMessagingService : FirebaseMessagingService() {

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        // Handle pesan FCM di sini.
        Log.d(TAG, "From: ${remoteMessage.from}")

        // Cek apakah pesan mengandung data payload (hanya untuk log).
        if (remoteMessage.data.isNotEmpty()) {
            Log.d(TAG, "Message data payload: ${remoteMessage.data}")
            // Handle data payload (opsional)
        }

        // Cek apakah pesan mengandung payload notifikasi.
        val notification = remoteMessage.notification
        if (notification != null) {
            Log.d(TAG, "Message Notification Body: ${notification.body}")
            sendNotification(notification.title ?: "Pemberitahuan", notification.body ?: "Anda memiliki pesan baru.")
        } else if (remoteMessage.data.isNotEmpty()) {
            // Fallback: Jika payload notifikasi kosong, gunakan data payload untuk title/body
            val title = remoteMessage.data["title"] ?: "Pemberitahuan"
            val body = remoteMessage.data["body"] ?: "Pesan baru diterima."
            sendNotification(title, body)
        }
    }

    override fun onNewToken(token: String) {
        // Log token agar mudah disalin dari Logcat
        Log.d(TAG, "Refreshed token: $token")
        Log.d("FCM_TOKEN", token) // Tag khusus agar mudah dicari
        sendRegistrationToServer(token)
    }

    private fun sendRegistrationToServer(token: String?) {
        // Implementasikan metode ini untuk mengirim token ke server aplikasi Anda.
        // Untuk aplikasi sederhana, Anda mungkin menyimpannya di Firestore di bawah dokumen pengguna.
    }

    private fun sendNotification(title: String, messageBody: String) {
        val intent = Intent(this, MainActivity::class.java)
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)

        // FLAG_IMMUTABLE diperlukan untuk Android 12+ (API 31+)
        val pendingIntent = PendingIntent.getActivity(
            this, 0 /* Request code */, intent,
            PendingIntent.FLAG_ONE_SHOT or PendingIntent.FLAG_IMMUTABLE
        )

        // Menggunakan ID string resource untuk konsistensi, atau fallback string jika resource tidak ditemukan
        val channelId = try {
            getString(R.string.default_notification_channel_id)
        } catch (e: Exception) {
            "fcm_default_channel"
        }

        val defaultSoundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)

        val notificationBuilder = NotificationCompat.Builder(this, channelId)
            .setSmallIcon(R.drawable.ic_notification) // Pastikan drawable ini ada
            .setContentTitle(title)
            .setContentText(messageBody)
            .setAutoCancel(true)
            .setSound(defaultSoundUri)
            .setContentIntent(pendingIntent)
            .setPriority(NotificationCompat.PRIORITY_HIGH) // Penting untuk notifikasi heads-up

        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        // Sejak Android Oreo channel notifikasi diperlukan.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "Channel Surya Parfum", // Nama channel yang terbaca user
                NotificationManager.IMPORTANCE_HIGH // Importance High untuk heads-up
            )
            notificationManager.createNotificationChannel(channel)
        }

        // Cek izin pada Android 13+ (Tiramisu)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ActivityCompat.checkSelfPermission(
                    this,
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                // Izin tidak diberikan, tidak bisa menampilkan notifikasi.
                // Log atau handle dengan baik. Idealnya izin diminta di Activity.
                Log.w(TAG, "Izin notifikasi tidak diberikan.")
                return
            }
        }

        notificationManager.notify(0 /* ID notifikasi */, notificationBuilder.build())
    }

    companion object {
        private const val TAG = "MyFirebaseMsgService"
    }
}