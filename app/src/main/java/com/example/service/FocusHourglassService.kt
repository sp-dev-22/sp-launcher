package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RectF
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import com.example.data.model.ActiveFocusSession
import com.example.data.repository.LauncherPreferences
import com.example.util.FocusTimerController
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Focus clock overlay (v1.42.0 hourglass; v1.43.0 adds digital and
 * analog faces on the same system, halves the hourglass, clips the sand
 * inside the glass and drops vibration entirely).
 *
 * A small draggable hourglass that floats over other apps while a Focus
 * session runs, plus the one fixed (foreground-service) notification that
 * controls it: Show/Hide, Close, Change — and Change swaps the same
 * notification to Short (5m break), Long (10m break), Back. During a
 * break the Change menu offers Resume instead.
 *
 * Battery rules for a low-end phone: the sand redraws at ~11 fps and only
 * while the hourglass is visible, the screen is on and Low Battery Mode is
 * off; the notification text refreshes once a second. Hiding the
 * hourglass never pauses the timer.
 *
 * Close removes only the hourglass and this notification — the Focus
 * session itself keeps running inside the app.
 */
class FocusHourglassService : Service() {

    private val handler = Handler(Looper.getMainLooper())
    private lateinit var prefs: LauncherPreferences
    private var windowManager: WindowManager? = null
    private var hourglassView: FocusClockView? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var overlayVisible = true
    private var menuChange = false
    private var completing = false
    private var lastNotificationSecond = -1L
    private var appliedLarge: Boolean? = null
    private var appliedShowTime: Boolean? = null
    private var appliedStyle: String? = null

