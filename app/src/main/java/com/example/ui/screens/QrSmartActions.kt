package com.example.ui.screens

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.net.wifi.WifiManager
import android.net.wifi.WifiNetworkSuggestion
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.core.content.ContextCompat

/**
 * QR Scanner smart actions (v1.30.0): the scanned text is typed first, and
 * the result card shows the action that fits — Pay for UPI, Connect for
 * WiFi, Browse for a link, Call for a phone number, Mail for an email,
 * Maps for a location, Copy/Share for plain text.
 *
 * Detection order (first match wins): UPI → WiFi → tel: → geo: → link →
 * 10-digit mobile → email → ₹ amount → code-like text → plain text.
 *
 * Deliberately NOT done: a bare ₹ amount has no payee, so it gets NO Pay
 * button (Copy only); code-like text is never run — there is no interpreter
 * and running code from a QR would be a security hole, so it is Copy only.
 * A call is always ACTION_DIAL (the dialer opens, the user taps Call) —
 * CALL_PHONE is never used. WiFi Connect only asks for location when the
 * user taps Connect; the WiFi password is masked on screen (Copy/Share
 * still use the raw text, because the user explicitly asked for it).
 */
enum class QrKind(val chipLabel: String) {
    UPI("UPI • Pay"),
    WIFI("WiFi"),
    LINK("Link"),
    PHONE("Phone"),
    EMAIL("Email"),
    GEO("Location"),
    AMOUNT("₹ Amount"),
    CODE("Code"),
    TEXT("Text")
}

/** A parsed `WIFI:S:<ssid>;T:<type>;P:<password>;H:<hidden>;;` code. */
data class QrWifiInfo(val ssid: String, val password: String?, val security: String)

/** What the result card shows for one scan. */
data class QrDetected(
    val kind: QrKind,
    /** What the card shows — the raw text, except WiFi where the password is masked. */
    val displayText: String,
    val wifi: QrWifiInfo? = null,
    /** Normalised 10-digit mobile number, for PHONE. */
    val phoneDigits: String? = null,
    /** The email address, for EMAIL. */
    val email: String? = null
)

private val EMAIL_REGEX =
    Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

private val RUPEE_AMOUNT_REGEX = Regex("^₹\\s?[\\d,]+(\\.\\d{1,2})?$")

/** Words that mark multi-line text as code (never run — Copy only). */
private val CODE_KEYWORDS = listOf(
    "function", "print(", "import ", "class ", "def ", "select ", "return ",
    "public ", "const ", "let ", "var ", "package ", "fun "
)

/** Types the scanned text, first match wins. Never throws. */
fun detectQrResult(raw: String): QrDetected {
    val text = raw.trim()
    val lower = text.lowercase()
    return try {
        when {
            lower.startsWith("upi://") || lower.startsWith("upi:") ->
                QrDetected(QrKind.UPI, text)
            lower.startsWith("wifi:") -> {
                val wifi = parseWifiQr(text)
                if (wifi != null) QrDetected(QrKind.WIFI, maskWifiQr(text), wifi = wifi)
                else QrDetected(QrKind.TEXT, text)
            }
            lower.startsWith("tel:") -> {
                val digits = phoneDigits(text.substringAfter("tel:", ""))
                if (digits != null) QrDetected(QrKind.PHONE, text, phoneDigits = digits)
                else QrDetected(QrKind.TEXT, text)
            }
            lower.startsWith("geo:") -> QrDetected(QrKind.GEO, text)
            lower.startsWith("http://") || lower.startsWith("https://") ->
                QrDetected(QrKind.LINK, text)
            phoneDigits(text) != null ->
                QrDetected(QrKind.PHONE, text, phoneDigits = phoneDigits(text))
            lower.startsWith("mailto:") -> {
                val address = text.substringAfter("mailto:", "").trim()
                if (EMAIL_REGEX.matches(address)) QrDetected(QrKind.EMAIL, text, email = address)
                else QrDetected(QrKind.TEXT, text)
            }
            EMAIL_REGEX.matches(text) -> QrDetected(QrKind.EMAIL, text, email = text)
            RUPEE_AMOUNT_REGEX.matches(text) -> QrDetected(QrKind.AMOUNT, text)
            isCodeLike(text) -> QrDetected(QrKind.CODE, text)
            else -> QrDetected(QrKind.TEXT, text)
        }
    } catch (_: Exception) {
        QrDetected(QrKind.TEXT, text)
    }
}

/**
 * Normalises [text] to a 10-digit Indian mobile number, or null: digits
 * only (spaces, hyphens, brackets and a leading +91 are stripped); the
 * first digit must be 6–9.
 */
fun phoneDigits(text: String): String? {
    val trimmed = text.trim()
    if (!trimmed.matches(Regex("^[+\\d][\\d\\s\\-()]*$"))) return null
    var digits = trimmed.filter { it.isDigit() }
    if (digits.length == 12 && digits.startsWith("91")) digits = digits.substring(2)
    if (digits.length == 10 && digits[0] in '6'..'9') return digits
    return null
}

/** True when [text] looks like code: multi-line with braces, a semicolon or a code keyword. */
fun isCodeLike(text: String): Boolean {
    if (!text.contains('\n')) return false
    val lower = text.lowercase()
    return (text.contains('{') && text.contains('}')) ||
        text.contains(';') ||
        CODE_KEYWORDS.any { it in lower }
}

/**
 * Parses a `WIFI:S:…;T:…;P:…;H:…;;` code (SSID is required); null when it
 * is not a WiFi code. `\;` and `\:` inside a value are unescaped.
 */
