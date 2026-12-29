package com.example.service

import android.app.KeyguardManager
import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.example.data.model.FlashcardItem
import com.example.data.repository.LauncherPreferences
import com.example.util.SpacedRepetition

/**
 * Study Popups overlay delivery (v1.43.0): the due card floats in a small
 * transparent window over other apps instead of a notification.
 *
 * Rules kept from the notification path:
 *  - never on the lock screen (checked again here, not only in the
 *    receiver);
 *  - front first, "Show" reveals the back with True / False;
 *  - True = locked, False = back after 1/3/5/7 days — the exact same
 *    [SpacedRepetition] accounting as a notification answer;
 *  - closing with X or letting it auto-close (~2 minutes) marks nothing,
 *    so the card stays due for the next round.
 *
 * The window is only as big as the card, so the rest of the screen keeps
 * receiving touches. It uses the same over-other-apps permission as the
 * Focus clock; without it the receiver falls back to a notification.
 */
object StudyPopupOverlay {

    private const val AUTO_CLOSE_MS = 120_000L

    private val handler = Handler(Looper.getMainLooper())
    private var windowManager: WindowManager? = null
    private var cardView: View? = null
    private val autoClose = Runnable { dismiss() }

    /** True when the overlay window can actually be shown right now. */
    fun canShow(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M &&
            !Settings.canDrawOverlays(context)
        ) {
            return false
        }
        val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        return km?.isKeyguardLocked != true
    }

    /**
     * Shows [card]'s front. Returns false when the window could not be
     * added (permission revoked in between, locked, …) so the caller can
     * fall back to a notification — the card is never lost.
     */
    fun show(context: Context, card: FlashcardItem): Boolean {
        if (!canShow(context)) return false
        dismiss()
        val appContext = context.applicationContext
        val wm = appContext.getSystemService(WindowManager::class.java) ?: return false
        val metrics = appContext.resources.displayMetrics
        val widthPx = minOf(dp(appContext, 330), metrics.widthPixels - dp(appContext, 24))
        val params = WindowManager.LayoutParams(
            widthPx,
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE
            },
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = dp(appContext, 110)
        }
        val view = buildCardView(appContext, card)
        return try {
            wm.addView(view, params)
            windowManager = wm
            cardView = view
            handler.removeCallbacks(autoClose)
            handler.postDelayed(autoClose, AUTO_CLOSE_MS)
            true
        } catch (_: Exception) {
            windowManager = null
            cardView = null
            false
        }
    }

    fun dismiss() {
        handler.removeCallbacks(autoClose)
        val view = cardView ?: return
        try {
            windowManager?.removeView(view)
        } catch (_: Exception) {
        }
        cardView = null
        windowManager = null
    }

    // ------------------------------------------------------------------

    private fun buildCardView(context: Context, card: FlashcardItem): View {
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(context, 16), dp(context, 10), dp(context, 16), dp(context, 14))
            background = GradientDrawable().apply {
                cornerRadius = dp(context, 18).toFloat()
                // Mostly opaque card on a fully transparent window.
                setColor(Color.argb(242, 28, 28, 38))
                setStroke(dp(context, 1), Color.argb(90, 255, 255, 255))
            }
            elevation = dp(context, 8).toFloat()
        }

        val titleRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val title = TextView(context).apply {
            text = card.deck.ifBlank { "Card" }
            setTextColor(Color.rgb(245, 176, 65))
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            layoutParams = LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f
            )
        }
        val close = Button(context).apply {
            text = "✕"
            setTextColor(Color.WHITE)
            background = null
            minWidth = dp(context, 40)
            minimumWidth = dp(context, 40)
            setOnClickListener { dismiss() }
        }
        titleRow.addView(title)
        titleRow.addView(close)
        root.addView(titleRow)

        val body = TextView(context).apply {
            text = card.front
            setTextColor(Color.WHITE)
            textSize = 17f
            maxHeight = dp(context, 230)
            setPadding(0, dp(context, 6), 0, dp(context, 12))
        }
        // Long cards scroll inside the card instead of growing off-screen.
        val scroll = ScrollView(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            addView(body)
        }
        root.addView(scroll)

        val buttonRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END
        }
        root.addView(buttonRow)

        fun actionButton(label: String, onClick: () -> Unit): Button =
            Button(context).apply {
                text = label
                setOnClickListener { onClick() }
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { marginStart = dp(context, 8) }
            }

        fun showBack() {
            title.text = "Answer"
            body.text = card.back
            buttonRow.removeAllViews()
            buttonRow.addView(actionButton("False") { answer(context, card.id, false) })
            buttonRow.addView(actionButton("True") { answer(context, card.id, true) })
        }
        buttonRow.addView(actionButton("Show") { showBack() })
        return root
    }

    /** Same accounting as a notification True/False tap. */
    private fun answer(context: Context, id: String, correct: Boolean) {
        val prefs = LauncherPreferences.getInstance(context)
        val card = prefs.flashcardBank.value.firstOrNull { it.id == id }
        if (card != null) {
            val updated = SpacedRepetition.apply(card, correct)
            prefs.saveFlashcardBank(
                prefs.flashcardBank.value.map { if (it.id == card.id) updated else it }
            )
        }
        dismiss()
    }

    private fun dp(context: Context, value: Int): Int =
        (value * context.resources.displayMetrics.density).toInt()
}
