package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.ThemesSection
import com.example.ui.theme.ThemeShades

/**
 * Appearance (v1.41.0): Themes, Automatics and Low Battery Mode on
 * one full screen, in sections. This is a UI merge only — each
 * section keeps its exact old behaviour and logic (Themes untouched,
 * Automatics schedules untouched, Low Battery triggers/restore
 * untouched); the three old homes (Themes sheet, Settings >
 * Automatics, Settings > Low Battery Mode) are gone, so this is the
 * one place for all of it.
 *
 * While Low Battery Mode is active it overrides the sections above
 * it (wallpaper off, Night Mode, animations and Automatics off) —
 * the banner at the top says so plainly, so a colour that "does not
 * change" never looks like a bug.
 */
@Composable
fun AppearanceScreen(
    // Themes section
    wallpaperShades: ThemeShades?,
    hasWallpaper: Boolean,
    isDarkTheme: Boolean,
    onToggleNightMode: (Boolean) -> Unit,
    // Automatics section
    autoNightEnabled: Boolean,
    nightStartMinutes: Int,
    nightEndMinutes: Int,
    onToggleAutoNight: (Boolean) -> Unit,
    onSetNightWindow: (Int, Int) -> Unit,
    autoWallpaperMode: String,
    onSetAutoWallpaperMode: (String) -> Unit,
    diwaliAnimationsEnabled: Boolean,
    onToggleDiwaliAnimations: (Boolean) -> Unit,
    // Low Battery Mode section
    lowBatteryBatteryTrigger: Boolean,
    onToggleLowBatteryBatteryTrigger: (Boolean) -> Unit,
    lowBatteryTimerTrigger: Boolean,
    onToggleLowBatteryTimerTrigger: (Boolean) -> Unit,
    lowBatteryPercent: Int,
    onSetLowBatteryPercent: (Int) -> Unit,
    lowBatteryStartMinutes: Int,
    lowBatteryEndMinutes: Int,
    onSetLowBatteryWindow: (Int, Int) -> Unit,
    lowBatteryActive: Boolean,
    lowBatteryManual: Boolean,
    currentBatteryPercent: Int,
    isCharging: Boolean,
    onSetLowBatteryManual: (Boolean) -> Unit,
    onBack: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .testTag("appearance_screen")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp, horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("appearance_back_btn")) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Back")
            }
            Text(
                text = "Appearance",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                modifier = Modifier.weight(1f)
            )
        }

        Column(modifier = Modifier.padding(horizontal = 20.dp)) {
            if (lowBatteryActive) {
                // Priority made visible: Low Battery Mode wins over
                // Themes and Automatics while it is on.
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                        .testTag("appearance_low_battery_banner")
                ) {
                    Text(
                        text = "Low Battery Mode is ON",
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Right now it is overriding the settings below: " +
                            "wallpaper off (neutral colours), Night Mode on, " +
                            "Diwali animations off and Automatics off. Turn it " +
                            "off in the Low Battery Mode section and everything " +
                            "comes back exactly as it was.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                            .copy(alpha = 0.85f)
                    )
                }
                Spacer(modifier = Modifier.height(18.dp))
            }

            AppearanceSectionTitle("THEMES")
            ThemesSection(
                wallpaperShades = wallpaperShades,
                hasWallpaper = hasWallpaper,
                isDarkTheme = isDarkTheme,
                onToggleNightMode = onToggleNightMode
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 18.dp))

            AppearanceSectionTitle("AUTOMATICS")
            AutomaticsSection(
                autoNightEnabled = autoNightEnabled,
                nightStartMinutes = nightStartMinutes,
                nightEndMinutes = nightEndMinutes,
                onToggleAutoNight = onToggleAutoNight,
                onSetNightWindow = onSetNightWindow,
                autoWallpaperMode = autoWallpaperMode,
                onSetAutoWallpaperMode = onSetAutoWallpaperMode,
                diwaliAnimationsEnabled = diwaliAnimationsEnabled,
                onToggleDiwaliAnimations = onToggleDiwaliAnimations
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 18.dp))

            AppearanceSectionTitle("LOW BATTERY MODE")
            LowBatterySection(
                batteryTrigger = lowBatteryBatteryTrigger,
                onToggleBatteryTrigger = onToggleLowBatteryBatteryTrigger,
                timerTrigger = lowBatteryTimerTrigger,
                onToggleTimerTrigger = onToggleLowBatteryTimerTrigger,
                batteryPercent = lowBatteryPercent,
                onSetBatteryPercent = onSetLowBatteryPercent,
                startMinutes = lowBatteryStartMinutes,
                endMinutes = lowBatteryEndMinutes,
                onSetWindow = onSetLowBatteryWindow,
                isActive = lowBatteryActive,
                isManual = lowBatteryManual,
                currentBatteryPercent = currentBatteryPercent,
                isCharging = isCharging,
                onSetManual = onSetLowBatteryManual
            )

            Spacer(modifier = Modifier.height(36.dp))
        }
    }
}

@Composable
private fun AppearanceSectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall.copy(
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp
        ),
        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f),
        modifier = Modifier.padding(bottom = 8.dp)
    )
}
