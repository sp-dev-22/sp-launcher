package com.example.ui.components

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.util.ExactAlarms
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Small form pieces shared by the Alerts and Tasks screens (and the Widgets sheet's
 * "Date opens" row). Moved here in v1.16.0 when Alerts/Tasks left the Widgets sheet,
 * so the date picker and chips are not copied into every screen.
 */
@Composable
fun ChoiceChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.surfaceVariant
            )
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            color = if (selected) MaterialTheme.colorScheme.onPrimary
            else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

fun formatDateTime(millis: Long): String =
    SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(millis))

/**
 * The exact-alarm hint (v1.17.0): shown next to a reminder picker only when a
 * reminder is set AND exact alarms are unavailable (Android 12+, permission not
 * granted). One tap opens the system page to allow them. It never blocks
 * saving — without the permission the reminder simply rings inexactly.
 */
@Composable
fun ExactAlarmHint(reminderSet: Boolean) {
    if (!reminderSet) return
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
    val context = LocalContext.current
    if (ExactAlarms.canScheduleExact(context)) return
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "May ring late — exact alarms are off.",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(4.dp))
        TextButton(onClick = { ExactAlarms.openSettings(context) }) {
            Text("Allow")
        }
    }
}

/**
 * The exact-alarm status card (v1.32.0): shown in the Auto Reply bot
 * settings so the user can see whether exact alarms are allowed. Without
 * them the 1-minute auto-save reminder runs on an inexact alarm and Doze
 * can delay it — the second half of "alert not working". One tap opens
 * the system page to allow them. Below Android 12 exact alarms need no
 * permission, so the card always shows ON there.
 */
@Composable
fun ExactAlarmStatusCard() {
    val context = LocalContext.current
    val allowed = ExactAlarms.canScheduleExact(context)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (allowed) MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
                else MaterialTheme.colorScheme.error.copy(alpha = 0.10f)
            )
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Text(
            text = if (allowed) {
                "Exact alarms ON hain — 1 minute wala reminder time par aayega"
            } else {
                "Exact alarms OFF hain — 1 minute wala reminder late ho sakta hai"
            },
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold
        )
        if (!allowed) {
            Spacer(modifier = Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Settings me jaakar exact alarms allow karein, warna Doze me reminder delay ho sakta hai.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = { ExactAlarms.openSettings(context) },
                    modifier = Modifier.testTag("exact_alarm_allow_btn")
                ) {
                    Text("Allow", fontSize = 12.sp)
                }
            }
        }
    }
}

fun showDateTimePicker(context: Context, initial: Long?, onPicked: (Long) -> Unit) {
    val base = Calendar.getInstance().apply { if (initial != null) timeInMillis = initial }
    DatePickerDialog(
        context,
        { _, year, month, day ->
            val picked = Calendar.getInstance().apply {
                timeInMillis = base.timeInMillis
                set(Calendar.YEAR, year)
                set(Calendar.MONTH, month)
                set(Calendar.DAY_OF_MONTH, day)
            }
            TimePickerDialog(
                context,
                { _, hour, minute ->
                    picked.set(Calendar.HOUR_OF_DAY, hour)
                    picked.set(Calendar.MINUTE, minute)
                    picked.set(Calendar.SECOND, 0)
                    picked.set(Calendar.MILLISECOND, 0)
                    onPicked(picked.timeInMillis)
                },
                base.get(Calendar.HOUR_OF_DAY),
                base.get(Calendar.MINUTE),
                false
            ).show()
        },
        base.get(Calendar.YEAR),
        base.get(Calendar.MONTH),
        base.get(Calendar.DAY_OF_MONTH)
    ).show()
}