    private val tick = object : Runnable {
        override fun run() {
            if (!completing) onTick()
            handler.postDelayed(this, TICK_MS)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        prefs = LauncherPreferences.getInstance(this)
        ensureChannel()
        startForegroundWith(buildNotification())
        showOverlay()
        handler.post(tick)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_SHOW_HIDE -> {
                overlayVisible = !overlayVisible
                hourglassView?.visibility = if (overlayVisible) View.VISIBLE else View.GONE
                if (overlayVisible && hourglassView == null) showOverlay()
                refreshNotification(force = true)
            }
            ACTION_CLOSE -> {
                prefs.setHourglassOn(false)
                stopEverything()
                return START_NOT_STICKY
            }
            ACTION_CHANGE -> {
                menuChange = true
                refreshNotification(force = true)
            }
            ACTION_BACK -> {
                menuChange = false
                refreshNotification(force = true)
            }
            ACTION_SHORT_BREAK -> {
                FocusTimerController.startBreak(this, 5)
                menuChange = false
                spinHourglass()
                refreshNotification(force = true)
            }
            ACTION_LONG_BREAK -> {
                FocusTimerController.startBreak(this, 10)
                menuChange = false
                spinHourglass()
                refreshNotification(force = true)
            }
            ACTION_RESUME -> {
                FocusTimerController.endBreak(this)
                menuChange = false
                spinHourglass()
                refreshNotification(force = true)
            }
            else -> {
                // Plain start (from the Focus screen or a launch restore).
                if (hourglassView == null) showOverlay()
                refreshNotification(force = true)
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        removeOverlay()
        super.onDestroy()
    }

    // ------------------------------------------------------------------
    // Tick: break end, session end, animation, notification text
    // ------------------------------------------------------------------

    private fun onTick() {
        val now = System.currentTimeMillis()
        var session = prefs.activeFocusSession.value
        if (session == null) {
            stopEverything()
            return
        }
        if (session.isBreak && now >= session.breakEndsAtMillis) {
            FocusTimerController.endBreak(this)
            spinHourglass()
            menuChange = false
            session = prefs.activeFocusSession.value ?: return
            refreshNotification(force = true)
        }
        if (session.isRunning && now >= session.endsAtMillis) {
            val finished = FocusTimerController.finishIfDue(this)
            if (finished != null) {
                completing = true
                hourglassView?.updateState(
                    fraction = 0f,
                    mode = FocusClockView.Mode.DONE,
                    label = "Done",
                    digitalText = "Done",
                    style = prefs.focusClockStyle.value
                )
                // Completion shows in the same fixed notification, then it goes.
                val manager = getSystemService(NotificationManager::class.java)
                manager?.notify(NOTIFICATION_ID, buildCompletionNotification(finished))
                handler.postDelayed({ stopEverything() }, 4_000L)
                return
            }
        }

        applySizeSettingsIfChanged()

        val view = hourglassView
        if (view != null && overlayVisible) {
            val power = getSystemService(PowerManager::class.java)
            val screenOn = power?.isInteractive ?: true
            if (screenOn && !prefs.lowBatteryActive.value) {
                view.updateState(
                    fraction = sandFraction(session, now),
                    mode = when {
                        session.isBreak -> FocusClockView.Mode.BREAK
                        session.isPaused -> FocusClockView.Mode.PAUSED
                        else -> FocusClockView.Mode.FOCUS
                    },
                    label = if (prefs.hourglassShowTime.value) remainingLabel(session, now) else "",
                    digitalText = remainingLabel(session, now),
                    style = prefs.focusClockStyle.value
                )
            }
        }

        val second = now / 1000L
        if (second != lastNotificationSecond) {
            lastNotificationSecond = second
            refreshNotification(force = false)
        }
    }

    /** Top-chamber sand fraction: 1 = full (just started), 0 = empty. */
    private fun sandFraction(session: ActiveFocusSession, now: Long): Float {
        return if (session.isBreak) {
            val total = session.breakTotalMinutes * 60_000L
            if (total <= 0L) 0f else (session.breakRemainingMillis(now).toFloat() / total).coerceIn(0f, 1f)
        } else {
            val total = session.totalMinutes * 60_000L
            if (total <= 0L) 0f else (session.focusRemainingMillis(now).toFloat() / total).coerceIn(0f, 1f)
        }
    }

    private fun remainingLabel(session: ActiveFocusSession, now: Long): String {
        val millis = if (session.isBreak) session.breakRemainingMillis(now)
        else session.focusRemainingMillis(now)
        val totalSeconds = (millis + 999L) / 1000L
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        val seconds = totalSeconds % 60
        return if (hours > 0) "%d:%02d:%02d".format(hours, minutes, seconds)
        else "%d:%02d".format(minutes, seconds)
    }

    // ------------------------------------------------------------------
    // Overlay window
    // ------------------------------------------------------------------

    private fun showOverlay() {
        if (hourglassView != null) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this)) {
            // Permission was revoked or never granted: the notification
            // still works, the hourglass just cannot float.
            overlayVisible = false
            return
        }
        val wm = getSystemService(WindowManager::class.java) ?: return
        windowManager = wm
        val large = prefs.hourglassLarge.value
        val showTime = prefs.hourglassShowTime.value
        val style = prefs.focusClockStyle.value
        appliedLarge = large
        appliedShowTime = showTime
        appliedStyle = style
        val (widthPx, heightPx) = clockSizePx(style, large, showTime)
        val (savedX, savedY) = prefs.hourglassPosition()
        val metrics = resources.displayMetrics
        val params = WindowManager.LayoutParams(
            widthPx,
            heightPx,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE
            },
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = if (savedX >= 0) savedX.coerceIn(0, (metrics.widthPixels - widthPx).coerceAtLeast(0))
            else (metrics.widthPixels - widthPx - dp(12)).coerceAtLeast(0)
            y = if (savedY >= 0) savedY.coerceIn(0, (metrics.heightPixels - heightPx).coerceAtLeast(0))
            else dp(120)
        }
        val view = FocusClockView(this)
        view.visibility = if (overlayVisible) View.VISIBLE else View.GONE
        view.setOnTouchListener(OverlayTouchListener())
        try {
            wm.addView(view, params)
            hourglassView = view
            layoutParams = params
        } catch (_: Exception) {
            hourglassView = null
            layoutParams = null
        }
    }

    private fun removeOverlay() {
        val view = hourglassView ?: return
        try {
            windowManager?.removeView(view)
        } catch (_: Exception) {
        }
        hourglassView = null
        layoutParams = null
    }

    /**
     * Overlay size per face (v1.43.0). The hourglass is half its v1.42.0
     * size (32x48 small, 44x64 large, plus a slim time-label strip);
     * digital is a compact digits pill and analog a small round dial.
     * The time label adds its strip to hourglass/analog only — digital
     * already shows the digits, so it never repeats them.
     */
    private fun clockSizePx(style: String, large: Boolean, showTime: Boolean): Pair<Int, Int> {
        val (widthDp, heightDp) = when (style) {
            "digital" -> if (large) 104 to 46 else 78 to 34
            "analog" -> {
                val dial = if (large) 64 else 48
                dial to dial + if (showTime) 15 else 0
            }
            else -> {
                val w = if (large) 44 else 32
                val h = if (large) 64 else 48
                w to h + if (showTime) 15 else 0
            }
        }
        return dp(widthDp) to dp(heightDp)
    }

    private fun applySizeSettingsIfChanged() {
        val large = prefs.hourglassLarge.value
        val showTime = prefs.hourglassShowTime.value
        val style = prefs.focusClockStyle.value
        if (large == appliedLarge && showTime == appliedShowTime && style == appliedStyle) return
        appliedLarge = large
        appliedShowTime = showTime
        appliedStyle = style
        val params = layoutParams ?: return
        val (widthPx, heightPx) = clockSizePx(style, large, showTime)
        params.width = widthPx
        params.height = heightPx
        // A bigger face must not end up half off the screen.
        val metrics = resources.displayMetrics
        params.x = params.x.coerceIn(0, (metrics.widthPixels - widthPx).coerceAtLeast(0))
        params.y = params.y.coerceIn(0, (metrics.heightPixels - heightPx).coerceAtLeast(0))
        try {
            windowManager?.updateViewLayout(hourglassView, params)
        } catch (_: Exception) {
        }
        hourglassView?.invalidate()
    }

    private fun spinHourglass() {
        // Only the hourglass face spins; digital/analog just change colour.
        if (prefs.focusClockStyle.value != "hourglass") return
        hourglassView?.animate()?.rotationBy(360f)?.setDuration(600L)?.start()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private inner class OverlayTouchListener : View.OnTouchListener {
        private var downRawX = 0f
        private var downRawY = 0f
        private var startX = 0
        private var startY = 0
        private var moved = false
        private var downAt = 0L
        private var lastTapAt = 0L
        private val singleTap = Runnable { openFocus() }

        override fun onTouch(view: View, event: MotionEvent): Boolean {
            val params = layoutParams ?: return false
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downRawX = event.rawX
                    downRawY = event.rawY
                    startX = params.x
                    startY = params.y
                    moved = false
                    downAt = System.currentTimeMillis()
                    return true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - downRawX
                    val dy = event.rawY - downRawY
                    if (abs(dx) > dp(6) || abs(dy) > dp(6)) moved = true
                    if (moved) {
                        val metrics = resources.displayMetrics
                        params.x = (startX + dx.toInt())
                            .coerceIn(0, (metrics.widthPixels - params.width).coerceAtLeast(0))
                        params.y = (startY + dy.toInt())
                            .coerceIn(0, (metrics.heightPixels - params.height).coerceAtLeast(0))
                        try {
                            windowManager?.updateViewLayout(view, params)
                        } catch (_: Exception) {
                        }
                    }
                    return true
                }
                MotionEvent.ACTION_UP -> {
                    val now = System.currentTimeMillis()
                    if (moved) {
                        // Snap to the nearest side edge and remember the spot.
                        val metrics = resources.displayMetrics
                        val maxX = (metrics.widthPixels - params.width).coerceAtLeast(0)
                        params.x = if (params.x + params.width / 2 < metrics.widthPixels / 2) 0 else maxX
                        try {
                            windowManager?.updateViewLayout(view, params)
                        } catch (_: Exception) {
                        }
                        prefs.saveHourglassPosition(params.x, params.y)
                    } else if (now - downAt < 400L) {
                        if (now - lastTapAt < 380L) {
                            // Double-tap: spin the hourglass; the timer and
                            // the sand are untouched.
                            handler.removeCallbacks(singleTap)
                            lastTapAt = 0L
                            spinHourglass()
                        } else {
                            lastTapAt = now
                            handler.postDelayed(singleTap, 400L)
                        }
                    }
                    return true
                }
            }
            return false
        }
    }

    private fun openFocus() {
        val intent = Intent().apply {
            setClassName(packageName, "com.example.MainActivity")
            putExtra("sp_open", "focus")
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
            )
        }
        try {
            startActivity(intent)
        } catch (_: Exception) {
        }
    }

    // ------------------------------------------------------------------
    // Notification
    // ------------------------------------------------------------------

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    "Focus clock",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "The fixed controls for the floating Focus clock"
                    setShowBadge(false)
                }
            )
        }
    }

    private fun startForegroundWith(notification: Notification) {
        try {
            if (Build.VERSION.SDK_INT >= 34) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        } catch (_: Exception) {
            try {
                startForeground(NOTIFICATION_ID, notification)
            } catch (_: Exception) {
            }
        }
    }

    private fun refreshNotification(force: Boolean) {
        if (completing) return
        val manager = getSystemService(NotificationManager::class.java) ?: return
        try {
            manager.notify(NOTIFICATION_ID, buildNotification())
        } catch (_: Exception) {
        }
    }

    private fun buildNotification(): Notification {
        val now = System.currentTimeMillis()
        val session = prefs.activeFocusSession.value
        val title: String
        val text: String
        if (session == null) {
            title = "Focus clock"
            text = "No session running"
        } else {
            val name = session.topic.ifBlank { session.subject.ifBlank { "Focus session" } }
            title = when {
                session.isBreak -> "Break — $name"
                session.isPaused -> "Paused — $name"
                else -> name
            }
            text = when {
                session.isBreak -> "Break ${remainingLabel(session, now)} left, then focus resumes"
                session.isPaused -> "${remainingLabel(session, now)} left — paused"
                else -> "${remainingLabel(session, now)} of focus left"
            }
        }
        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(title)
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openFocusPendingIntent())
        if (menuChange) {
            if (session?.isBreak == true) {
                builder.addAction(0, "Resume", servicePendingIntent(ACTION_RESUME, 5))
                builder.addAction(0, "Short 5m", servicePendingIntent(ACTION_SHORT_BREAK, 3))
            } else {
                builder.addAction(0, "Short 5m", servicePendingIntent(ACTION_SHORT_BREAK, 3))
                builder.addAction(0, "Long 10m", servicePendingIntent(ACTION_LONG_BREAK, 4))
            }
            builder.addAction(0, "Back", servicePendingIntent(ACTION_BACK, 6))
        } else {
            builder.addAction(
                0,
                if (overlayVisible) "Hide" else "Show",
                servicePendingIntent(ACTION_SHOW_HIDE, 1)
            )
            builder.addAction(0, "Close", servicePendingIntent(ACTION_CLOSE, 2))
            builder.addAction(0, "Change", servicePendingIntent(ACTION_CHANGE, 7))
        }
        return builder.build()
    }

    private fun buildCompletionNotification(session: ActiveFocusSession): Notification {
        val name = session.topic.ifBlank { session.subject.ifBlank { "Focus session" } }
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("Focus complete 🎉")
            .setContentText("$name — ${session.totalMinutes} min done. Well done!")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openFocusPendingIntent())
            .build()
    }

    private fun servicePendingIntent(action: String, requestCode: Int): PendingIntent {
        val intent = Intent(this, FocusHourglassService::class.java).setAction(action)
        return PendingIntent.getService(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun openFocusPendingIntent(): PendingIntent {
        val intent = Intent().apply {
            setClassName(packageName, "com.example.MainActivity")
            putExtra("sp_open", "focus")
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
            )
        }
        return PendingIntent.getActivity(
            this,
            100,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun stopEverything() {
        handler.removeCallbacksAndMessages(null)
        removeOverlay()
        try {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } catch (_: Exception) {
        }
        stopSelf()
    }

    companion object {
        private const val CHANNEL_ID = "focus_hourglass"
        private const val NOTIFICATION_ID = 4201
        private const val TICK_MS = 90L

        const val ACTION_SHOW_HIDE = "com.example.HOURGLASS_SHOW_HIDE"
        const val ACTION_CLOSE = "com.example.HOURGLASS_CLOSE"
        const val ACTION_CHANGE = "com.example.HOURGLASS_CHANGE"
        const val ACTION_BACK = "com.example.HOURGLASS_BACK"
        const val ACTION_SHORT_BREAK = "com.example.HOURGLASS_SHORT_BREAK"
        const val ACTION_LONG_BREAK = "com.example.HOURGLASS_LONG_BREAK"
        const val ACTION_RESUME = "com.example.HOURGLASS_RESUME"

        /** Starts the overlay service (call only from the foreground). */
        fun start(context: Context) {
            val intent = Intent(context, FocusHourglassService::class.java)
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            } catch (_: Exception) {
            }
        }

        fun stop(context: Context) {
            try {
                context.stopService(Intent(context, FocusHourglassService::class.java))
            } catch (_: Exception) {
            }
        }
    }
}

/**
 * The floating Focus clock itself, drawn on a plain Canvas. Three faces
 * (v1.43.0) share one state: [fraction] is the time left (1 = just
 * started, 0 = empty), [mode] picks the colour (amber focus, teal break,
 * grey paused, green done).
 *
 * Hourglass sand rule (the v1.42.0 bug fix): every grain of sand — top
 * chamber, falling stream, bottom pile — is drawn inside a clip of the
 * glass outline, and the pile width follows the bulb width at its own
 * height, so sand can never spill outside the triangular glass into the
 * rest of the overlay area, in any state.
 *
 * Redrawn by the service at ~11 fps — never 60 — and not at all while
 * hidden/screen-off/low-battery.
 */
class FocusClockView(context: Context) : View(context) {

    enum class Mode { FOCUS, BREAK, PAUSED, DONE }

    private var fraction = 1f
    private var mode = Mode.FOCUS
    private var label = ""
    private var digitalText = ""
    private var style = "hourglass"
    private var phase = 0f

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(190, 24, 24, 32)
        style = Paint.Style.FILL
    }
    private val glassPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(230, 240, 240, 245)
        style = Paint.Style.STROKE
        strokeWidth = 2.5f
        strokeJoin = Paint.Join.ROUND
    }
    private val capPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(120, 84, 40)
        style = Paint.Style.FILL
    }
    private val sandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val streamPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f
        strokeCap = Paint.Cap.ROUND
    }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
        typeface = android.graphics.Typeface.DEFAULT_BOLD
    }
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(140, 240, 240, 245)
        style = Paint.Style.STROKE
        strokeWidth = 1.6f
        strokeCap = Paint.Cap.ROUND
    }
    private val handPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3f
        strokeCap = Paint.Cap.ROUND
    }

    fun updateState(
        fraction: Float,
        mode: Mode,
        label: String,
        digitalText: String,
        style: String
    ) {
        this.fraction = fraction.coerceIn(0f, 1f)
        this.mode = mode
        this.label = label
        this.digitalText = digitalText
        this.style = style
        phase = (phase + 0.16f) % 1f
        invalidate()
    }

    private fun accentColor(): Int = when (mode) {
        Mode.FOCUS -> Color.rgb(245, 176, 65)
        Mode.BREAK -> Color.rgb(45, 212, 191)
        Mode.PAUSED -> Color.rgb(160, 160, 170)
        Mode.DONE -> Color.rgb(74, 222, 128)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        // Rounded backdrop so the clock reads on any app.
        canvas.drawRoundRect(RectF(0f, 0f, w, h), min(w, h) * 0.28f, min(w, h) * 0.28f, bgPaint)
        when (style) {
            "digital" -> drawDigital(canvas, w, h)
            "analog" -> drawAnalog(canvas, w, h)
            else -> drawHourglass(canvas, w, h)
        }
    }

    /** Shrinks [labelPaint] text so [text] fits inside [maxWidth]. */
    private fun fitText(text: String, maxWidth: Float, startSize: Float): Float {
        labelPaint.textSize = startSize
        val measured = labelPaint.measureText(text)
        if (measured > maxWidth && measured > 0f) {
            labelPaint.textSize = startSize * maxWidth / measured
        }
        return labelPaint.textSize
    }

    private fun drawLabel(canvas: Canvas, w: Float, h: Float, labelH: Float) {
        if (label.isEmpty() || labelH <= 0f) return
        labelPaint.color = Color.WHITE
        fitText(label, w * 0.92f, labelH * 0.82f)
        canvas.drawText(label, w / 2f, h - labelH * 0.16f, labelPaint)
    }

    private fun drawDigital(canvas: Canvas, w: Float, h: Float) {
        val text = digitalText.ifEmpty { label }
        if (text.isEmpty()) return
        val sub = when (mode) {
            Mode.BREAK -> "BREAK"
            Mode.PAUSED -> "PAUSED"
            Mode.DONE -> ""
            Mode.FOCUS -> ""
        }
        labelPaint.color = accentColor()
        if (sub.isEmpty()) {
            fitText(text, w * 0.9f, h * 0.62f)
            canvas.drawText(text, w / 2f, h * 0.68f, labelPaint)
        } else {
            fitText(text, w * 0.9f, h * 0.52f)
            canvas.drawText(text, w / 2f, h * 0.58f, labelPaint)
            labelPaint.color = Color.argb(200, 240, 240, 245)
            fitText(sub, w * 0.8f, h * 0.24f)
            canvas.drawText(sub, w / 2f, h * 0.88f, labelPaint)
        }
    }

    private fun drawAnalog(canvas: Canvas, w: Float, h: Float) {
        val labelH = if (label.isNotEmpty()) h * 0.24f else 0f
        val dialH = h - labelH
        val cx = w / 2f
        val cy = dialH / 2f
        val radius = min(w, dialH) / 2f - 3f
        if (radius <= 4f) return
        val accent = accentColor()

        // Hour ticks, light.
        for (i in 0 until 12) {
            val angle = Math.toRadians((i * 30 - 90).toDouble())
            val inner = radius * if (i % 3 == 0) 0.78f else 0.86f
            canvas.drawLine(
                cx + (inner * cos(angle)).toFloat(),
                cy + (inner * sin(angle)).toFloat(),
                cx + (radius * 0.94f * cos(angle)).toFloat(),
                cy + (radius * 0.94f * sin(angle)).toFloat(),
                tickPaint
            )
        }

        // Elapsed arc + the hand: one full turn = the whole session
        // (or the whole break). Hand starts at 12 and moves clockwise.
        val elapsed = 1f - fraction
        ringPaint.color = accent
        ringPaint.strokeWidth = radius * 0.10f
        val arcRect = RectF(cx - radius, cy - radius, cx + radius, cy + radius)
        canvas.drawArc(arcRect, -90f, elapsed * 360f, false, ringPaint)
        // The remaining part of the ring, faint.
        ringPaint.color = Color.argb(70, 240, 240, 245)
        canvas.drawArc(arcRect, -90f + elapsed * 360f, fraction * 360f, false, ringPaint)

        val handAngle = Math.toRadians((-90f + elapsed * 360f).toDouble())
        handPaint.color = accent
        handPaint.strokeWidth = maxOf(2.5f, radius * 0.09f)
        canvas.drawLine(
            cx,
            cy,
            cx + (radius * 0.76f * cos(handAngle)).toFloat(),
            cy + (radius * 0.76f * sin(handAngle)).toFloat(),
            handPaint
        )
        sandPaint.color = accent
        canvas.drawCircle(cx, cy, maxOf(2.5f, radius * 0.10f), sandPaint)

        drawLabel(canvas, w, h, labelH)
    }

    private fun drawHourglass(canvas: Canvas, w: Float, h: Float) {
        val labelH = if (label.isNotEmpty()) h * 0.20f else 0f
        val glassH = h - labelH
        val pad = w * 0.10f
        val sandColor = accentColor()
        sandPaint.color = sandColor
        streamPaint.color = sandColor

        val left = pad
        val right = w - pad
        val cx = w / 2f
        val halfW = (right - left) / 2f
        val capH = glassH * 0.07f
        val topY = glassH * 0.06f
        val bottomY = glassH * 0.94f
        val neckY = glassH * 0.50f
        val neckHalf = w * 0.045f
        val chamberTop = topY + capH
        val chamberBottom = bottomY - capH

        // The glass outline: two triangles meeting at the neck. All sand
        // is clipped to this path, so it can never leave the glass.
        val glass = Path().apply {
            moveTo(left, chamberTop)
            lineTo(right, chamberTop)
            lineTo(cx + neckHalf, neckY)
            lineTo(right, chamberBottom)
            lineTo(left, chamberBottom)
            lineTo(cx - neckHalf, neckY)
            close()
        }

        canvas.save()
        canvas.clipPath(glass)

        // Top sand: a trapezoid whose height follows the time left. Its
        // top edge width follows the bulb width at that height.
        val topSandH = (neckY - chamberTop) * fraction
        if (topSandH > 0.5f) {
            val sandTopY = neckY - topSandH
            val halfAtSandTop = neckHalf + (halfW - neckHalf) * fraction
            val path = Path().apply {
                moveTo(cx - halfAtSandTop, sandTopY)
                lineTo(cx + halfAtSandTop, sandTopY)
                lineTo(cx + neckHalf, neckY)
                lineTo(cx - neckHalf, neckY)
                close()
            }
            canvas.drawPath(path, sandPaint)
        }

        // Bottom sand: a pile that grows as the top empties. The pile's
        // top width follows the bulb width at the pile's own height —
        // narrow when the pile is small, wide only when it is tall.
        val bottomSandH = (chamberBottom - neckY) * (1f - fraction)
        val pileTopY = chamberBottom - bottomSandH
        if (bottomSandH > 0.5f) {
            val halfAtPileTop = neckHalf + (halfW - neckHalf) * fraction
            val path = Path().apply {
                moveTo(left, chamberBottom)
                lineTo(right, chamberBottom)
                lineTo(cx + halfAtPileTop, pileTopY)
                quadTo(cx, pileTopY - bottomSandH * 0.25f, cx - halfAtPileTop, pileTopY)
                close()
            }
            canvas.drawPath(path, sandPaint)
        }

        // Falling stream + grains while time is actually running.
        if ((mode == Mode.FOCUS || mode == Mode.BREAK) && fraction > 0.001f) {
            val streamBottom = pileTopY - bottomSandH * 0.25f
            canvas.drawLine(cx, neckY, cx, streamBottom, streamPaint)
            for (i in 0 until 3) {
                val p = (phase + i / 3f) % 1f
                val gy = neckY + (streamBottom - neckY) * p
                canvas.drawCircle(cx, gy, 1.6f, sandPaint)
            }
        }
        canvas.restore()

        // Caps and glass outline over the clipped sand.
        canvas.drawRoundRect(RectF(left, topY, right, topY + capH), capH / 2, capH / 2, capPaint)
        canvas.drawRoundRect(
            RectF(left, bottomY - capH, right, bottomY), capH / 2, capH / 2, capPaint
        )
        canvas.drawPath(glass, glassPaint)

        drawLabel(canvas, w, h, labelH)
    }
}
