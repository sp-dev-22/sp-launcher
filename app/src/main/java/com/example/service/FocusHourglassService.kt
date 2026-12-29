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
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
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

/**
 * Focus hourglass overlay (v1.42.0).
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
    private var hourglassView: HourglassView? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var overlayVisible = true
    private var menuChange = false
    private var completing = false
    private var lastNotificationSecond = -1L
    private var appliedLarge: Boolean? = null
    private var appliedShowTime: Boolean? = null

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
            vibrate(250L)
            spinHourglass()
            menuChange = false
            session = prefs.activeFocusSession.value ?: return
            refreshNotification(force = true)
        }
        if (session.isRunning && now >= session.endsAtMillis) {
            val finished = FocusTimerController.finishIfDue(this)
            if (finished != null) {
                completing = true
                vibrate(500L)
                hourglassView?.updateState(fraction = 0f, mode = HourglassView.Mode.DONE, label = "Done")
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
                        session.isBreak -> HourglassView.Mode.BREAK
                        session.isPaused -> HourglassView.Mode.PAUSED
                        else -> HourglassView.Mode.FOCUS
                    },
                    label = if (prefs.hourglassShowTime.value) remainingLabel(session, now) else ""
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
        val minutes = totalSeconds / 60
        val seconds = totalSeconds % 60
        return "%d:%02d".format(minutes, seconds)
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
        appliedLarge = large
        appliedShowTime = showTime
        val (widthPx, heightPx) = hourglassSizePx(large, showTime)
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
        val view = HourglassView(this)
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

    private fun hourglassSizePx(large: Boolean, showTime: Boolean): Pair<Int, Int> {
        val widthDp = if (large) 88 else 64
        val heightDp = (if (large) 128 else 96) + if (showTime) 20 else 0
        return dp(widthDp) to dp(heightDp)
    }

    private fun applySizeSettingsIfChanged() {
        val large = prefs.hourglassLarge.value
        val showTime = prefs.hourglassShowTime.value
        if (large == appliedLarge && showTime == appliedShowTime) return
        appliedLarge = large
        appliedShowTime = showTime
        val params = layoutParams ?: return
        val (widthPx, heightPx) = hourglassSizePx(large, showTime)
        params.width = widthPx
        params.height = heightPx
        try {
            windowManager?.updateViewLayout(hourglassView, params)
        } catch (_: Exception) {
        }
    }

    private fun spinHourglass() {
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
                    "Focus hourglass",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "The fixed controls for the floating Focus hourglass"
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
            title = "Focus hourglass"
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

    private fun vibrate(millis: Long) {
        try {
            val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                getSystemService(VibratorManager::class.java)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                getSystemService(Vibrator::class.java)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator?.vibrate(VibrationEffect.createOneShot(millis, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(millis)
            }
        } catch (_: Exception) {
        }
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
 * The hourglass itself, drawn on a plain Canvas (v1.42.0): top sand drains
 * in proportion to the time left, bottom sand piles up, a thin stream and
 * falling grains show while time is running. Amber for focus, teal for a
 * break, grey when paused, green when done. Redrawn by the service at
 * ~11 fps — never 60 — and not at all while hidden/screen-off/low-battery.
 */
class HourglassView(context: Context) : View(context) {

    enum class Mode { FOCUS, BREAK, PAUSED, DONE }

