package com.example.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * The What's New popup (v1.17.0): shown once after an update, never again until
 * the next one. The list is hardcoded per version — update it when the version
 * changes. Dismissing by any means (Got it, Back, tap outside) records the
 * version, so it can never re-show for the same version.
 */
@Composable
fun WhatsNewDialog(
    versionName: String,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                "What's new in $versionName",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column {
                Text(
                    "This update brings:",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                )
                Spacer(modifier = Modifier.height(8.dp))
                WHAT_S_NEW_1_19_4.forEach { line ->
                    Text("- $line", fontSize = 13.sp)
                    Spacer(modifier = Modifier.height(4.dp))
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("whats_new_dismiss")
            ) { Text("Got it") }
        }
    )
}

private val WHAT_S_NEW_1_19_2 = listOf(
    "Launcher aur simple ho gaya hai."
)

private val WHAT_S_NEW_1_19_4 = listOf(
    "Aaj ka Task: subah 1 se 3 task chuno, din bhar tick karo. Home par ek chhota card — \"Aaj 2/3 pure\".",
    "Motivation with a reward: task pura karte hi ek best comedy film ka naam unlock hota hai (Bollywood + Hollywood, offline list). Ek hi film ek hafte me dobara nahi aati.",
    "Focus timer: kisi bhi chune hue task par 15 / 25 / 45 minute ka timer. Khatam hone par ek notification, aur countdown app band karne par bhi sahi rehta hai.",
    "Streak: roz sab task pure = streak badhta hai. Chhut gaya to streak tootta hai, lekin best record dikhta rehta hai.",
    "Do halke reminders: subah 08:30 par aaj ke tasks, shaam 19:00 par jo bacha hai — daant nahi, sirf yaad.",
    "Koi naya permission nahi, internet ki zaroorat nahi — sab kuch offline chalta hai."
)
