package com.tvbridge.launcher.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Context
import android.graphics.Color
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Point
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.TextView
import com.tvbridge.launcher.bridge.BridgeStateHolder
import com.tvbridge.launcher.data.CursorSize
import com.tvbridge.launcher.data.ToggleHotkey
import com.tvbridge.launcher.ui.components.CursorOverlayView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * AccessibilityService providing:
 * 1. Remote D-Pad key interception (FLAG_REQUEST_FILTER_KEY_EVENTS) when Virtual Mouse Mode is active.
 * 2. Smooth hotkey toggle (Double-Tap Back <= 400ms and/or Long-Press Play/Pause 500ms).
 * 3. Hardware-accelerated cursor overlay via TYPE_ACCESSIBILITY_OVERLAY with 6s auto-hide.
 * 4. Physics-based cursor velocity acceleration + 4px fine single-tap nudging.
 * 5. Full GestureDescription dispatch: Tap, 600ms Long-Press, 350ms Swipe/Scroll, Pinch-to-Zoom.
 */
class TVMouseAccessibilityService : AccessibilityService() {

    companion object {
        private const val DOUBLE_BACK_WINDOW_MS = 400L
        private const val LONG_PLAY_PAUSE_MS = 500L
        private const val LONG_CENTER_PRESS_MS = 600L
        private const val FINE_TAP_STEP_PX = 4f
        private const val BASE_HOLD_SPEED_PX = 7.5f
        private const val MAX_HOLD_SPEED_PX = 34f
        private const val ACCEL_PER_TICK = 1.65f
        private const val TICK_INTERVAL_MS = 16L
        private const val EDGE_SCROLL_MARGIN_PX = 44f
        private const val EDGE_SCROLL_COOLDOWN_MS = 460L
        private const val SWIPE_DURATION_MS = 350L
        private const val PINCH_DURATION_MS = 380L
        private const val TOAST_DURATION_MS = 1900L

        @Volatile
        var isConnected: Boolean = false
            private set
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private lateinit var windowManager: WindowManager
    private var cursorView: CursorOverlayView? = null
    private var toastBadgeView: TextView? = null

    private var screenWidth = 1920f
    private var screenHeight = 1080f
    private var cursorX = 960f
    private var cursorY = 540f

    private var isMouseModeActive = false
    private var isScrollModifierHeld = false
    private var cursorSpeedMultiplier = 1.5f
    private var cursorSize = CursorSize.MEDIUM
    private var autoHideSeconds = 6
    private var edgeAutoScrollEnabled = true
    private var toggleHotkey = ToggleHotkey.BOTH

    // Movement loop state
    private val heldDirections = mutableSetOf<Int>()
    private var currentVelocity = 0f
    private var lastEdgeScrollMs = 0L

    // Hotkey tracking
    private var lastBackTapMs = 0L
    private var playPauseLongTriggered = false
    private var centerDownMs = 0L
    private var centerLongDispatched = false

    private val moveRunnable = object : Runnable {
        override fun run() {
            if (!isMouseModeActive || heldDirections.isEmpty()) {
                currentVelocity = 0f
                return
            }

            if (isScrollModifierHeld) {
                dispatchScrollFromDirections()
                mainHandler.postDelayed(this, EDGE_SCROLL_COOLDOWN_MS)
                return
            }

            currentVelocity = min(
                MAX_HOLD_SPEED_PX * cursorSpeedMultiplier,
                max(BASE_HOLD_SPEED_PX * cursorSpeedMultiplier, currentVelocity + ACCEL_PER_TICK * cursorSpeedMultiplier)
            )

            var dx = 0f
            var dy = 0f
            if (KeyEvent.KEYCODE_DPAD_LEFT in heldDirections) dx -= 1f
            if (KeyEvent.KEYCODE_DPAD_RIGHT in heldDirections) dx += 1f
            if (KeyEvent.KEYCODE_DPAD_UP in heldDirections) dy -= 1f
            if (KeyEvent.KEYCODE_DPAD_DOWN in heldDirections) dy += 1f

            val len = hypot(dx, dy)
            if (len > 0f) {
                moveCursorBy((dx / len) * currentVelocity, (dy / len) * currentVelocity)
            }

            mainHandler.postDelayed(this, TICK_INTERVAL_MS)
        }
    }

    private val autoHideRunnable = Runnable {
        cursorView?.isCursorVisible = false
    }

    private val hideToastRunnable = Runnable {
        toastBadgeView?.animate()?.alpha(0f)?.setDuration(180L)?.withEndAction {
            toastBadgeView?.visibility = View.GONE
        }?.start()
    }

    private val playPauseToggleRunnable = Runnable {
        playPauseLongTriggered = true
        toggleMouseMode()
    }

    private val centerLongPressRunnable = Runnable {
        if (isMouseModeActive) {
            centerLongDispatched = true
            dispatchLongPressGesture(cursorX, cursorY)
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        isConnected = true
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        refreshScreenBounds()
        cursorX = screenWidth / 2f
        cursorY = screenHeight / 2f

        setupOverlays()
        BridgeStateHolder.setAccessibilityServiceConnected(true)

        serviceScope.launch {
            BridgeStateHolder.state
                .collect { state ->
                    val previouslyActive = isMouseModeActive
                    cursorSpeedMultiplier = state.cursorSpeedMultiplier
                    cursorSize = state.cursorSize
                    autoHideSeconds = state.autoHideSeconds
                    edgeAutoScrollEnabled = state.edgeAutoScroll
                    toggleHotkey = state.toggleHotkey
                    isMouseModeActive = state.isVirtualMouseActive

                    cursorView?.cursorSize = cursorSize
                    cursorView?.isScrollMode = state.isScrollModeActive || isScrollModifierHeld

                    if (isMouseModeActive && !previouslyActive) {
                        showCursorAndResetTimer()
                        showToastBadge("Virtual Mouse ON • OK=Click • Hold Menu+D-Pad=Scroll")
                    } else if (!isMouseModeActive && previouslyActive) {
                        hideCursorImmediately()
                        heldDirections.clear()
                        isScrollModifierHeld = false
                        showToastBadge("Standard D-Pad Mode")
                    }
                }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Keep bounds up-to-date when orientation transitions occur
        if (event?.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            refreshScreenBounds()
        }
    }

    override fun onInterrupt() {
        heldDirections.clear()
        hideCursorImmediately()
    }

    override fun onDestroy() {
        isConnected = false
        BridgeStateHolder.setAccessibilityServiceConnected(false)
        mainHandler.removeCallbacksAndMessages(null)
        serviceScope.cancel()
        removeOverlays()
        super.onDestroy()
    }

    override fun onKeyEvent(event: KeyEvent): Boolean {
        val keyCode = event.keyCode
        val action = event.action

        // 1. Check configurable Mode Toggle Hotkeys
        if (handleModeToggleHotkey(event)) {
            return true
        }

        // 2. When in Standard D-Pad Mode, pass every key straight through untouched
        if (!isMouseModeActive) {
            return false
        }

        // 3. Scroll modifier key (Menu or Info)
        if (keyCode == KeyEvent.KEYCODE_MENU || keyCode == KeyEvent.KEYCODE_INFO) {
            if (action == KeyEvent.ACTION_DOWN) {
                isScrollModifierHeld = true
                cursorView?.isScrollMode = true
                BridgeStateHolder.setScrollModeActive(true)
                showCursorAndResetTimer()
                showToastBadge("Scroll Mode (D-Pad to swipe • Ch+/Ch- to zoom)")
            } else if (action == KeyEvent.ACTION_UP) {
                isScrollModifierHeld = false
                cursorView?.isScrollMode = false
                BridgeStateHolder.setScrollModeActive(false)
                resetAutoHideTimer()
            }
            return true
        }

        // 4. Pinch-to-Zoom shortcuts (Fast-Forward / Rewind OR Channel Up/Down while Menu held)
        if (action == KeyEvent.ACTION_DOWN) {
            when (keyCode) {
                KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> {
                    dispatchPinchZoom(zoomIn = true)
                    return true
                }
                KeyEvent.KEYCODE_MEDIA_REWIND -> {
                    dispatchPinchZoom(zoomIn = false)
                    return true
                }
                KeyEvent.KEYCODE_CHANNEL_UP -> if (isScrollModifierHeld) {
                    dispatchPinchZoom(zoomIn = true)
                    return true
                }
                KeyEvent.KEYCODE_CHANNEL_DOWN -> if (isScrollModifierHeld) {
                    dispatchPinchZoom(zoomIn = false)
                    return true
                }
            }
        }

        // 5. D-Pad Movement & Swipe Scrolling
        if (keyCode in listOf(
                KeyEvent.KEYCODE_DPAD_UP,
                KeyEvent.KEYCODE_DPAD_DOWN,
                KeyEvent.KEYCODE_DPAD_LEFT,
                KeyEvent.KEYCODE_DPAD_RIGHT
            )
        ) {
            when (action) {
                KeyEvent.ACTION_DOWN -> {
                    showCursorAndResetTimer()
                    val wasEmpty = heldDirections.isEmpty()
                    if (heldDirections.add(keyCode)) {
                        if (isScrollModifierHeld) {
                            dispatchSwipeForKey(keyCode)
                        } else {
                            // Single tap moves by exact 4px for fine button targeting
                            nudgeCursorForKey(keyCode, FINE_TAP_STEP_PX)
                        }
                        if (wasEmpty) {
                            currentVelocity = 0f
                            mainHandler.postDelayed(moveRunnable, 110L)
                        }
                    }
                }
                KeyEvent.ACTION_UP -> {
                    heldDirections.remove(keyCode)
                    if (heldDirections.isEmpty()) {
                        mainHandler.removeCallbacks(moveRunnable)
                        currentVelocity = 0f
                    }
                    resetAutoHideTimer()
                }
            }
            return true
        }

        // 6. D-Pad Center / Enter: Short Press = Touch Tap, Long Press (600ms) = Long-Press Gesture
        if (keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER) {
            when (action) {
                KeyEvent.ACTION_DOWN -> {
                    if (event.repeatCount == 0) {
                        showCursorAndResetTimer()
                        centerDownMs = SystemClock.uptimeMillis()
                        centerLongDispatched = false
                        mainHandler.postDelayed(centerLongPressRunnable, LONG_CENTER_PRESS_MS)
                    }
                }
                KeyEvent.ACTION_UP -> {
                    mainHandler.removeCallbacks(centerLongPressRunnable)
                    if (!centerLongDispatched) {
                        dispatchTapGesture(cursorX, cursorY)
                    }
                    resetAutoHideTimer()
                }
            }
            return true
        }

        return false
    }

    private fun handleModeToggleHotkey(event: KeyEvent): Boolean {
        val allowDoubleBack = toggleHotkey == ToggleHotkey.DOUBLE_BACK || toggleHotkey == ToggleHotkey.BOTH
        val allowLongPlayPause = toggleHotkey == ToggleHotkey.LONG_PLAY_PAUSE || toggleHotkey == ToggleHotkey.BOTH

        if (allowLongPlayPause && event.keyCode == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) {
            if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                playPauseLongTriggered = false
                mainHandler.postDelayed(playPauseToggleRunnable, LONG_PLAY_PAUSE_MS)
                return false
            } else if (event.action == KeyEvent.ACTION_UP) {
                mainHandler.removeCallbacks(playPauseToggleRunnable)
                if (playPauseLongTriggered) {
                    playPauseLongTriggered = false
                    return true
                }
            }
        }

        if (allowDoubleBack && event.keyCode == KeyEvent.KEYCODE_BACK && event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
            val now = SystemClock.uptimeMillis()
            if (now - lastBackTapMs <= DOUBLE_BACK_WINDOW_MS) {
                lastBackTapMs = 0L
                toggleMouseMode()
                return true
            }
            lastBackTapMs = now
        }

        return false
    }

    private fun toggleMouseMode() {
        val next = !isMouseModeActive
        BridgeStateHolder.setVirtualMouseActive(next)
    }

    private fun nudgeCursorForKey(keyCode: Int, stepPx: Float) {
        when (keyCode) {
            KeyEvent.KEYCODE_DPAD_LEFT -> moveCursorBy(-stepPx, 0f)
            KeyEvent.KEYCODE_DPAD_RIGHT -> moveCursorBy(stepPx, 0f)
            KeyEvent.KEYCODE_DPAD_UP -> moveCursorBy(0f, -stepPx)
            KeyEvent.KEYCODE_DPAD_DOWN -> moveCursorBy(0f, stepPx)
        }
    }

    private fun moveCursorBy(dx: Float, dy: Float) {
        refreshScreenBounds()
        cursorX = (cursorX + dx).coerceIn(0f, screenWidth - 1f)
        cursorY = (cursorY + dy).coerceIn(0f, screenHeight - 1f)

        cursorView?.cursorX = cursorX
        cursorView?.cursorY = cursorY
        resetAutoHideTimer()

        if (edgeAutoScrollEnabled) {
            val now = SystemClock.uptimeMillis()
            if (now - lastEdgeScrollMs >= EDGE_SCROLL_COOLDOWN_MS) {
                when {
                    cursorY <= EDGE_SCROLL_MARGIN_PX && KeyEvent.KEYCODE_DPAD_UP in heldDirections -> {
                        lastEdgeScrollMs = now
                        dispatchSwipe(screenWidth / 2f, screenHeight * 0.30f, screenWidth / 2f, screenHeight * 0.72f)
                    }
                    cursorY >= screenHeight - EDGE_SCROLL_MARGIN_PX && KeyEvent.KEYCODE_DPAD_DOWN in heldDirections -> {
                        lastEdgeScrollMs = now
                        dispatchSwipe(screenWidth / 2f, screenHeight * 0.72f, screenWidth / 2f, screenHeight * 0.30f)
                    }
                    cursorX <= EDGE_SCROLL_MARGIN_PX && KeyEvent.KEYCODE_DPAD_LEFT in heldDirections -> {
                        lastEdgeScrollMs = now
                        dispatchSwipe(screenWidth * 0.30f, screenHeight / 2f, screenWidth * 0.72f, screenHeight / 2f)
                    }
                    cursorX >= screenWidth - EDGE_SCROLL_MARGIN_PX && KeyEvent.KEYCODE_DPAD_RIGHT in heldDirections -> {
                        lastEdgeScrollMs = now
                        dispatchSwipe(screenWidth * 0.72f, screenHeight / 2f, screenWidth * 0.30f, screenHeight / 2f)
                    }
                }
            }
        }
    }

    private fun dispatchScrollFromDirections() {
        val firstDir = heldDirections.firstOrNull() ?: return
        dispatchSwipeForKey(firstDir)
    }

    private fun dispatchSwipeForKey(keyCode: Int) {
        val cx = cursorX.coerceIn(screenWidth * 0.2f, screenWidth * 0.8f)
        val cy = cursorY.coerceIn(screenHeight * 0.2f, screenHeight * 0.8f)
        val distanceY = screenHeight * 0.34f
        val distanceX = screenWidth * 0.28f

        when (keyCode) {
            KeyEvent.KEYCODE_DPAD_DOWN -> dispatchSwipe(cx, cy + distanceY * 0.5f, cx, cy - distanceY * 0.5f)
            KeyEvent.KEYCODE_DPAD_UP -> dispatchSwipe(cx, cy - distanceY * 0.5f, cx, cy + distanceY * 0.5f)
            KeyEvent.KEYCODE_DPAD_RIGHT -> dispatchSwipe(cx + distanceX * 0.5f, cy, cx - distanceX * 0.5f, cy)
            KeyEvent.KEYCODE_DPAD_LEFT -> dispatchSwipe(cx - distanceX * 0.5f, cy, cx + distanceX * 0.5f, cy)
        }
    }

    private fun dispatchTapGesture(x: Float, y: Float) {
        val safeX = x.coerceIn(1f, screenWidth - 2f)
        val safeY = y.coerceIn(1f, screenHeight - 2f)
        val path = Path().apply { moveTo(safeX, safeY) }
        val stroke = GestureDescription.StrokeDescription(path, 0L, 45L)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        cursorView?.triggerClickPulse(isLongPress = false)
        dispatchGesture(gesture, null, null)
    }

    private fun dispatchLongPressGesture(x: Float, y: Float) {
        val safeX = x.coerceIn(1f, screenWidth - 2f)
        val safeY = y.coerceIn(1f, screenHeight - 2f)
        val path = Path().apply { moveTo(safeX, safeY) }
        val stroke = GestureDescription.StrokeDescription(path, 0L, LONG_CENTER_PRESS_MS)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        cursorView?.triggerClickPulse(isLongPress = true)
        showToastBadge("Long-Press (600ms)")
        dispatchGesture(gesture, null, null)
    }

    private fun dispatchSwipe(startX: Float, startY: Float, endX: Float, endY: Float) {
        val sx = startX.coerceIn(10f, screenWidth - 10f)
        val sy = startY.coerceIn(10f, screenHeight - 10f)
        val ex = endX.coerceIn(10f, screenWidth - 10f)
        val ey = endY.coerceIn(10f, screenHeight - 10f)
        val midX = (sx + ex) / 2f
        val midY = (sy + ey) / 2f

        val path = Path().apply {
            moveTo(sx, sy)
            quadTo(midX, midY, ex, ey)
        }
        val stroke = GestureDescription.StrokeDescription(path, 0L, SWIPE_DURATION_MS)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        dispatchGesture(gesture, null, null)
    }

    private fun dispatchPinchZoom(zoomIn: Boolean) {
        val cx = cursorX.coerceIn(screenWidth * 0.25f, screenWidth * 0.75f)
        val cy = cursorY.coerceIn(screenHeight * 0.25f, screenHeight * 0.75f)
        val near = 48f
        val far = min(screenWidth, screenHeight) * 0.24f

        val startOffset = if (zoomIn) near else far
        val endOffset = if (zoomIn) far else near

        val finger1 = Path().apply {
            moveTo((cx - startOffset).coerceIn(10f, screenWidth - 10f), cy)
            lineTo((cx - endOffset).coerceIn(10f, screenWidth - 10f), cy)
        }
        val finger2 = Path().apply {
            moveTo((cx + startOffset).coerceIn(10f, screenWidth - 10f), cy)
            lineTo((cx + endOffset).coerceIn(10f, screenWidth - 10f), cy)
        }

        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(finger1, 0L, PINCH_DURATION_MS))
            .addStroke(GestureDescription.StrokeDescription(finger2, 0L, PINCH_DURATION_MS))
            .build()

        showToastBadge(if (zoomIn) "Pinch Zoom In" else "Pinch Zoom Out")
        dispatchGesture(gesture, null, null)
    }

    private fun setupOverlays() {
        val cursor = CursorOverlayView(this).apply {
            this.cursorX = this@TVMouseAccessibilityService.cursorX
            this.cursorY = this@TVMouseAccessibilityService.cursorY
            this.cursorSize = this@TVMouseAccessibilityService.cursorSize
            this.isCursorVisible = false
        }
        val cursorParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        )
        runCatching {
            windowManager.addView(cursor, cursorParams)
            cursorView = cursor
        }

        val badge = TextView(this).apply {
            setTextColor(Color.parseColor("#F3F7FF"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            setPadding(36, 18, 36, 18)
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 999f
                setColor(Color.argb(232, 13, 21, 38))
                setStroke(3, Color.parseColor("#00E5FF"))
            }
            visibility = View.GONE
            alpha = 0f
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        val badgeParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = 48
        }
        runCatching {
            windowManager.addView(badge, badgeParams)
            toastBadgeView = badge
        }
    }

    private fun removeOverlays() {
        cursorView?.let { view ->
            runCatching { windowManager.removeView(view) }
            cursorView = null
        }
        toastBadgeView?.let { view ->
            runCatching { windowManager.removeView(view) }
            toastBadgeView = null
        }
    }

    private fun showCursorAndResetTimer() {
        cursorView?.cursorX = cursorX
        cursorView?.cursorY = cursorY
        cursorView?.isCursorVisible = true
        resetAutoHideTimer()
    }

    private fun resetAutoHideTimer() {
        mainHandler.removeCallbacks(autoHideRunnable)
        if (isMouseModeActive) {
            mainHandler.postDelayed(autoHideRunnable, autoHideSeconds * 1000L)
        }
    }

    private fun hideCursorImmediately() {
        mainHandler.removeCallbacks(autoHideRunnable)
        cursorView?.isCursorVisible = false
    }

    private fun showToastBadge(message: String) {
        val badge = toastBadgeView ?: return
        mainHandler.removeCallbacks(hideToastRunnable)
        badge.text = message
        badge.visibility = View.VISIBLE
        badge.animate().alpha(1f).setDuration(140L).start()
        mainHandler.postDelayed(hideToastRunnable, TOAST_DURATION_MS)
    }

    private fun refreshScreenBounds() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = windowManager.currentWindowMetrics.bounds
            screenWidth = bounds.width().toFloat().coerceAtLeast(1f)
            screenHeight = bounds.height().toFloat().coerceAtLeast(1f)
        } else {
            @Suppress("DEPRECATION")
            val point = Point()
            @Suppress("DEPRECATION")
            windowManager.defaultDisplay.getRealSize(point)
            screenWidth = point.x.toFloat().coerceAtLeast(1f)
            screenHeight = point.y.toFloat().coerceAtLeast(1f)
        }
    }
}