    private var fraction = 1f
    private var mode = Mode.FOCUS
    private var label = ""
    private var phase = 0f

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(190, 24, 24, 32)
        style = Paint.Style.FILL
    }
    private val glassPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(230, 240, 240, 245)
        style = Paint.Style.STROKE
        strokeWidth = 3f
        strokeJoin = Paint.Join.ROUND
    }
    private val capPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(120, 84, 40)
        style = Paint.Style.FILL
    }
    private val sandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val streamPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.5f
        strokeCap = Paint.Cap.ROUND
    }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
        typeface = android.graphics.Typeface.DEFAULT_BOLD
    }

    fun updateState(fraction: Float, mode: Mode, label: String) {
        this.fraction = fraction.coerceIn(0f, 1f)
        this.mode = mode
        this.label = label
        phase = (phase + 0.16f) % 1f
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val labelH = if (label.isNotEmpty()) h * 0.16f else 0f
        val glassH = h - labelH
        val pad = w * 0.10f

        // Rounded backdrop so the glass reads on any app.
        canvas.drawRoundRect(RectF(0f, 0f, w, h), w * 0.22f, w * 0.22f, bgPaint)

        val sandColor = when (mode) {
            Mode.FOCUS -> Color.rgb(245, 176, 65)
            Mode.BREAK -> Color.rgb(45, 212, 191)
            Mode.PAUSED -> Color.rgb(160, 160, 170)
            Mode.DONE -> Color.rgb(74, 222, 128)
        }
        sandPaint.color = sandColor
        streamPaint.color = sandColor

        val left = pad
        val right = w - pad
        val cx = w / 2f
        val capH = glassH * 0.07f
        val topY = glassH * 0.06f
        val bottomY = glassH * 0.94f
        val neckY = glassH * 0.50f
        val neckHalf = w * 0.045f
        val chamberTop = topY + capH
        val chamberBottom = bottomY - capH

        // Caps.
        canvas.drawRoundRect(RectF(left, topY, right, topY + capH), capH / 2, capH / 2, capPaint)
        canvas.drawRoundRect(
            RectF(left, bottomY - capH, right, bottomY), capH / 2, capH / 2, capPaint
        )

        // Top sand: a trapezoid whose height follows the time left.
        val topSandH = (neckY - chamberTop) * fraction
        if (topSandH > 1f) {
            val sandTopY = neckY - topSandH
            val t = (sandTopY - chamberTop) / (neckY - chamberTop)
            val halfAtSandTop = (right - left) / 2f * (1f - t) + neckHalf * t
            val path = Path().apply {
                moveTo(cx - halfAtSandTop, sandTopY)
                lineTo(cx + halfAtSandTop, sandTopY)
                lineTo(cx + neckHalf, neckY)
                lineTo(cx - neckHalf, neckY)
                close()
            }
            canvas.drawPath(path, sandPaint)
        }

        // Bottom sand: a pile that grows as the top empties.
        val bottomSandH = (chamberBottom - neckY) * (1f - fraction)
        if (bottomSandH > 1f) {
            val pileTopY = chamberBottom - bottomSandH
            val t = (chamberBottom - pileTopY) / (chamberBottom - neckY)
            val halfAtPileTop = (right - left) / 2f * t + neckHalf * (1f - t)
            val path = Path().apply {
                moveTo(cx - (right - left) / 2f, chamberBottom)
                lineTo(cx + (right - left) / 2f, chamberBottom)
                lineTo(cx + halfAtPileTop, pileTopY)
                quadraticTo(cx, pileTopY - bottomSandH * 0.25f, cx - halfAtPileTop, pileTopY)
                close()
            }
            canvas.drawPath(path, sandPaint)
        }

        // Falling stream + grains while time is actually running.
        if ((mode == Mode.FOCUS || mode == Mode.BREAK) && fraction > 0.001f) {
            val pileTopY = chamberBottom - bottomSandH
            canvas.drawLine(cx, neckY, cx, pileTopY, streamPaint)
            for (i in 0 until 3) {
                val p = (phase + i / 3f) % 1f
                val gy = neckY + (pileTopY - neckY) * p
                canvas.drawCircle(cx, gy, 2.2f, sandPaint)
            }
        }

        // Glass outline: two triangles meeting at the neck.
        val glass = Path().apply {
            moveTo(left, chamberTop)
            lineTo(right, chamberTop)
            lineTo(cx + neckHalf, neckY)
            lineTo(right, chamberBottom)
            lineTo(left, chamberBottom)
            lineTo(cx - neckHalf, neckY)
            close()
        }
        canvas.drawPath(glass, glassPaint)

        if (label.isNotEmpty()) {
            labelPaint.textSize = labelH * 0.78f
            canvas.drawText(label, cx, h - labelH * 0.18f, labelPaint)
        }
    }
}
