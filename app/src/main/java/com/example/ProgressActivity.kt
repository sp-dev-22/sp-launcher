package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.example.ui.LauncherViewModel
import com.example.ui.screens.ProgressScreen
import com.example.ui.theme.FocusLauncherTheme
import com.example.ui.theme.LauncherTheme

/**
 * Progress as a real launcher app (v1.23.1): a standalone activity with its
 * own drawer entry and icon — not a MainActivity subclass and not an alias.
 * It shows only the 7-day Progress Bars, with the same theme as the launcher.
 * Back finishes it. Tapping a Progress row opens that screen in the main app
 * via an explicit intent with the "sp_open" extra, which
 * [MainActivity.handleDeepLink] already understands.
 */
class ProgressActivity : ComponentActivity() {

    private val viewModel: LauncherViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val isDarkTheme by viewModel.isNightMode.collectAsState()
            val themeKey by viewModel.themeKey.collectAsState()

            FocusLauncherTheme(darkTheme = isDarkTheme, theme = LauncherTheme.fromKey(themeKey)) {
                ProgressScreen(
                    viewModel = viewModel,
                    onBack = { finish() },
                    onOpenTasks = { openInMainApp("tasks") },
                    onOpenAlerts = { openInMainApp("alerts") },
                    onOpenStudyManager = { openInMainApp("study") },
                    onOpenStudyPopups = { openInMainApp("popups") }
                )
            }
        }
    }

    /** Opens one screen in the main launcher and leaves this activity. */
    private fun openInMainApp(screen: String) {
        val intent = Intent(this, MainActivity::class.java).apply {
            putExtra("sp_open", screen)
        }
        startActivity(intent)
        finish()
    }
}
