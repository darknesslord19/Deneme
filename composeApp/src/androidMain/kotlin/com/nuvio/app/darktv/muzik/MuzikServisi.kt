package com.nuvio.app.darktv.muzik

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import com.nuvio.app.R

/** Müziğin ekran kapalıyken de sürmesini sağlayan servis ve oynatma bildirimi. */
class MuzikServisi : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val motor = MuzikMotoruAndroid.aktif?.takeIf { it.durum.value.parca != null }
        // Servis açıldıktan hemen sonra bildirim göstermek zorunludur, motor yoksa bile
        startForeground(BILDIRIM_NO, bildirim(this, motor))
        calisiyor = true
        if (motor == null) {
            stopSelf()
            return START_NOT_STICKY
        }
        when (intent?.action) {
            GERI -> motor.geri()
            DUR_DEVAM -> motor.durDevam()
            ILERI -> motor.ileri()
            KAPAT -> motor.kapat()
        }
        return START_NOT_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val motor = MuzikMotoruAndroid.aktif
        if (motor?.durum?.value?.caliyor != true) motor?.kapat() ?: stopSelf()
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        calisiyor = false
        super.onDestroy()
    }

    internal companion object {
        private const val BILDIRIM_NO = 7421
        private const val KANAL = "dark_mobil_muzik"
        private const val GERI = "com.nuvio.app.muzik.GERI"
        private const val DUR_DEVAM = "com.nuvio.app.muzik.DUR_DEVAM"
        private const val ILERI = "com.nuvio.app.muzik.ILERI"
        private const val KAPAT = "com.nuvio.app.muzik.KAPAT"
        private var calisiyor = false

        internal fun bildirimiYenile(context: Context, motor: MuzikMotoruAndroid) {
            if (!calisiyor) return
            runCatching {
                context.getSystemService(NotificationManager::class.java)?.notify(BILDIRIM_NO, bildirim(context, motor))
            }
        }

        private fun bildirim(context: Context, motor: MuzikMotoruAndroid?): Notification {
            val kurucu = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val kanal = NotificationChannel(KANAL, "Müzik", NotificationManager.IMPORTANCE_LOW).apply {
                    setShowBadge(false)
                    lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                }
                context.getSystemService(NotificationManager::class.java)?.createNotificationChannel(kanal)
                Notification.Builder(context, KANAL)
            } else {
                @Suppress("DEPRECATION")
                Notification.Builder(context)
            }
            kurucu.setSmallIcon(R.drawable.ic_notification_small)
                .setCategory(Notification.CATEGORY_TRANSPORT)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setOnlyAlertOnce(true)
                .setShowWhen(false)
                .setContentTitle("Müzik")
            val durum = motor?.durum?.value
            val parca = durum?.parca ?: return kurucu.build()
            context.packageManager.getLaunchIntentForPackage(context.packageName)?.let { acilis ->
                acilis.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                kurucu.setContentIntent(
                    PendingIntent.getActivity(context, 90, acilis, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE),
                )
            }
            val stil = Notification.MediaStyle().setShowActionsInCompactView(0, 1, 2)
            motor.belirtec?.let { stil.setMediaSession(it) }
            return kurucu
                .setContentTitle(durum.yayin ?: parca.ad)
                .setContentText(if (durum.yayin != null) parca.ad else parca.alt)
                .setLargeIcon(motor.kapakResmi)
                .setOngoing(durum.caliyor)
                .addAction(dugme(context, android.R.drawable.ic_media_previous, "Önceki", GERI, 91))
                .addAction(
                    if (durum.caliyor) {
                        dugme(context, android.R.drawable.ic_media_pause, "Duraklat", DUR_DEVAM, 92)
                    } else {
                        dugme(context, android.R.drawable.ic_media_play, "Çal", DUR_DEVAM, 92)
                    },
                )
                .addAction(dugme(context, android.R.drawable.ic_media_next, "Sonraki", ILERI, 93))
                .addAction(dugme(context, android.R.drawable.ic_menu_close_clear_cancel, "Kapat", KAPAT, 94))
                .setStyle(stil)
                .build()
        }

        @Suppress("DEPRECATION")
        private fun dugme(context: Context, simge: Int, ad: String, islem: String, no: Int): Notification.Action =
            Notification.Action.Builder(
                simge,
                ad,
                PendingIntent.getService(
                    context,
                    no,
                    Intent(context, MuzikServisi::class.java).setAction(islem),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                ),
            ).build()
    }
}
