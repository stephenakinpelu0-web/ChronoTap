package com.example.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.annotation.SuppressLint
import android.graphics.Color
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Point
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.LinearLayout
import android.widget.TextView
import com.example.data.ChronoPreferences
import com.example.time.FireResult
import com.example.time.PrecisionTapScheduler
import com.example.time.TimeFormatUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.roundToInt

/**
 * Snapshot of [AutoClickService] runtime status exposed to Jetpack Compose UI via [StateFlow].
 */
data class ServiceRuntimeState(
    val isServiceConnected: Boolean = false,
    val isOverlayVisible: Boolean = false,
    val isPositionLocked: Boolean = false,
    val targetX: Float = 540f,
    val targetY: Float = 1120f,
    val screenWidthPx: Int = 1080,
    val screenHeightPx: Int = 2400,
    val isArmed: Boolean = false,
    val isFiring: Boolean = false,
    val targetEpochMs: Long = 0L,
    val targetFormatted: String = "",
    val rolledOverTomorrow: Boolean = false,
    val durationMs: Long = 50L,
    val ntpOffsetMs: Long = 0L,
    val totalWindowMs: Long = 1L,
    val remainingCountdownMs: Long = 0L,
    val lastFireEventId: Long = 0L,
    val lastFireResult: FireResult? = null,
    val lastGestureSucceeded: Boolean? = null,
    val lastDispatchSource: String = "SCHEDULED",
)

/**
 * AccessibilityService providing:
 * 1. Draggable `TYPE_ACCESSIBILITY_OVERLAY` crosshair reticle + mini control panel over other apps.
 * 2. High-precision exact-time scheduler using coroutine delay + tight ~50ms spin-wait.
 * 3. Rootless screen tap dispatch via [dispatchGesture] with [GestureDescription].
 */
class AutoClickService : AccessibilityService() {

    private lateinit var windowManager: WindowManager
    private lateinit var preferences: ChronoPreferences
    private val mainHandler = Handler(Looper.getMainLooper())
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val scheduler = PrecisionTapScheduler()

    private var reticleView: ReticleOverlayView? = null
    private var reticleParams: WindowManager.LayoutParams? = null

    private var controlPanelView: LinearLayout? = null
    private var controlPanelParams: WindowManager.LayoutParams? = null
    private var panelCoordText: TextView? = null
    private var panelCountdownText: TextView? = null
    private var panelLockButton: TextView? = null
    private var panelArmCancelButton: TextView? = null

    private var cachedTargetTimeInput: String = ""
    private var cachedDurationMs: Long = 50L
    private var cachedNtpOffsetMs: Long = 0L

    private val density: Float
        get() = resources.displayMetrics.density

    private fun dp(value: Float): Int = (value * density).roundToInt()

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        preferences = ChronoPreferences(this)

        val (screenW, screenH) = getRealScreenSize()
        val savedX = preferences.loadTargetX(screenW / 2f).coerceIn(0f, screenW.toFloat())
        val savedY = preferences.loadTargetY(screenH / 2f).coerceIn(0f, screenH.toFloat())
        cachedDurationMs = preferences.loadDurationMs(50L).coerceIn(10L, 2000L)
        cachedNtpOffsetMs = preferences.loadNtpResult()?.offsetMs ?: 0L

