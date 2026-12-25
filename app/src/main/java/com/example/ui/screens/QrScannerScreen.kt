package com.example.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.google.android.gms.common.api.ApiException
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import com.google.mlkit.vision.common.InputImage
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * QR Scanner (v1.29.0): scans a QR code with Google Play Services'
 * code scanner — no CAMERA permission and no camera code of our own,
 * the scanner UI is Google's. Shows the scanned text/link with Copy /
 * Open link / Share, and keeps a small local scan history.
 *
 * v1.30.0 smart actions: the result is typed first (see
 * [QrSmartActions.kt]) and the card shows the action that fits — Pay for
 * UPI, Connect for WiFi, Browse for a link, Call for a number, Mail for
 * an email, Maps for a location; plain text and code get Copy/Share only
 * (code is never run). A WiFi password is masked on screen. Tapping a
 * history item re-opens the same result card, and every history item has
 * its own delete button next to Clear all.
 *
 * §8b gallery scan: "Scan from gallery" picks an image (system photo
 * picker on API 33+, GetContent below that — the same pattern as
 * WallpapersScreen, so Android 12 Go is covered) and decodes it on-device
 * with the bundled ML Kit barcode model, QR format only. The result goes
 * through the exact same result card, smart actions and history as a
 * camera scan; no storage permission is needed for either picker.
 *
 * History lives in its own SharedPreferences file ("sp_launcher_qr",
 * key [QrScanHistory.KEY_HISTORY], newest first, capped at 50) — kept
 * out of LauncherPreferences on purpose, so no other worker's storage
 * changes touch it.
 */
@Composable
fun QrScannerScreen(onBack: () -> Unit) {
    val context = LocalContext.current

    var lastResult by remember { mutableStateOf<String?>(null) }
    var status by remember { mutableStateOf<String?>(null) }
    var history by remember { mutableStateOf(QrScanHistory.load(context)) }
    // §8b: true while ML Kit is decoding a gallery image, so the button
    // cannot be tapped again mid-scan.
    var galleryScanning by remember { mutableStateOf(false) }

    // WiFi Connect (v1.30.0): location is only asked when the user taps
    // Connect on a WiFi code — the pending network waits for the answer.
    var pendingWifi by remember { mutableStateOf<QrWifiInfo?>(null) }
    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        val wifi = pendingWifi ?: return@rememberLauncherForActivityResult
        pendingWifi = null
        if (granted) {
            Toast.makeText(context, qrConnectWifi(context, wifi), Toast.LENGTH_LONG).show()
        } else {
            Toast.makeText(
                context,
                "Location permission is needed to connect to WiFi — you can allow it in Settings",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    fun connectWifi(wifi: QrWifiInfo) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            Toast.makeText(context, "Android 10 or above is needed to connect to WiFi", Toast.LENGTH_LONG).show()
            return
        }
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        ) {
            Toast.makeText(context, qrConnectWifi(context, wifi), Toast.LENGTH_LONG).show()
        } else {
            pendingWifi = wifi
            locationPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
        }
    }

    // One entry point for every scan (camera and gallery alike), so both
    // show the same result card / smart actions and land in the same history.
    fun onScanResult(text: String) {
        lastResult = text
        history = QrScanHistory.add(context, text)
    }

    fun startScan() {
        status = null
        GmsBarcodeScanning.getClient(context)
            .startScan()
            .addOnSuccessListener { barcode ->
                val text = barcode.rawValue
                if (text.isNullOrBlank()) {
                    status = "Nothing was scanned — please try again."
                    return@addOnSuccessListener
                }
                onScanResult(text)
            }
            .addOnFailureListener { error ->
                status = if (error is ApiException) {
                    // Play Services missing, outdated or disabled: the
                    // scanner cannot run on this phone.
                    "Google Play Services is needed to scan QR codes — Play Services is not available on this phone, or it needs an update."
                } else {
                    "Scan failed — please try again."
                }
            }
    }

    // §8b: decode a picked gallery image with the bundled ML Kit model,
    // QR format only. A fresh scanner per image, closed when the task
    // completes, so no native model stays loaded between scans.
    fun scanGalleryImage(uri: Uri?) {
        if (uri == null) return // picker cancelled — nothing to do
        status = null
        galleryScanning = true
        val image = try {
            InputImage.fromFilePath(context, uri)
        } catch (_: Exception) {
            galleryScanning = false
            status = "Could not read this image. Please try another image."
            return
        }
        val options = BarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
            .build()
        val scanner = BarcodeScanning.getClient(options)
        scanner.process(image)
            .addOnSuccessListener { barcodes ->
                // If the image holds more than one QR code, the first
                // readable one wins — same single-result card as camera.
                val text = barcodes.firstNotNullOfOrNull { barcode ->
                    barcode.rawValue?.takeIf { it.isNotBlank() }
                }
                if (text == null) {
                    status = "No QR code found in this image"
                } else {
                    onScanResult(text)
                }
            }
            .addOnFailureListener {
                status = "Could not read this image. Please try another image."
            }
            .addOnCompleteListener {
                galleryScanning = false
                scanner.close()
            }
    }

    // §8b: gallery picker — system photo picker on API 33+, GetContent
    // below that (same pattern as WallpapersScreen). PickVisualMedia is an
    // activity-ktx contract (activity-compose 1.13.0 here), but the native
    // picker itself only exists on API 33+ / via a Play Services backport
    // that Android 12 Go phones may not have, so the GetContent fallback
    // is the safe route there. Neither needs a storage permission.
    val pickGalleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri -> scanGalleryImage(uri) }
    val pickGalleryLegacyLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri -> scanGalleryImage(uri) }

    fun launchGalleryPicker() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pickGalleryLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        } else {
            pickGalleryLegacyLauncher.launch("image/*")
        }
    }

    fun copy(text: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("QR scan", text))
        Toast.makeText(context, "Copied", Toast.LENGTH_SHORT).show()
    }

    fun share(text: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(intent, "Share"))
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 18.dp)
            .testTag("qr_scanner_screen")
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("qr_scanner_back_btn")) {
                    Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                }
                Text(
                    text = "QR Scanner",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
                )
            }

            Text(
                text = "Scan a QR code — UPI, WiFi, link, number or text, with the right button for each type. No camera permission is needed.",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
            )

            Spacer(modifier = Modifier.height(14.dp))

            Button(
                onClick = { startScan() },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("qr_scanner_scan_btn")
            ) {
                Icon(Icons.Default.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Scan QR Code")
            }

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedButton(
                onClick = { launchGalleryPicker() },
                enabled = !galleryScanning,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("qr_scanner_gallery_btn")
            ) {
                Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (galleryScanning) "Scanning image…" else "Scan from gallery")
            }

            status?.let {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = it,
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }

        lastResult?.let { result ->
            // v1.30.0 smart actions: the type chip + the action that fits.
            // WiFi shows its password masked; Copy/Share still use the raw text.
            // NOTE: detection must run inside item{} — the let{} block is not a
            // @Composable context, so remember() cannot be called here.
            item {
                val detected = detectQrResult(result)
                Spacer(modifier = Modifier.height(16.dp))
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("Scan result", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = detected.kind.chipLabel,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(text = detected.displayText, fontSize = 14.sp)
                        Spacer(modifier = Modifier.height(10.dp))
                        Row {
                            when (detected.kind) {
                                QrKind.UPI -> TextButton(onClick = { qrPayUpi(context, result) }) {
                                    Text("Pay")
                                }
                                QrKind.WIFI -> TextButton(
                                    onClick = { detected.wifi?.let { connectWifi(it) } }
                                ) {
                                    Text("Connect")
                                }
                                QrKind.LINK -> TextButton(onClick = { qrOpenLink(context, result) }) {
                                    Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Browse")
                                }
                                QrKind.PHONE -> TextButton(
                                    onClick = { detected.phoneDigits?.let { qrDial(context, it) } }
                                ) {
                                    Text("Call")
                                }
                                QrKind.EMAIL -> TextButton(
                                    onClick = { detected.email?.let { qrSendMail(context, it) } }
                                ) {
                                    Text("Mail")
                                }
                                QrKind.GEO -> TextButton(onClick = { qrOpenMaps(context, result) }) {
                                    Text("Maps")
                                }
                                QrKind.AMOUNT, QrKind.CODE, QrKind.TEXT -> {
                                    // No primary action: a bare ₹ amount has no
                                    // payee, and code is never run — Copy only.
                                }
                            }
                            TextButton(onClick = { copy(result) }) {
                                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Copy")
                            }
                            TextButton(onClick = { share(result) }) {
                                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Share")
                            }
                        }
                    }
                }
            }
        }

        if (history.isNotEmpty()) {
            item {
                Spacer(modifier = Modifier.height(18.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "SCAN HISTORY (${history.size})",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.sp),
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = {
                        QrScanHistory.clear(context)
                        history = emptyList()
                        lastResult = null
                    }) {
                        Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Clear")
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
            }
            items(history, key = { it.atMillis.toString() + it.text.hashCode() }) { entry ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .clickable { lastResult = entry.text }
                        .testTag("qr_history_row"),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = entry.text,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 2
                            )
                            Text(
                                text = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())
                                    .format(Date(entry.atMillis)),
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                            )
                        }
                        // v1.30.0: per-item clear — only this entry goes,
                        // the rest of the history stays.
                        IconButton(
                            onClick = { history = QrScanHistory.remove(context, entry) },
                            modifier = Modifier.testTag("qr_history_delete_btn")
                        ) {
                            Icon(
                                Icons.Default.Delete,
                                contentDescription = "Delete this scan",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(30.dp))
        }
    }
}