fun parseWifiQr(text: String): QrWifiInfo? {
    val trimmed = text.trim()
    if (!trimmed.startsWith("WIFI:", ignoreCase = true)) return null
    val body = trimmed.substringAfter("WIFI:", "").substringBeforeLast(";;")
    if (body.isBlank()) return null
    var ssid: String? = null
    var pass: String? = null
    var sec = ""
    for (field in splitWifiFields(body)) {
        val key = field.substringBefore(':').trim().uppercase()
        val value = field.substringAfter(':', "").trim()
        when (key) {
            "S" -> ssid = unescapeWifi(value)
            "P" -> pass = unescapeWifi(value)
            "T" -> sec = value
        }
    }
    val s = ssid?.ifBlank { null } ?: return null
    return QrWifiInfo(ssid = s, password = pass, security = sec)
}

/** Splits a WiFi body on ';', keeping '\;' inside a value. */
private fun splitWifiFields(body: String): List<String> {
    val out = mutableListOf<String>()
    val cur = StringBuilder()
    var i = 0
    while (i < body.length) {
        val c = body[i]
        if (c == '\\' && i + 1 < body.length) {
            cur.append(c)
            cur.append(body[i + 1])
            i += 2
        } else if (c == ';') {
            out.add(cur.toString())
            cur.clear()
            i++
        } else {
            cur.append(c)
            i++
        }
    }
    if (cur.isNotEmpty()) out.add(cur.toString())
    return out
}

private fun unescapeWifi(value: String): String =
    value.replace("\\;", ";").replace("\\:", ":").replace("\\\\", "\\")

/**
 * The WiFi QR text with its password replaced by dots — what the card
 * shows. Copy/Share still use the raw text; only the display is masked.
 */
fun maskWifiQr(text: String): String {
    if (parseWifiQr(text) == null) return text
    return Regex("(?i)P:[^;]*;").replace(text, "P:••••••;")
}

// ------------------------------------------------------------- actions

/** Opens the UPI code in the user's UPI app (system chooser, no fixed package). */
fun qrPayUpi(context: Context, text: String) {
    try {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(text.trim()))
        context.startActivity(Intent.createChooser(intent, "Pay karein"))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, "Koi UPI app nahi mila", Toast.LENGTH_SHORT).show()
    } catch (_: Exception) {
        Toast.makeText(context, "Pay nahi ho paya", Toast.LENGTH_SHORT).show()
    }
}

/** Opens a link in the browser. */
fun qrOpenLink(context: Context, text: String) {
    val url = text.trim()
    if (!url.startsWith("http://") && !url.startsWith("https://")) {
        Toast.makeText(context, "Ye link nahi hai", Toast.LENGTH_SHORT).show()
        return
    }
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    } catch (_: Exception) {
        Toast.makeText(context, "Link nahi khul paya", Toast.LENGTH_SHORT).show()
    }
}

/** Opens the dialer with the number filled in — the user taps Call. Never a direct call. */
fun qrDial(context: Context, digits: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$digits")))
    } catch (_: Exception) {
        Toast.makeText(context, "Dialer nahi khul paya", Toast.LENGTH_SHORT).show()
    }
}

/** Opens the mail app with the address filled in. */
fun qrSendMail(context: Context, address: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$address")))
    } catch (_: Exception) {
        Toast.makeText(context, "Mail app nahi khula", Toast.LENGTH_SHORT).show()
    }
}

/** Opens a geo: code in the maps app. */
fun qrOpenMaps(context: Context, text: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(text.trim())))
    } catch (_: Exception) {
        Toast.makeText(context, "Maps nahi khul paya", Toast.LENGTH_SHORT).show()
    }
}

/**
 * Adds a WiFi network suggestion for [wifi] (Android 10+). The caller must
 * hold ACCESS_FINE_LOCATION first — the system rejects suggestions without
 * it — and only asks for it when the user taps Connect. Returns a short
 * message for the user: on success the system asks once to allow the
 * network, then connects.
 */
fun qrConnectWifi(context: Context, wifi: QrWifiInfo): String {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
        return "WiFi connect ke liye Android 10 ya upar chahiye"
    }
    if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) !=
        PackageManager.PERMISSION_GRANTED
    ) {
        return "WiFi connect ke liye location permission chahiye"
    }
    return try {
        val manager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            ?: return "WiFi service nahi mila"
        if (wifi.security.uppercase() == "WEP") {
            // WifiNetworkSuggestion does NOT support WEP — there is no
            // setWepPassphrase API at all. Copy the password and open WiFi
            // settings so the user can join the network manually.
            if (!wifi.password.isNullOrBlank()) {
                val clipboard =
                    context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                clipboard?.setPrimaryClip(ClipData.newPlainText("WiFi password", wifi.password))
            }
            try {
                context.startActivity(
                    Intent(Settings.ACTION_WIFI_SETTINGS)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            } catch (_: Exception) {
            }
            return "WEP network auto-connect nahi hota — password copy ho gaya hai, WiFi settings me \"${wifi.ssid}\" se manually connect karein"
        }
        val builder = WifiNetworkSuggestion.Builder().setSsid(wifi.ssid)
        if (!wifi.password.isNullOrBlank()) {
            builder.setWpa2Passphrase(wifi.password)
        }
        val status = manager.addNetworkSuggestions(listOf(builder.build()))
        if (status == WifiManager.STATUS_NETWORK_SUGGESTIONS_SUCCESS) {
            "WiFi suggestion add ho gaya — system prompt par Allow karo, phir \"${wifi.ssid}\" se connect ho jayega"
        } else {
            "WiFi connect nahi ho paya — dobara try karein"
        }
    } catch (_: Exception) {
        "WiFi connect nahi ho paya — dobara try karein"
    }
}