        _runtimeState.update {
            it.copy(
                isServiceConnected = true,
                screenWidthPx = screenW,
                screenHeightPx = screenH,
                targetX = savedX,
                targetY = savedY,
                durationMs = cachedDurationMs,
                ntpOffsetMs = cachedNtpOffsetMs,
            )
        }
    }

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        if (!::windowManager.isInitialized) return
        mainHandler.post {
            val (screenW, screenH) = getRealScreenSize()
            val current = _runtimeState.value
            val clampedX = current.targetX.coerceIn(0f, screenW.toFloat())
            val clampedY = current.targetY.coerceIn(0f, screenH.toFloat())

            reticleView?.let { view ->
                reticleParams?.let { params ->
                    val halfSize = dp(RETICLE_SIZE_DP) / 2f
                    params.x = (clampedX - halfSize).roundToInt()
                    params.y = (clampedY - halfSize).roundToInt()
                    safeUpdateViewLayout(view, params)
                }
            }

            controlPanelView?.let { panel ->
                controlPanelParams?.let { params ->
                    val panelW = params.width.coerceAtLeast(1)
                    val maxX = (screenW - panelW).coerceAtLeast(0)
                    val maxY = (screenH - dp(110f)).coerceAtLeast(0)
                    params.x = params.x.coerceIn(0, maxX)
                    params.y = params.y.coerceIn(0, maxY)
                    safeUpdateViewLayout(panel, params)
                }
            }

            _runtimeState.update {
                it.copy(
                    screenWidthPx = screenW,
                    screenHeightPx = screenH,
                    targetX = clampedX,
                    targetY = clampedY,
                )
            }
            syncPanelCoordsOnly()
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Not needed — this service only draws its user-initiated overlay and dispatches scheduled taps.
    }

    override fun onInterrupt() {
        // No continuous feedback channels to interrupt.
    }

    override fun onDestroy() {
        scheduler.cancel()
        removeOverlays()
        serviceScope.cancel()
        instance = null
        _runtimeState.update {
            it.copy(
                isServiceConnected = false,
                isOverlayVisible = false,
                isArmed = false,
                isFiring = false,
                remainingCountdownMs = 0L,
            )
        }
        super.onDestroy()
    }

    fun updatePendingScheduleConfig(
        targetTimeInput: String,
        durationMs: Long,
        ntpOffsetMs: Long,
    ) {
        cachedTargetTimeInput = targetTimeInput
        cachedDurationMs = durationMs.coerceIn(10L, 2000L)
        cachedNtpOffsetMs = ntpOffsetMs
        _runtimeState.update {
            it.copy(durationMs = cachedDurationMs, ntpOffsetMs = ntpOffsetMs)
        }
    }

    fun showFloatingOverlay(
        targetTimeInput: String,
        durationMs: Long,
        ntpOffsetMs: Long,
    ) {
        updatePendingScheduleConfig(targetTimeInput, durationMs, ntpOffsetMs)
        mainHandler.post {
            if (reticleView == null) {
                createAndAttachReticle()
            }
            if (controlPanelView == null) {
                createAndAttachControlPanel()
            }
            _runtimeState.update { it.copy(isOverlayVisible = true) }
            syncPanelUi()
        }
    }

    fun hideFloatingOverlay() {
        mainHandler.post {
            removeOverlays()
            _runtimeState.update { it.copy(isOverlayVisible = false) }
        }
    }

    fun setPositionLocked(locked: Boolean) {
        mainHandler.post {
            val view = reticleView
            val params = reticleParams
            if (view != null && params != null) {
                if (locked) {
                    params.flags = params.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                } else {
                    params.flags = params.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
                }
                safeUpdateViewLayout(view, params)
            }
            _runtimeState.update { it.copy(isPositionLocked = locked) }
            preferences.saveTarget(_runtimeState.value.targetX, _runtimeState.value.targetY)
            syncPanelUi()
        }
    }

    fun updateTargetCoordinates(xPx: Float, yPx: Float) {
        mainHandler.post {
            val (screenW, screenH) = getRealScreenSize()
            val clampedX = xPx.coerceIn(0f, screenW.toFloat())
            val clampedY = yPx.coerceIn(0f, screenH.toFloat())
            preferences.saveTarget(clampedX, clampedY)

            val view = reticleView
            val params = reticleParams
            if (view != null && params != null) {
                val halfSize = dp(RETICLE_SIZE_DP) / 2f
                params.x = (clampedX - halfSize).roundToInt()
                params.y = (clampedY - halfSize).roundToInt()
                safeUpdateViewLayout(view, params)
            }

            _runtimeState.update {
                it.copy(
                    targetX = clampedX,
                    targetY = clampedY,
                    screenWidthPx = screenW,
                    screenHeightPx = screenH,
                )
            }
            syncPanelUi()
        }
    }

    fun scheduleTap(
        targetEpochMs: Long,
        targetFormatted: String,
        rolledOverTomorrow: Boolean,
        durationMs: Long,
        ntpOffsetMs: Long,
    ) {
        val state = _runtimeState.value
        val xPx = state.targetX
        val yPx = state.targetY
        val clampedDuration = durationMs.coerceIn(10L, 2000L)
        val nowCorrected = System.currentTimeMillis() + ntpOffsetMs
        val totalWindow = (targetEpochMs - nowCorrected).coerceAtLeast(1L)

        cachedTargetTimeInput = targetFormatted
        cachedDurationMs = clampedDuration
        cachedNtpOffsetMs = ntpOffsetMs
        preferences.saveDurationMs(clampedDuration)
        preferences.saveTarget(xPx, yPx)

        // Ensure reticle cannot swallow our dispatched tap gesture
        setPositionLocked(true)

        _runtimeState.update {
            it.copy(
                isArmed = true,
                isFiring = false,
                targetEpochMs = targetEpochMs,
                targetFormatted = targetFormatted,
                rolledOverTomorrow = rolledOverTomorrow,
                durationMs = clampedDuration,
                ntpOffsetMs = ntpOffsetMs,
                totalWindowMs = totalWindow,
                remainingCountdownMs = totalWindow,
            )
        }
        mainHandler.post { syncPanelUi() }

        scheduler.schedule(
            scope = serviceScope,
            targetEpochMs = targetEpochMs,
            xPx = xPx,
            yPx = yPx,
            durationMs = clampedDuration,
            ntpOffsetMs = ntpOffsetMs,
            onTick = { remainingMs ->
                _runtimeState.update { it.copy(remainingCountdownMs = remainingMs) }
                mainHandler.post { updateCountdownLabel(remainingMs) }
            },
            onFiring = { fireResult ->
                _runtimeState.update {
                    it.copy(isFiring = true, remainingCountdownMs = 0L)
                }
                mainHandler.post {
                    ensureReticleNotTouchableSync()
                    reticleView?.visualState = ReticleOverlayView.VisualState.FIRING
                    dispatchSingleTap(fireResult, source = "SCHEDULED")
                }
            },
            onCompleted = {
                mainHandler.post {
                    _runtimeState.update {
                        it.copy(isArmed = false, isFiring = false, remainingCountdownMs = 0L)
                    }
                    syncPanelUi()
                }
            },
        )
    }

    fun dispatchTestTapNow(durationMs: Long, ntpOffsetMs: Long) {
        val state = _runtimeState.value
        val nowCorrected = System.currentTimeMillis() + ntpOffsetMs
        val result = FireResult(
            scheduledEpochMs = nowCorrected,
            actualFireEpochMs = nowCorrected,
            deltaMs = 0L,
            xPx = state.targetX,
            yPx = state.targetY,
            durationMs = durationMs.coerceIn(10L, 2000L),
            ntpOffsetAppliedMs = ntpOffsetMs,
        )
        mainHandler.post {
            val wasLocked = _runtimeState.value.isPositionLocked
            if (!wasLocked && reticleView != null) {
                setPositionLocked(true)
            }
            // Wait one frame so FLAG_NOT_TOUCHABLE is committed before dispatching tap
            mainHandler.postDelayed({
                dispatchSingleTap(result, source = "TEST")
            }, 32L)
        }
    }

    fun cancelScheduledTap() {
        scheduler.cancel()
        _runtimeState.update {
            it.copy(
                isArmed = false,
                isFiring = false,
                remainingCountdownMs = 0L,
            )
        }
        mainHandler.post { syncPanelUi() }
    }

    private fun scheduleFromFloatingPanel() {
        val parsed = TimeFormatUtils.parseTimeOfDay(cachedTargetTimeInput)
        val nowCorrected = System.currentTimeMillis() + cachedNtpOffsetMs
        val resolved = if (parsed != null) {
            TimeFormatUtils.resolveNextTargetEpoch(parsed, nowCorrected)
        } else {
            val fallbackStr = TimeFormatUtils.defaultFutureTimeString(nowCorrected, 10_000L)
            val fallbackParsed = TimeFormatUtils.parseTimeOfDay(fallbackStr)!!
            TimeFormatUtils.resolveNextTargetEpoch(fallbackParsed, nowCorrected)
        }
        scheduleTap(
            targetEpochMs = resolved.targetEpochMs,
            targetFormatted = resolved.formattedTime,
            rolledOverTomorrow = resolved.rolledOverTomorrow,
            durationMs = cachedDurationMs,
            ntpOffsetMs = cachedNtpOffsetMs,
        )
    }

    private fun ensureReticleNotTouchableSync() {
        val view = reticleView ?: return
        val params = reticleParams ?: return
        if ((params.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE) == 0) {
            params.flags = params.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
            safeUpdateViewLayout(view, params)
            _runtimeState.update { it.copy(isPositionLocked = true) }
        }
    }

    private fun dispatchSingleTap(result: FireResult, source: String) {
        val (screenW, screenH) = getRealScreenSize()
        val safeX = result.xPx.coerceIn(0f, (screenW - 1).coerceAtLeast(0).toFloat())
        val safeY = result.yPx.coerceIn(0f, (screenH - 1).coerceAtLeast(0).toFloat())
        val safeResult = result.copy(xPx = safeX, yPx = safeY)

        val path = Path().apply {
            moveTo(safeX, safeY)
        }
        val stroke = GestureDescription.StrokeDescription(
            path,
            0L,
            safeResult.durationMs.coerceIn(10L, 2000L),
        )
        val gesture = GestureDescription.Builder()
            .addStroke(stroke)
            .build()

        val callback = object : GestureResultCallback() {
            override fun onCompleted(gestureDescription: GestureDescription?) {
                publishFireResult(safeResult, succeeded = true, source = source)
            }

            override fun onCancelled(gestureDescription: GestureDescription?) {
                publishFireResult(safeResult, succeeded = false, source = source)
            }
        }

        val accepted = try {
            dispatchGesture(gesture, callback, mainHandler)
        } catch (_: Throwable) {
            false
        }
        if (!accepted) {
            publishFireResult(safeResult, succeeded = false, source = source)
        }
    }

    private fun publishFireResult(result: FireResult, succeeded: Boolean, source: String) {
        val eventId = fireEventIdGenerator.incrementAndGet()
        _runtimeState.update {
            it.copy(
                lastFireEventId = eventId,
                lastFireResult = result,
                lastGestureSucceeded = succeeded,
                lastDispatchSource = source,
            )
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun createAndAttachReticle() {
        val sizePx = dp(RETICLE_SIZE_DP)
        val halfSize = sizePx / 2f
        val state = _runtimeState.value

        val view = ReticleOverlayView(this).apply {
            visualState = when {
                state.isArmed -> ReticleOverlayView.VisualState.ARMED
                state.isPositionLocked -> ReticleOverlayView.VisualState.LOCKED
                else -> ReticleOverlayView.VisualState.UNLOCKED
            }
        }

        var flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
        if (state.isPositionLocked) {
            flags = flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        }

        val params = WindowManager.LayoutParams(
            sizePx,
            sizePx,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            flags,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = (state.targetX - halfSize).roundToInt()
            y = (state.targetY - halfSize).roundToInt()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

        var dragOffsetX = 0f
        var dragOffsetY = 0f
        view.setOnTouchListener { _, event ->
            if (_runtimeState.value.isPositionLocked) return@setOnTouchListener false
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    dragOffsetX = event.rawX - _runtimeState.value.targetX
                    dragOffsetY = event.rawY - _runtimeState.value.targetY
                    true
                }

                MotionEvent.ACTION_MOVE -> {
                    val (screenW, screenH) = getRealScreenSize()
                    val newCenterX = (event.rawX - dragOffsetX).coerceIn(0f, screenW.toFloat())
                    val newCenterY = (event.rawY - dragOffsetY).coerceIn(0f, screenH.toFloat())
                    params.x = (newCenterX - halfSize).roundToInt()
                    params.y = (newCenterY - halfSize).roundToInt()
                    safeUpdateViewLayout(view, params)
                    _runtimeState.update {
                        it.copy(targetX = newCenterX, targetY = newCenterY)
                    }
                    syncPanelCoordsOnly()
                    true
                }

                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    preferences.saveTarget(
                        _runtimeState.value.targetX,
                        _runtimeState.value.targetY,
                    )
                    true
                }

                else -> false
            }
        }

        windowManager.addView(view, params)
        reticleView = view
        reticleParams = params
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun createAndAttachControlPanel() {
        val (screenW, screenH) = getRealScreenSize()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12f), dp(10f), dp(12f), dp(10f))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#EE121820"))
                cornerRadius = dp(16f).toFloat()
                setStroke(dp(1f), Color.parseColor("#2E3D52"))
            }
            elevation = dp(8f).toFloat()
        }

        // Top drag handle & live coordinates row
        val headerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val coordsLabel = TextView(this).apply {
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setTextColor(COLOR_CYAN)
            text = "X: 0  Y: 0"
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        panelCoordText = coordsLabel

        val closeBtn = TextView(this).apply {
            text = "×"
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
            setTextColor(Color.parseColor("#9FB0C3"))
            minimumWidth = dp(40f)
            minimumHeight = dp(36f)
            setOnClickListener { hideFloatingOverlay() }
        }

        headerRow.addView(coordsLabel)
        headerRow.addView(closeBtn)

        // Countdown label (shown when armed)
        val countdownLabel = TextView(this).apply {
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setTextColor(COLOR_AMBER)
            visibility = View.GONE
            setPadding(0, dp(2f), 0, dp(4f))
        }
        panelCountdownText = countdownLabel

        // Buttons row: Lock Position / Ready + Schedule / Cancel
        val buttonRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(6f), 0, 0)
        }

        val lockBtn = createPillButton(
            text = "Lock Position / Ready",
            bgColor = COLOR_CYAN,
            textColor = Color.parseColor("#002026"),
        ).apply {
            layoutParams = LinearLayout.LayoutParams(
                0,
                dp(42f),
                1.35f,
            ).apply {
                marginEnd = dp(8f)
            }
            setOnClickListener {
                setPositionLocked(!_runtimeState.value.isPositionLocked)
            }
        }
        panelLockButton = lockBtn

        val armCancelBtn = createPillButton(
            text = "Arm",
            bgColor = Color.parseColor("#1E2A38"),
            textColor = Color.parseColor("#F0F6FC"),
            strokeColor = Color.parseColor("#3B4E66"),
        ).apply {
            layoutParams = LinearLayout.LayoutParams(
                0,
                dp(42f),
                0.85f,
            )
            setOnClickListener {
                if (_runtimeState.value.isArmed) {
                    cancelScheduledTap()
                } else {
                    scheduleFromFloatingPanel()
                }
            }
        }
        panelArmCancelButton = armCancelBtn

        buttonRow.addView(lockBtn)
        buttonRow.addView(armCancelBtn)

        root.addView(headerRow)
        root.addView(countdownLabel)
        root.addView(buttonRow)

        val panelWidth = (screenW - dp(32f)).coerceAtMost(dp(340f))
        val params = WindowManager.LayoutParams(
            panelWidth,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = (screenW - panelWidth) / 2
            y = (screenH - dp(190f)).coerceAtLeast(dp(80f))
        }

        // Allow dragging the mini control panel via its header row
        var downRawX = 0f
        var downRawY = 0f
        var initialX = 0
        var initialY = 0
        headerRow.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downRawX = event.rawX
                    downRawY = event.rawY
                    initialX = params.x
                    initialY = params.y
                    true
                }

                MotionEvent.ACTION_MOVE -> {
                    val (curW, curH) = getRealScreenSize()
                    val maxX = (curW - panelWidth).coerceAtLeast(0)
                    val maxY = (curH - dp(110f)).coerceAtLeast(0)
                    params.x = (initialX + (event.rawX - downRawX)).roundToInt().coerceIn(0, maxX)
                    params.y = (initialY + (event.rawY - downRawY)).roundToInt().coerceIn(0, maxY)
                    safeUpdateViewLayout(root, params)
                    true
                }

                else -> false
            }
        }

        windowManager.addView(root, params)
        controlPanelView = root
        controlPanelParams = params
    }

    private fun createPillButton(
        text: String,
        bgColor: Int,
        textColor: Int,
        strokeColor: Int? = null,
    ): TextView = TextView(this).apply {
        this.text = text
        gravity = Gravity.CENTER
        isSingleLine = true
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
        setTextColor(textColor)
        setPadding(dp(10f), 0, dp(10f), 0)
        background = GradientDrawable().apply {
            setColor(bgColor)
            cornerRadius = dp(10f).toFloat()
            if (strokeColor != null) {
                setStroke(dp(1f), strokeColor)
            }
        }
    }

    private fun syncPanelUi() {
        val state = _runtimeState.value
        reticleView?.visualState = when {
            state.isFiring -> ReticleOverlayView.VisualState.FIRING
            state.isArmed -> ReticleOverlayView.VisualState.ARMED
            state.isPositionLocked -> ReticleOverlayView.VisualState.LOCKED
            else -> ReticleOverlayView.VisualState.UNLOCKED
        }

        syncPanelCoordsOnly()

        panelLockButton?.let { btn ->
            if (state.isPositionLocked) {
                btn.text = "Unlock Target"
                btn.setTextColor(Color.parseColor("#00210E"))
                btn.background = GradientDrawable().apply {
                    setColor(COLOR_EMERALD)
                    cornerRadius = dp(10f).toFloat()
                }
            } else {
                btn.text = "Lock Position / Ready"
                btn.setTextColor(Color.parseColor("#002026"))
                btn.background = GradientDrawable().apply {
                    setColor(COLOR_CYAN)
                    cornerRadius = dp(10f).toFloat()
                }
            }
        }

        panelArmCancelButton?.let { btn ->
            if (state.isArmed) {
                btn.text = "Cancel"
                btn.setTextColor(Color.parseColor("#2F0000"))
                btn.background = GradientDrawable().apply {
                    setColor(COLOR_CORAL)
                    cornerRadius = dp(10f).toFloat()
                }
            } else {
                btn.text = "Arm Tap"
                btn.setTextColor(Color.parseColor("#F0F6FC"))
                btn.background = GradientDrawable().apply {
                    setColor(Color.parseColor("#1E2A38"))
                    cornerRadius = dp(10f).toFloat()
                    setStroke(dp(1f), Color.parseColor("#3B4E66"))
                }
            }
        }

        if (state.isArmed) {
            panelCountdownText?.visibility = View.VISIBLE
            updateCountdownLabel(state.remainingCountdownMs)
        } else {
            panelCountdownText?.visibility = View.GONE
        }
    }

    private fun syncPanelCoordsOnly() {
        val state = _runtimeState.value
        panelCoordText?.text = "X: ${state.targetX.roundToInt()}   Y: ${state.targetY.roundToInt()}"
        panelCoordText?.setTextColor(
            when {
                state.isArmed -> COLOR_AMBER
                state.isPositionLocked -> COLOR_EMERALD
                else -> COLOR_CYAN
            },
        )
    }

    private fun updateCountdownLabel(remainingMs: Long) {
        panelCountdownText?.text =
            "ARMED · ${TimeFormatUtils.formatCountdown(remainingMs)}"
    }

    private fun removeOverlays() {
        reticleView?.let {
            try {
                windowManager.removeView(it)
            } catch (_: IllegalArgumentException) {
            }
        }
        reticleView = null
        reticleParams = null

        controlPanelView?.let {
            try {
                windowManager.removeView(it)
            } catch (_: IllegalArgumentException) {
            }
        }
        controlPanelView = null
        controlPanelParams = null
        panelCoordText = null
        panelCountdownText = null
        panelLockButton = null
        panelArmCancelButton = null
    }

    private fun safeUpdateViewLayout(view: View, params: WindowManager.LayoutParams) {
        if (!view.isAttachedToWindow) return
        try {
            windowManager.updateViewLayout(view, params)
        } catch (_: IllegalArgumentException) {
        }
    }

    @Suppress("DEPRECATION")
    private fun getRealScreenSize(): Pair<Int, Int> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = windowManager.maximumWindowMetrics.bounds
            bounds.width() to bounds.height()
        } else {
            val size = Point()
            windowManager.defaultDisplay.getRealSize(size)
            size.x to size.y
        }
    }

    companion object {
        private const val RETICLE_SIZE_DP = 96f

        private val COLOR_CYAN = Color.parseColor("#00E5FF")
        private val COLOR_EMERALD = Color.parseColor("#00E676")
        private val COLOR_AMBER = Color.parseColor("#FFB300")
        private val COLOR_CORAL = Color.parseColor("#FF5252")

        @Volatile
        var instance: AutoClickService? = null
            private set

        val isRunning: Boolean
            get() = instance != null

        private val fireEventIdGenerator = AtomicLong(0L)

        private val _runtimeState = MutableStateFlow(ServiceRuntimeState())
        val runtimeState: StateFlow<ServiceRuntimeState> = _runtimeState.asStateFlow()
    }
}
