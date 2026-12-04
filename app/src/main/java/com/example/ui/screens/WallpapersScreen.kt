package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CssWallpaper
import com.example.data.model.CssWallpapers
import com.example.ui.LauncherViewModel
import com.example.ui.theme.LauncherTheme

/**
 * Settings > Wallpapers (v1.33.0, §14): CSS wallpapers.
 *
 * A wallpaper is just CSS code — no image, no internet. It works with ANY
 * theme: the theme and the wallpaper are chosen independently (changing the
 * theme never forces a wallpaper change). "Theme ke saath" follows the
 * theme (each theme has its own matching pre-set); or pick any wallpaper
 * fixed, or none. The user can add their own: copy the demo CSS below,
 * give it to an AI outside the launcher, get new CSS back, paste it here.
 * Broken CSS shows an error and never saves — it can never crash.
 * Wallpapers are dark by design, so they only show in dark (night) mode.
 */
@Composable
fun WallpapersScreen(
    viewModel: LauncherViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val scrollState = rememberScrollState()

    val selection by viewModel.cssWallpaperSelection.collectAsState()
    val userWallpapers by viewModel.cssWallpapers.collectAsState()
    val themeKey by viewModel.themeKey.collectAsState()
    val currentTheme = LauncherTheme.fromKey(themeKey)

    var showAdd by remember { mutableStateOf(false) }
    var deleteId by remember { mutableStateOf<String?>(null) }
    var showDemo by remember { mutableStateOf(false) }

    fun toast(msg: String) = Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()

    val active = CssWallpapers.resolve(selection, currentTheme.wallpaperId, userWallpapers)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("wallpapers_back_btn")) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Back")
            }
            Text(
                text = "Wallpapers",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
            )
        }

        Text(
            text = "CSS wallpaper — koi image nahi, sirf code. Kisi bhi theme ke saath koi bhi wallpaper chalega. Wallpaper sirf dark mode (night mode) me dikhta hai.",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
        )

        Spacer(modifier = Modifier.height(16.dp))

        // ---- Mode: follow theme / none ----
        Text(
            text = "Wallpaper kaise chunein",
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(8.dp))
        ModeRow(
            selected = selection == CssWallpapers.SELECTION_FOLLOW_THEME,
            title = "Theme ke saath",
            subtitle = "Theme badalte hi wallpaper bhi badlega — ${currentTheme.label} theme ke saath ${currentTheme.label} wallpaper",
            onClick = { viewModel.setCssWallpaperSelection(CssWallpapers.SELECTION_FOLLOW_THEME) },
            testTag = "wallpaper_mode_follow_theme"
        )
        ModeRow(
            selected = selection == CssWallpapers.SELECTION_NONE,
            title = "Koi wallpaper nahi",
            subtitle = "Saada background — wallpaper band",
            onClick = { viewModel.setCssWallpaperSelection(CssWallpapers.SELECTION_NONE) },
            testTag = "wallpaper_mode_none"
        )

        Spacer(modifier = Modifier.height(16.dp))

        // ---- Pre-set wallpapers ----
        Text(
            text = "Pre-set wallpapers (${CssWallpapers.PRESET_WALLPAPERS.size})",
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(8.dp))
        CssWallpapers.PRESET_WALLPAPERS.forEach { wallpaper ->
            WallpaperCard(
                wallpaper = wallpaper,
                selected = active?.id == wallpaper.id,
                onClick = { viewModel.setCssWallpaperSelection(wallpaper.id) },
                onDelete = null,
                testTag = "wallpaper_preset_${wallpaper.id}"
            )
            Spacer(modifier = Modifier.height(10.dp))
        }

        // ---- User-added wallpapers ----
        if (userWallpapers.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Mere wallpapers (${userWallpapers.size})",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(8.dp))
            userWallpapers.forEach { wallpaper ->
                WallpaperCard(
                    wallpaper = wallpaper,
                    selected = active?.id == wallpaper.id,
                    onClick = { viewModel.setCssWallpaperSelection(wallpaper.id) },
                    onDelete = { deleteId = wallpaper.id },
                    testTag = "wallpaper_user_${wallpaper.id}"
                )
                Spacer(modifier = Modifier.height(10.dp))
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        Button(
            onClick = { showAdd = true },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("wallpaper_add_btn")
        ) {
            Text("Naya wallpaper add karein")
        }

        Spacer(modifier = Modifier.height(20.dp))

        // ---- Demo CSS: copy it, give it to an AI, paste the new CSS back ----
        Text(
            text = "Naya wallpaper kaise banwayein",
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Neeche wala demo CSS copy karke kisi AI (jaise Muse, ChatGPT) ko do aur kaho: \"Isi format me ek naya wallpaper banao — theme: [Ocean/Pink/...], mood: [jaise raat ka samundar].\" AI ka diya CSS upar \"Naya wallpaper add karein\" se paste kar lo.",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f)
        )
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = {
                    clipboardManager.setText(AnnotatedString(CssWallpapers.DEMO_WALLPAPER_CSS))
                    toast("Demo CSS copy ho gaya")
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("wallpaper_demo_copy_btn")
            ) {
                Icon(Icons.Default.ContentCopy, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Demo CSS copy karein")
            }
            OutlinedButton(
                onClick = { showDemo = !showDemo },
                modifier = Modifier.testTag("wallpaper_demo_show_btn")
            ) {
                Text(if (showDemo) "Chhupayein" else "Dekhein")
            }
        }
        if (showDemo) {
            Spacer(modifier = Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                    .padding(12.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = CssWallpapers.DEMO_WALLPAPER_CSS,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        Spacer(modifier = Modifier.height(36.dp))
    }

    // ---- Add a wallpaper ----
    if (showAdd) {
        AddWallpaperDialog(
            onDismiss = { showAdd = false },
            onSave = { name, css ->
                val error = CssWallpapers.validateCss(css)
                if (error != null) return@AddWallpaperDialog error
                val wallpaper = CssWallpaper(
                    id = java.util.UUID.randomUUID().toString(),
                    name = name.ifBlank { "Mera wallpaper" },
                    css = css.trim(),
                    createdAtMillis = System.currentTimeMillis()
                )
                viewModel.addCssWallpaper(wallpaper)
                viewModel.setCssWallpaperSelection(wallpaper.id)
                toast("Wallpaper add ho gaya")
                showAdd = false
                null
            }
        )
    }

    // ---- Delete a user-added wallpaper ----
    deleteId?.let { id ->
        val wallpaper = userWallpapers.firstOrNull { it.id == id }
        AlertDialog(
            onDismissRequest = { deleteId = null },
            title = { Text("Wallpaper delete karein?") },
            text = { Text("\"${wallpaper?.name ?: ""}\" hamesha ke liye delete ho jayega.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteCssWallpaper(id)
                    deleteId = null
                    toast("Wallpaper delete ho gaya")
                }) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { deleteId = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun ModeRow(
    selected: Boolean,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .padding(vertical = 6.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Spacer(modifier = Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Text(
                text = subtitle,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
            )
        }
    }
}

@Composable
private fun WallpaperCard(
    wallpaper: CssWallpaper,
    selected: Boolean,
    onClick: () -> Unit,
    onDelete: (() -> Unit)?,
    testTag: String
) {
    val shades = remember(wallpaper.css) { CssWallpapers.parseShades(wallpaper.css) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                shape = RoundedCornerShape(12.dp)
            )
            .clickable { onClick() }
            .padding(10.dp)
            .testTag(testTag)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Brush.linearGradient(colors = shades))
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = wallpaper.name, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                if (selected) {
                    Text(
                        text = "Selected hai",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            if (selected) {
                Icon(
                    Icons.Default.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            if (onDelete != null) {
                IconButton(onClick = onDelete, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete")
                }
            }
        }
    }
}

@Composable
private fun AddWallpaperDialog(
    onDismiss: () -> Unit,
    /** Returns the error to show, or null when the wallpaper was saved. */
    onSave: (name: String, css: String) -> String?
) {
    var name by remember { mutableStateOf("") }
    var css by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Naya wallpaper") },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Naam") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("wallpaper_add_name")
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = css,
                    onValueChange = { css = it; error = null },
                    label = { Text("CSS paste karein") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .testTag("wallpaper_add_css")
                )
                if (error != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = error!!,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                error = onSave(name, css)
            }) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
