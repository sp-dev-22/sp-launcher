package com.example

import android.Manifest
import android.app.role.RoleManager
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.example.ui.LauncherViewModel
import com.example.ui.MainScreen
import com.example.ui.theme.FocusLauncherTheme
import com.example.util.SystemWidgets

open class MainActivity : ComponentActivity() {

    private val viewModel: LauncherViewModel by viewModels()

    // Registered before the activity is created, as the Activity Result API requires.
    private val homeRoleLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { /* The system switches the home app itself when the role is granted. */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // v1.35.1: the wallpaper must show behind the navigation bar too.
        // enableEdgeToEdge() alone leaves the system drawing a solid bar
        // there (contrast enforcement, on by default for 3-button nav) —
        // the phone test showed a solid white/black strip below the
        // favorites bar with a wallpaper on. Transparent bars + no
        // enforced contrast, so the wallpaper reaches the screen edges;
        // with no wallpaper the theme background paints the same area
        // solid, exactly as before.
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        window.navigationBarColor = android.graphics.Color.TRANSPARENT
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
            window.isStatusBarContrastEnforced = false
        }

        requestNotificationPermissionIfNeeded()

        // v1.23.0: a launcher entry opens one feature straight away — the
        // alias activity's class name says which screen.
        handleDeepLink(intent)

        setContent {
            val isDarkTheme by viewModel.isNightMode.collectAsState()
            // v1.37.0 (§30): no fixed themes — the colour roles come
            // from the current wallpaper (null = neutral, no wallpaper).
            val wallpaperShades by viewModel.wallpaperThemeShades.collectAsState()

            FocusLauncherTheme(darkTheme = isDarkTheme, wallpaperShades = wallpaperShades) {
                MainScreen(
                    viewModel = viewModel,
                    onSetDefaultLauncher = { requestDefaultLauncher() }
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        // v1.38.0 (§21): system widgets update while the launcher is up.
        try {
            SystemWidgets.host(this).startListening()
        } catch (_: Exception) {
        }
    }

    override fun onStop() {
        try {
            SystemWidgets.host(this).stopListening()
        } catch (_: Exception) {
        }
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshApps()
        // v1.42.0: January 2027 greeting, even if this process stayed
        // alive across New Year.
        viewModel.restoreFocusOnResume()
        viewModel.check2027Special()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleDeepLink(intent)
    }

    /**
     * Opens one feature straight from its launcher entry (v1.23.0): each
     * alias activity is a MainActivity subclass, so the entry's class name
     * says which screen to open. An explicit "sp_open" extra wins over the
     * class name. A plain launch (MainActivity itself, no extra) opens Home.
     */
    private fun handleDeepLink(intent: Intent?) {
        val screen = intent?.getStringExtra("sp_open") ?: when (this::class.java.simpleName) {
            "TasksActivity" -> "tasks"
            "StudyActivity" -> "study"
            "AlertsActivity" -> "alerts"
            "PopupsActivity" -> "popups"
            "GoalsActivity" -> "goals"
            "FocusActivity" -> "focus"
            else -> return
        }
        viewModel.openDeepLink(screen)
    }

    /**
     * Asks the system to make SP Launcher the default home app.
     *
     * On Android 10+ the role request must be launched from an Activity (the system returns
     * the outcome through the Activity result). Starting it from an application context does
     * not work, which is why the option used to do nothing.
     */
    private fun requestDefaultLauncher() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = getSystemService(RoleManager::class.java)
            if (roleManager != null &&
                roleManager.isRoleAvailable(RoleManager.ROLE_HOME) &&
                !roleManager.isRoleHeld(RoleManager.ROLE_HOME)
            ) {
                try {
                    homeRoleLauncher.launch(
                        roleManager.createRequestRoleIntent(RoleManager.ROLE_HOME)
                    )
                    return
                } catch (e: Exception) {
                    Log.w(TAG, "Role request failed; falling back to system settings", e)
                }
            }
        }
        // Older Android, or the role is unavailable: open the system screen instead.
        openHomeSettings()
    }

    private fun openHomeSettings() {
        val candidates = listOf(
            Intent(Settings.ACTION_HOME_SETTINGS),
            Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS)
        )
        for (intent in candidates) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (intent.resolveActivity(packageManager) == null) continue
            try {
                startActivity(intent)
                return
            } catch (e: Exception) {
                Log.w(TAG, "Could not open ${intent.action}", e)
            }
        }
        Log.w(TAG, "No system screen available to change the default home app")
    }

    /**
     * On Android 13+ (API 33+) notifications cannot be shown unless the user grants
     * POST_NOTIFICATIONS. The Focus Mode timer and app-limits notification rely on
     * this, so ask for it once when the launcher opens.
     */
    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
            if (!granted) {
                requestPermissions(
                    arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                    REQUEST_POST_NOTIFICATIONS
                )
            }
        }
    }

    companion object {
        private const val REQUEST_POST_NOTIFICATIONS = 1001
        private const val TAG = "MainActivity"
    }
}

/**
 * v1.23.0: one launcher entry per feature. Each subclass is just
 * MainActivity — [MainActivity.handleDeepLink] reads the class name and
 * opens that feature's screen. The drawer entries themselves are the
 * activity-aliases in the manifest, switched on in Settings > Widgets.
 * Progress has no entry since v1.23.2: it lives in Settings > Apps.
 */
class TasksActivity : MainActivity()
class StudyActivity : MainActivity()
class AlertsActivity : MainActivity()
class PopupsActivity : MainActivity()
class GoalsActivity : MainActivity()
class FocusActivity : MainActivity()
