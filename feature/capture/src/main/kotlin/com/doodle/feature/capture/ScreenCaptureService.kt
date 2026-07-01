package com.doodle.feature.capture

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.IntentCompat
import com.doodle.core.common.Log
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * Foreground service that obtains and holds the [MediaProjection] granted by the
 * user (once, during onboarding) and hands it to the shared [CaptureController].
 * Its only job is to be the legitimate foreground host for screen capture —
 * frame grabbing itself lives in [CaptureController].
 *
 * The projection is held for the lifetime of the service so the volume-trigger
 * capture never re-prompts for consent.
 */
@AndroidEntryPoint
class ScreenCaptureService : Service() {

    @Inject lateinit var controller: CaptureController

    private var projection: MediaProjection? = null
    private val mainHandler = Handler(Looper.getMainLooper())

    private val projectionCallback = object : MediaProjection.Callback() {
        override fun onStop() {
            Log.i(TAG, "MediaProjection stopped by system/user")
            controller.onProjectionStopped()
            stopSelfSafely()
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopProjection()
                stopSelfSafely()
                return START_NOT_STICKY
            }
            ACTION_START -> startProjection(intent)
            else -> stopSelfSafely()
        }
        // Not sticky: a projection cannot be recreated without fresh user consent.
        return START_NOT_STICKY
    }

    private fun startProjection(intent: Intent) {
        startAsForeground()

        val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, RESULT_CANCELED_SENTINEL)
        val data = IntentCompat.getParcelableExtra(intent, EXTRA_DATA, Intent::class.java)
        if (resultCode == RESULT_CANCELED_SENTINEL || data == null) {
            Log.e(TAG, "Missing projection consent extras; stopping")
            stopSelfSafely()
            return
        }

        val manager = getSystemService(MediaProjectionManager::class.java)
        val newProjection = runCatching { manager.getMediaProjection(resultCode, data) }.getOrNull()
        if (newProjection == null) {
            Log.e(TAG, "getMediaProjection returned null")
            stopSelfSafely()
            return
        }

        // API 34 requires a callback to be registered before creating a VirtualDisplay.
        newProjection.registerCallback(projectionCallback, mainHandler)
        projection = newProjection
        controller.onProjectionReady(newProjection, readDisplayMetrics())
    }

    private fun startAsForeground() {
        ensureChannel()
        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Doodle assistant ready")
            .setContentText("Screen capture is available for creating doodles.")
            .setSmallIcon(android.R.drawable.ic_menu_edit)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()

        ServiceCompat.startForeground(
            this,
            NOTIFICATION_ID,
            notification,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
            } else {
                0
            },
        )
    }

    private fun readDisplayMetrics(): DisplayMetricsInfo {
        val wm = getSystemService(WindowManager::class.java)
        val bounds = wm.currentWindowMetrics.bounds
        return DisplayMetricsInfo(
            widthPx = bounds.width(),
            heightPx = bounds.height(),
            densityDpi = resources.configuration.densityDpi,
        )
    }

    private fun stopProjection() {
        projection?.let {
            runCatching { it.unregisterCallback(projectionCallback) }
            runCatching { it.stop() }
        }
        projection = null
        controller.onProjectionStopped()
    }

    private fun stopSelfSafely() {
        runCatching { ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE) }
        stopSelf()
    }

    private fun ensureChannel() {
        val nm = getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL_ID) == null) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Screen capture", NotificationManager.IMPORTANCE_LOW).apply {
                    description = "Keeps screen capture available for the doodle assistant."
                    setShowBadge(false)
                },
            )
        }
    }

    override fun onDestroy() {
        stopProjection()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "ScreenCaptureService"
        private const val CHANNEL_ID = "doodle_capture"
        private const val NOTIFICATION_ID = 4211
        private const val RESULT_CANCELED_SENTINEL = 0

        const val ACTION_START = "com.doodle.capture.START"
        const val ACTION_STOP = "com.doodle.capture.STOP"
        const val EXTRA_RESULT_CODE = "result_code"
        const val EXTRA_DATA = "result_data"

        /** Build the intent to start capture after the user grants the consent dialog. */
        fun startIntent(context: Context, resultCode: Int, data: Intent): Intent =
            Intent(context, ScreenCaptureService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_RESULT_CODE, resultCode)
                putExtra(EXTRA_DATA, data)
            }

        fun stopIntent(context: Context): Intent =
            Intent(context, ScreenCaptureService::class.java).apply { action = ACTION_STOP }
    }
}
