package com.example.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 2027 Special dialogs (v1.42.0): the SP DEV 22 greeting letter (auto
 * once in January 2027, reopenable from Settings that month) and the
 * Cyber Security Alert (permanent, in Settings all year). Simple English
 * for users everywhere, with a line or two of Hindi in the greeting.
 */

@Composable
fun Greeting2027Dialog(
    onDismiss: () -> Unit,
    onOpenCyberAlert: () -> Unit,
    onOpenWallpapers: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("🎉 Happy New Year 2027!", fontWeight = FontWeight.Bold)
        },
        text = {
            Column(modifier = Modifier.scrollablePopupContent()) {
                Text(
                    "नव वर्ष की शुभकामनाएँ! 🙏",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    "Dear friend,\n\n" +
                        "Thank you for keeping SP Launcher on your phone. " +
                        "May 2027 bring you good health, success in your studies and work, " +
                        "and many reasons to smile.\n\n" +
                        "To celebrate, this update carries 27 brand-new wallpapers made " +
                        "only for 2027 — one of them is already on your Home screen. " +
                        "The other 26 are waiting in Settings > Wallpapers.\n\n" +
                        "One request for the new year: stay alert. Online fraud is " +
                        "growing fast, so please read our short Cyber Security Alert " +
                        "and share it with your family.\n\n" +
                        "With best wishes,\nSP DEV 22",
                    fontSize = 13.sp
                )
                Spacer(modifier = Modifier.height(12.dp))
                TextButton(
                    onClick = onOpenCyberAlert,
                    modifier = Modifier.testTag("greeting_open_cyber")
                ) { Text("🛡️ Cyber Security Alert पढ़ें") }
                TextButton(
                    onClick = onOpenWallpapers,
                    modifier = Modifier.testTag("greeting_open_wallpapers")
                ) { Text("27 Wallpapers देखें") }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("greeting_dismiss")
            ) { Text("Thank you!") }
        }
    )
}

@Composable
fun CyberSecurityAlertDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("🛡️ Cyber Security Alert 2027", fontWeight = FontWeight.Bold)
        },
        text = {
            Column(modifier = Modifier.scrollablePopupContent()) {
                Text(
                    "Online crime is growing every year. A little care keeps " +
                        "your money and your accounts safe. Please remember:",
                    fontSize = 13.sp
                )
                Spacer(modifier = Modifier.height(10.dp))
                CYBER_POINTS.forEach { point ->
                    Text("•  $point", fontSize = 13.sp)
                    Spacer(modifier = Modifier.height(7.dp))
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    "If fraud happens, act fast: call 1930, inform your bank, " +
                        "and file a complaint at cybercrime.gov.in.",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(8.dp))
                TextButton(
                    onClick = {
                        try {
                            context.startActivity(
                                Intent(Intent.ACTION_DIAL, Uri.parse("tel:1930"))
                            )
                        } catch (_: Exception) {
                        }
                    },
                    modifier = Modifier.testTag("cyber_call_1930")
                ) { Text("📞 Call 1930 (cyber fraud helpline)") }
                TextButton(
                    onClick = {
                        try {
                            context.startActivity(
                                Intent(
                                    Intent.ACTION_VIEW,
                                    Uri.parse("https://cybercrime.gov.in")
                                )
                            )
                        } catch (_: Exception) {
                        }
                    },
                    modifier = Modifier.testTag("cyber_open_portal")
                ) { Text("🌐 Open cybercrime.gov.in") }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    "Stay alert, stay safe. — SP DEV 22",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("cyber_dismiss")
            ) { Text("I understand") }
        }
    )
}

private val CYBER_POINTS = listOf(
    "Never share OTP, PIN or CVV with anyone. Your bank will never ask for them — anyone who asks is a thief.",
    "Receiving money never needs a UPI PIN. If someone asks for your PIN to \"send\" you money, your money will go out, not come in.",
    "\"Digital arrest\" is fake. No police, CBI or court officer arrests anyone on a video call. Cut such calls at once.",
    "Never install screen-sharing apps (like AnyDesk or TeamViewer) because a caller told you to. They can see your OTPs and empty your account.",
    "Do not open WhatsApp APK files or links about KYC, electricity bills, parcels, jobs or loans. Real companies do not work this way.",
    "Do not scan unknown QR codes to receive money, and check the name carefully before every UPI payment.",
    "Keep your phone and apps updated, use a screen lock, and turn on two-step verification for WhatsApp and email."
)
