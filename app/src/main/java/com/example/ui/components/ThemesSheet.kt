package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.NEUTRAL_SHADES
import com.example.ui.theme.ThemeShades

/**
 * The Themes section of the Appearance screen (v1.41.0; before that
 * the Themes sheet, v1.37.0 §30): fixed themes are gone, so there is
 * no palette to pick — the three colour roles (Dark, Lite, Lighter)
 * come from the current wallpaper and change with it. This section
 * shows those live roles and holds Night Mode. Behaviour untouched
 * by the Appearance merge — only its home moved.
 */
@Composable
fun ThemesSection(
    wallpaperShades: ThemeShades?,
    hasWallpaper: Boolean,
    isDarkTheme: Boolean,
    onToggleNightMode: (Boolean) -> Unit,
) {
    val shades = wallpaperShades ?: NEUTRAL_SHADES

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("themes_section")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Night Mode", style = MaterialTheme.typography.bodyLarge)
            Switch(checked = isDarkTheme, onCheckedChange = onToggleNightMode)
        }

        HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

        // The live colour roles, read from the current wallpaper.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp, horizontal = 4.dp)
                .testTag("theme_wallpaper_colours"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(shades.dark)
                )
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(shades.lite)
                )
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(shades.lighter)
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Wallpaper Colours",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (hasWallpaper) {
                        "Dark, Lite and Lighter follow your wallpaper — " +
                            "change the wallpaper and the colours change with it"
                    } else {
                        "No wallpaper applied, so colours are neutral — " +
                            "apply one in Settings > Wallpapers"
                    },
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                )
            }
        }
    }
}
