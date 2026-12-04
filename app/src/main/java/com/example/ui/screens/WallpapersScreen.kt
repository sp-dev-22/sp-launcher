package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Image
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.model.CssWallpaper
import com.example.data.model.CssWallpapers
import com.example.data.model.ImageWallpaper
import com.example.data.model.ImageWallpaperSource
import com.example.data.model.ImageWallpapers
import com.example.ui.LauncherViewModel
import com.example.ui.theme.LauncherTheme

/**
 * Settings > Wallpapers: image wallpapers (v1.34.0, §17) and CSS
 * wallpapers (v1.33.0, §14).
 *
 * Image wallpapers — 16 bundled AI pictures, or any photo from the
 * gallery — show in BOTH light and dark mode, Android jaisa. CSS
 * wallpapers are just code (no image, no internet) and show only in
 * dark (night) mode. Only one wallpaper source is active at a time:
 * picking an image clears the CSS wallpaper, and picking a CSS
 * wallpaper clears the image (see LauncherViewModel).
 *
 * v1.34.0 fix: this screen's root Column now paints the theme
 * background — before, the page was transparent and the Settings
 * screen's text showed through it.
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
    // v1.34.0: image wallpaper selection ("" = none, "preset:<id>" or
    // "gallery:<uri>").
    val imageSelection by viewModel.imageWallpaperSelection.collectAsState()
    val imageSource = ImageWallpapers.resolve(imageSelection)

    var showAdd by remember { mutableStateOf(false) }
    var deleteId by remember { mutableStateOf<String?>(null) }
    var showDemo by remember { mutableStateOf(false) }

    fun toast(msg: String) = Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()

    // v1.34.0: gallery picker — the system photo picker (API 33+, no
    // permission needed), with a GetContent fallback below API 33. The
    // picked URI is saved with a persistable permission so the wallpaper
    // survives a restart; if the photo is later deleted or the
    // permission is revoked, no image shows (never a broken picture).
    fun onGalleryPicked(uri: Uri?) {
        if (uri == null) return
        try {
            context.contentResolver.takePersistableUriPermission(
                uri, Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        } catch (_: Exception) {
            // Temporary access only on this device — the wallpaper still
            // works until the app process dies.
        }
        viewModel.setImageWallpaperSelection(ImageWallpapers.gallerySelection(uri.toString()))
        toast("Gallery wallpaper lag gaya")
    }
    val pickImageLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri -> onGalleryPicked(uri) }
    val pickImageLegacyLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri -> onGalleryPicked(uri) }
    fun launchGalleryPicker() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pickImageLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        } else {
            pickImageLegacyLauncher.launch("image/*")
        }
    }

    val active = CssWallpapers.resolve(selection, currentTheme.wallpaperId, userWallpapers)

    Column(
        modifier = Modifier
            .fillMaxSize()
            // v1.34.0 fix: the page paints the theme background — without
            // this it was transparent and the Settings screen showed
            // through (like every other screen does it).
            .background(MaterialTheme.colorScheme.background)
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
            text = "Image wallpaper — light aur dark mode dono me dikhta hai. CSS wallpaper sirf dark mode (night mode) me dikhta hai. Ek waqt par ek hi wallpaper lagta hai — image chunoge to CSS hat jayega, CSS chunoge to image hat jayega.",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
        )

        Spacer(modifier = Modifier.height(16.dp))

        // ---- Image wallpapers (v1.34.0) ----
        Text(
            text = "Image wallpapers (${ImageWallpapers.PRESET_WALLPAPERS.size})",
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(8.dp))
        // 4 tiles per row: the 16 pre-sets, then Gallery, then None.
        val imageTiles: List<ImageTile> =
            ImageWallpapers.PRESET_WALLPAPERS.map { ImageTile.Preset(it) } +
                listOf(ImageTile.Gallery, ImageTile.None)
        imageTiles.chunked(4).forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                row.forEach { tile ->
                    when (tile) {
                        is ImageTile.Preset -> ImagePresetTile(
                            wallpaper = tile.wallpaper,
                            selected = imageSource is ImageWallpaperSource.Preset &&
                                imageSource.wallpaper.id == tile.wallpaper.id,
                            onClick = {
                                viewModel.setImageWallpaperSelection(
                                    ImageWallpapers.presetSelection(tile.wallpaper.id)
                                )
                            },
                            modifier = Modifier.weight(1f)
                        )
                        ImageTile.Gallery -> ImageActionTile(
                            label = "Gallery se chuno",
                            imageModel = (imageSource as? ImageWallpaperSource.Gallery)?.uri,
                            selected = imageSource is ImageWallpaperSource.Gallery,
                            onClick = { launchGalleryPicker() },
                            modifier = Modifier.weight(1f),
                            testTag = "wallpaper_image_gallery"
                        )
                        ImageTile.None -> ImageActionTile(
                            label = "Koi nahi",
                            imageModel = null,
                            selected = imageSource is ImageWallpaperSource.None,
                            onClick = { viewModel.setImageWallpaperSelection("") },
                            modifier = Modifier.weight(1f),
                            testTag = "wallpaper_image_none"
                        )
                    }
                }
                // The last row holds only Gallery + None — fill the rest
                // so the tiles keep their width.
                repeat(4 - row.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }

        Spacer(modifier = Modifier.height(8.dp))

        // ---- CSS wallpapers (v1.33.0) — dark mode only ----
        Text(
            text = "CSS wallpapers — sirf dark mode me",
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(8.dp))

        // ---- Mode: follow theme / none ----
        Text(
            text = "CSS wallpaper kaise chunein",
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

        // ---- Pre-set CSS wallpapers ----
        Text(
            text = "CSS pre-set wallpapers (${CssWallpapers.PRESET_WALLPAPERS.size})",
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

/**
 * One tile in the image-wallpaper grid (v1.34.0): a bundled pre-set, the
 * gallery picker, or "none".
 */
private sealed interface ImageTile {
    data class Preset(val wallpaper: ImageWallpaper) : ImageTile
    object Gallery : ImageTile
    object None : ImageTile
}

@Composable
private fun ImagePresetTile(
    wallpaper: ImageWallpaper,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(9f / 16f)
                .clip(RoundedCornerShape(8.dp))
                .border(
                    width = if (selected) 2.dp else 1.dp,
                    color = if (selected) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(8.dp)
                )
                .clickable { onClick() }
        ) {
            AsyncImage(
                model = wallpaper.resId,
                contentDescription = wallpaper.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            if (selected) {
                ImageTileCheckBadge()
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = wallpaper.name,
            fontSize = 10.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ImageActionTile(
    label: String,
    /** The picked gallery picture to show, or null for the plain tile. */
    imageModel: Any?,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(9f / 16f)
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                shape = RoundedCornerShape(8.dp)
            )
            .clickable { onClick() }
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        if (imageModel != null) {
            AsyncImage(
                model = imageModel,
                contentDescription = label,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(4.dp)
            ) {
                Icon(
                    Icons.Default.Image,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = label,
                    fontSize = 10.sp,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
        if (selected) {
            ImageTileCheckBadge()
        }
    }
}

@Composable
private fun BoxScope.ImageTileCheckBadge() {
    Box(
        modifier = Modifier
            .align(Alignment.TopEnd)
            .padding(4.dp)
            .size(20.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primary),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            Icons.Default.Check,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.size(14.dp)
        )
    }
}
