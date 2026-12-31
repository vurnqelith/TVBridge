package com.tvbridge.launcher.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Point
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import com.tvbridge.launcher.MainActivity
import com.tvbridge.launcher.R
import com.tvbridge.launcher.bridge.BridgeStateHolder
import com.tvbridge.launcher.data.OrientationMode
import com.tvbridge.launcher.data.PillarboxRatio
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Foreground service enforcing global and per-app screen orientation and OLED-black pillarbox
 * aspect framing via non-focusable, non-touchable WindowManager overlays (API 26–34).
 */
class OrientationOverlayService : Service() {

    companion object {
        const val CHANNEL_ID = "tvbridge_runtime_bridge"
        const val NOTIFICATION_ID = 4101

        const val ACTION_APPLY = "com.tvbridge.launcher.action.APPLY_ORIENTATION"
        const val ACTION_STOP = "com.tvbridge.launcher.action.STOP_ORIENTATION_SERVICE"

        const val EXTRA_ORIENTATION_MODE = "extra_orientation_mode"
        const val EXTRA_PILLARBOX_RATIO = "extra_pillarbox_ratio"
        const val EXTRA_APP_LABEL = "extra_app_label"

        fun applyOrientation(
            context: Context,
            mode: OrientationMode,
            ratio: PillarboxRatio = PillarboxRatio.RATIO_9_16,
            appLabel: String? = null
        ) {
            if (!Settings.canDrawOverlays(context)) return
            val intent = Intent(context, OrientationOverlayService::class.java).apply {
                action = ACTION_APPLY
                putExtra(EXTRA_ORIENTATION_MODE, mode.name)
                putExtra(EXTRA_PILLARBOX_RATIO, ratio.name)
                if (appLabel != null) putExtra(EXTRA_APP_LABEL, appLabel)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, OrientationOverlayService::class.java))
        }
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var windowManager: WindowManager

    private var orientationAnchorView: View? = null
    private var leftPillarboxView: View? = null
    private var rightPillarboxView: View? = null

    private var currentMode: OrientationMode = OrientationMode.APP_DEFAULT
    private var currentRatio: PillarboxRatio = PillarboxRatio.RATIO_9_16
    private var currentAppLabel: String? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        ensureNotificationChannel()
        startBridgeForeground(buildNotification("Ready — enforcing orientation profiles"))
        BridgeStateHolder.setOrientationServiceRunning(true)

        serviceScope.launch {
            BridgeStateHolder.state
                .map { Triple(it.orientationMode, it.pillarboxRatio, it.activeAppLabel) }
                .distinctUntilChanged()
                .collect { (mode, ratio, label) ->
                    currentMode = mode
                    currentRatio = ratio
                    currentAppLabel = label
                    applyOverlayState()
                    updateNotification()
                }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                removeAllOverlays()
                BridgeStateHolder.setOrientationMode(OrientationMode.APP_DEFAULT)
                BridgeStateHolder.setOrientationServiceRunning(false)
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }

            ACTION_APPLY -> {
                if (!Settings.canDrawOverlays(this)) {
                    stopSelf()
                    return START_NOT_STICKY
                }
                val modeName = intent.getStringExtra(EXTRA_ORIENTATION_MODE)
                val ratioName = intent.getStringExtra(EXTRA_PILLARBOX_RATIO)
                val label = intent.getStringExtra(EXTRA_APP_LABEL)

                val mode = modeName?.let {
                    runCatching { OrientationMode.valueOf(it) }.getOrNull()
                } ?: currentMode
                val ratio = ratioName?.let {
                    runCatching { PillarboxRatio.valueOf(it) }.getOrNull()
                } ?: currentRatio

                currentMode = mode
                currentRatio = ratio
                if (label != null) currentAppLabel = label

                BridgeStateHolder.setOrientationMode(mode, ratio)
                applyOverlayState()
                updateNotification()
            }
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        removeAllOverlays()
        BridgeStateHolder.setOrientationServiceRunning(false)
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun startBridgeForeground(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun applyOverlayState() {
        if (!Settings.canDrawOverlays(this)) {
            removeAllOverlays()
            return
        }

        val targetOrientation = when (currentMode) {
            OrientationMode.FORCE_LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
            OrientationMode.SENSOR_LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            OrientationMode.SMART_PORTRAIT_PILLARBOX -> ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
            OrientationMode.APP_DEFAULT -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }

        if (currentMode == OrientationMode.APP_DEFAULT) {
            removeOrientationAnchor()
            removePillarboxBars()
            return
        }

        updateOrientationAnchor(targetOrientation)

        if (currentMode == OrientationMode.SMART_PORTRAIT_PILLARBOX) {
            showOrUpdatePillarboxBars(currentRatio)
        } else {
            removePillarboxBars()
        }
    }

    private fun updateOrientationAnchor(screenOrientation: Int) {
        val params = WindowManager.LayoutParams(
            0,
            0,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            this.screenOrientation = screenOrientation
        }

        val existing = orientationAnchorView
        if (existing == null) {
            val view = View(this).apply {
                setBackgroundColor(Color.TRANSPARENT)
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }
            runCatching {
                windowManager.addView(view, params)
                orientationAnchorView = view
            }
        } else {
            runCatching {
                windowManager.updateViewLayout(existing, params)
            }
        }
    }

    private fun showOrUpdatePillarboxBars(ratio: PillarboxRatio) {
        val (screenW, screenH) = getRealDisplaySize()
        val landscapeW = maxOf(screenW, screenH)
        val landscapeH = minOf(screenW, screenH)

        // Centered portrait frame width for the requested aspect ratio (9:16 or 10:16)
        val desiredCenterWidth = (landscapeH * (ratio.aspectWidth / ratio.aspectHeight)).roundToInt()
            .coerceIn((landscapeW * 0.25f).roundToInt(), (landscapeW * 0.85f).roundToInt())
        val barWidth = ((landscapeW - desiredCenterWidth) / 2f).roundToInt().coerceAtLeast(0)

        if (barWidth <= 0) {
            removePillarboxBars()
            return
        }

        val commonFlags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
            WindowManager.LayoutParams.FLAG_FULLSCREEN

        val leftParams = WindowManager.LayoutParams(
            barWidth,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            commonFlags,
            PixelFormat.OPAQUE
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 0
            y = 0
        }

        val rightParams = WindowManager.LayoutParams(
            barWidth,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            commonFlags,
            PixelFormat.OPAQUE
        ).apply {
            gravity = Gravity.TOP or Gravity.END
            x = 0
            y = 0
        }

        if (leftPillarboxView == null) {
            leftPillarboxView = createPillarboxView(isLeftBar = true)
            runCatching { windowManager.addView(leftPillarboxView, leftParams) }
        } else {
            runCatching { windowManager.updateViewLayout(leftPillarboxView, leftParams) }
        }

        if (rightPillarboxView == null) {
            rightPillarboxView = createPillarboxView(isLeftBar = false)
            runCatching { windowManager.addView(rightPillarboxView, rightParams) }
        } else {
            runCatching { windowManager.updateViewLayout(rightPillarboxView, rightParams) }
        }
    }

    private fun createPillarboxView(isLeftBar: Boolean): View {
        // Pure OLED-black frame container with a subtle 1dp dark slate hairline along the inner edge
        return android.widget.FrameLayout(this).apply {
            setBackgroundColor(Color.BLACK)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            val hairline = View(context).apply {
                setBackgroundColor(Color.parseColor("#242C3D"))
            }
            val lp = android.widget.FrameLayout.LayoutParams(
                2,
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
                if (isLeftBar) Gravity.END else Gravity.START
            )
            addView(hairline, lp)
        }
    }

    private fun removeOrientationAnchor() {
        orientationAnchorView?.let { view ->
            runCatching { windowManager.removeView(view) }
            orientationAnchorView = null
        }
    }

    private fun removePillarboxBars() {
        leftPillarboxView?.let { view ->
            runCatching { windowManager.removeView(view) }
            leftPillarboxView = null
        }
        rightPillarboxView?.let { view ->
            runCatching { windowManager.removeView(view) }
            rightPillarboxView = null
        }
    }

    private fun removeAllOverlays() {
        removeOrientationAnchor()
        removePillarboxBars()
    }

    private fun getRealDisplaySize(): Pair<Int, Int> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = windowManager.currentWindowMetrics.bounds
            bounds.width() to bounds.height()
        } else {
            @Suppress("DEPRECATION")
            val point = Point()
            @Suppress("DEPRECATION")
            windowManager.defaultDisplay.getRealSize(point)
            point.x to point.y
        }
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java) ?: return
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notification_channel_bridge_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notification_channel_bridge_desc)
                setShowBadge(false)
            }
            manager.createNotificationChannel(channel)
        }
    }

    private fun updateNotification() {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val labelPrefix = currentAppLabel?.let { "$it • " } ?: ""
        val modeDesc = if (currentMode == OrientationMode.SMART_PORTRAIT_PILLARBOX) {
            "${currentMode.label} (${currentRatio.label})"
        } else {
            currentMode.label
        }
        manager.notify(NOTIFICATION_ID, buildNotification("$labelPrefix$modeDesc"))
    }

    private fun buildNotification(contentText: String): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            this,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, OrientationOverlayService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPending = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(getString(R.string.notification_bridge_title))
            .setContentText(contentText)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openPending)
            .addAction(
                android.R.drawable.ic_menu_close_clear_cancel,
                getString(R.string.notification_bridge_stop),
                stopPending
            )
            .build()
    }
}