/** One past scan. */
data class QrScanEntry(val text: String, val atMillis: Long)

/** The scan history store: its own prefs file, newest first, capped at 50. */
object QrScanHistory {
    private const val PREFS = "sp_launcher_qr"
    const val KEY_HISTORY = "qr_history_v129"
    const val MAX_HISTORY = 50

    fun load(context: Context): List<QrScanEntry> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_HISTORY, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    add(QrScanEntry(text = obj.getString("text"), atMillis = obj.getLong("atMillis")))
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    /** Adds one scan at the top and returns the new history. */
    fun add(context: Context, text: String): List<QrScanEntry> {
        val updated = (listOf(QrScanEntry(text, System.currentTimeMillis())) + load(context))
            .distinctBy { it.text }
            .take(MAX_HISTORY)
        save(context, updated)
        return updated
    }

    fun clear(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().remove(KEY_HISTORY).apply()
    }

    /** Removes one entry (v1.30.0 per-item clear) and returns the new history. */
    fun remove(context: Context, entry: QrScanEntry): List<QrScanEntry> {
        val updated = load(context).filterNot { it.text == entry.text && it.atMillis == entry.atMillis }
        save(context, updated)
        return updated
    }

    /** Replaces the stored history (v1.40.0 merge import writes its result here). */
    fun saveAll(context: Context, history: List<QrScanEntry>) = save(context, history)

    private fun save(context: Context, history: List<QrScanEntry>) {
        val array = JSONArray()
        for (entry in history) {
            array.put(JSONObject().apply {
                put("text", entry.text)
                put("atMillis", entry.atMillis)
            })
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_HISTORY, array.toString()).apply()
    }
}
