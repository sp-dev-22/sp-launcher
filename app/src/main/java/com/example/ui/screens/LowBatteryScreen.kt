package com.example.ui.screens

import android.app.TimePickerDialog
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Settings > Low Battery Mode (v1.36.0, FUTURE_UPDATES §25).
 *
 * Its own section, separate from Automatics (user, 2026-12-07):
 * separate Battery-trigger and Timer-trigger toggles (v1.38.0, §32),
 * the mode's current status, and a
 * manual turn on/off now control. When the mode turns on, the
 * wallpaper goes off (colours fall back to neutral), Day Mode switches
 * to Night Mode, Diwali animations turn off and
 * Automatics turn off; when it turns off, everything is restored
 * exactly as it was. Both changes show a notification.
 */
@Composable
fun LowBatteryScreen(
    batteryTrigger: Boolean,
    onToggleBatteryTrigger: (Boolean) -> Unit,
    timerTrigger: Boolean,
    onToggleTimerTrigger: (Boolean) -> Unit,
    batteryPercent: Int,
    onSetBatteryPercent: (Int) -> Unit,
    startMinutes: Int,
    endMinutes: Int,
    onSetWindow: (Int, Int) -> Unit,
    isActive: Boolean,
    isManual: Boolean,
    currentBatteryPercent: Int,
    isCharging: Boolean,
    onSetManual: (Boolean) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scrollState = rememberScrollState()
    // Slider position while dragging; committed on release so the
    // trigger does not flap through every value in between.
    var sliderPercent by remember(batteryPercent) {
        mutableFloatStateOf(batteryPercent.toFloat())
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(scrollState)
            .testTag("low_battery_screen")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp, horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("low_battery_back_btn")) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Back")
            }
            Text(
                text = "Low Battery Mode",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                modifier = Modifier.weight(1f)
            )
        }

        Column(modifier = Modifier.padding(horizontal = 20.dp)) {
            Text(
                text = "When it turns on: no wallpaper (neutral colours), Night Mode, " +
                    "Diwali animations off and Automatics off. When it turns " +
                    "off, everything comes back exactly as it was. You get a " +
                    "notification both times.",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
            )

            Spacer(modifier = Modifier.height(16.dp))

            // ---- Current status ----
            SectionTitle("STATUS")
            Text(
                text = when {
                    isActive && isManual -> "Low Battery Mode is ON (turned on by you)"
                    isActive -> "Low Battery Mode is ON (auto)"
                    else -> "Low Battery Mode is OFF"
                },
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                modifier = Modifier.testTag("low_battery_status")
            )
            Text(
                text = buildString {
                    if (currentBatteryPercent >= 0) {
                        append("Battery now: $currentBatteryPercent%")
                    } else {
                        append("Battery level unknown")
                    }
                    if (isCharging) append(" · charging")
                },
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
            )
            Spacer(modifier = Modifier.height(10.dp))
            if (isActive) {
                OutlinedButton(
                    onClick = { onSetManual(false) },
                    modifier = Modifier.fillMaxWidth().testTag("low_battery_turn_off_btn")
                ) { Text("Turn off now — restore everything") }
            } else {
                Button(
                    onClick = { onSetManual(true) },
                    modifier = Modifier.fillMaxWidth().testTag("low_battery_turn_on_btn")
                ) { Text("Turn on now") }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 14.dp))

            // ---- Auto start triggers (v1.38.0, §32: separate toggles) ----
            SectionTitle("AUTO START")
            SwitchRow(
                title = "Battery trigger",
                subtitle = "Start by itself when the battery falls to the " +
                    "level below. Charging ends an auto-started mode.",
                checked = batteryTrigger,
                onCheckedChange = onToggleBatteryTrigger,
                testTag = "low_battery_battery_trigger_switch"
            )
            if (batteryTrigger) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Battery percentage: ${sliderPercent.roundToInt()}%",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = FontWeight.SemiBold
                    ),
                    modifier = Modifier.testTag("low_battery_percent_label")
                )
                Text(
                    text = "Turn on when the battery falls to this level or below.",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                )
                Slider(
                    value = sliderPercent,
                    onValueChange = { sliderPercent = it },
                    onValueChangeFinished = {
                        onSetBatteryPercent(sliderPercent.roundToInt())
                    },
                    valueRange = 5f..95f,
                    steps = 17,
                    modifier = Modifier.fillMaxWidth().testTag("low_battery_percent_slider")
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            SwitchRow(
                title = "Timer trigger",
                subtitle = "Start by itself between the times below, every day.",
                checked = timerTrigger,
                onCheckedChange = onToggleTimerTrigger,
                testTag = "low_battery_timer_trigger_switch"
            )
            if (timerTrigger) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Time duration",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = FontWeight.SemiBold
                    )
                )
                Text(
                    text = "Turn on between these times, every day.",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                )
                TimeRow(
                    label = "From",
                    minutes = startMinutes,
                    onPick = { onSetWindow(it, endMinutes) }
                )
                TimeRow(
                    label = "Until",
                    minutes = endMinutes,
                    onPick = { onSetWindow(startMinutes, it) }
                )
            }
            if (!batteryTrigger && !timerTrigger) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Both triggers are off, so the mode never starts " +
                        "by itself. You can still turn it on by hand above.",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                )
            }

            Spacer(modifier = Modifier.height(36.dp))
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall.copy(
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp
        ),
        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f),
        modifier = Modifier.padding(bottom = 6.dp)
    )
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                )
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun TimeRow(label: String, minutes: Int, onPick: (Int) -> Unit) {
    val context = LocalContext.current
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable { pickTime(context, minutes, onPick) }
                .padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Text(
                text = formatMinutes(minutes),
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

private fun formatMinutes(minutes: Int): String {
    val cal = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, minutes / 60)
        set(Calendar.MINUTE, minutes % 60)
    }
    return SimpleDateFormat("hh:mm a", Locale.getDefault()).format(cal.time)
}

private fun pickTime(context: Context, initialMinutes: Int, onPicked: (Int) -> Unit) {
    TimePickerDialog(
        context,
        { _, hour, minute -> onPicked(hour * 60 + minute) },
        initialMinutes / 60,
        initialMinutes % 60,
        false
    ).show()
}
