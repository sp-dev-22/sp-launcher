package com.example.ui.screens

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.graphics.BitmapFactory
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.example.data.model.ImageWallpaperSource
import com.example.data.model.ImageWallpapers
import com.example.ui.LauncherViewModel
import com.example.util.DownloadedWallpapers
import java.io.File

/**
 * Settings > Wallpapers: image wallpapers (v1.34.0, §17) — a website
 * download or any photo from the gallery — shown in BOTH light and
 * dark mode, Android jaisa. (v1.34.1: CSS wallpapers are gone — image
 * wallpapers are the only wallpaper system now. v1.34.2: the bundled
 * pre-sets are gone too — the Downloaded list is the sole wallpaper
 * source in the app; the same pictures live on the website.)
 *
 * v1.34.0 fix: this screen's root Column now paints the theme
 * background — before, the page was transparent and the Settings
 * screen's text showed through it.
 *
 * v1.35.1 fix: the whole page is a LazyColumn now. Before, one plain
 * scrolling Column composed all 100 website rows (and every downloaded
 * tile) at once — 100 thumbnail downloads fired together on open, all
 * bitmaps stayed alive, and the page took long to open, sometimes
 * freezing the launcher (ANR: wait / close). Only visible rows compose
 * and load now, so the page opens fast with all 100 wallpapers kept.
 */
@Composable
fun WallpapersScreen(
    viewModel: LauncherViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current

    // v1.34.0: image wallpaper selection ("" = none, "downloaded:<file>"
    // or "gallery:<uri>"). v1.34.2: "preset:<id>" selections are gone —
    // resolve() treats them as None and applyMigrationV1342 clears them.
    val imageSelection by viewModel.imageWallpaperSelection.collectAsState()
    val imageSource = ImageWallpapers.resolve(imageSelection)

    // v1.34.1: website downloads — only the ones whose file is still on
    // disk get tiles (a restored list with missing files shows nothing).
    val downloadedWallpapers by viewModel.downloadedWallpapers.collectAsState()
    val downloadingId by viewModel.downloadingWallpaperId.collectAsState()
    // v1.35.1: remember the on-disk check — recomputing File.exists() for
    // every file on every recomposition (every download, every tick) is
    // wasted work on the main thread. It only changes when the recorded
    // list changes.
    val downloadedDir = DownloadedWallpapers.dir(context)
    val downloadedFiles = remember(downloadedWallpapers) {
        DownloadedWallpapers.existingFilenames(context, downloadedWallpapers)
    }
    // v1.35.1: "Meri photo N" labels, precomputed once — indexOf() per
    // tile was O(n) per tile inside the grid.
    val myPhotoLabels = remember(downloadedFiles) {
        downloadedFiles.filter { it.startsWith("myphoto_") }
            .withIndex().associate { it.value to (it.index + 1) }
    }
    val downloadedRows = remember(downloadedFiles) { downloadedFiles.chunked(4) }
    // v1.35.1: gallery multi-import progress (LauncherViewModel).
    val importingPhotos by viewModel.importingPhotos.collectAsState()
    // v1.39.0: downloaded-wallpaper delete confirmation (filename +
    // display name). Manual delete only — nothing auto-deletes.
    var pendingDelete by remember { mutableStateOf<Pair<String, String>?>(null) }
    // v1.41.0: select-to-delete / save-to-gallery. Long-press a tile
    // (or tap Select) to enter select mode; tap tiles to tick them.
    var selectMode by remember { mutableStateOf(false) }
    var selectedFiles by remember { mutableStateOf<Set<String>>(emptySet()) }
    var pendingDeleteSelected by remember { mutableStateOf(false) }
    val savingToGallery by viewModel.savingWallpapersToGallery.collectAsState()

    fun toast(msg: String) = Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()

    fun exitSelectMode() {
        selectMode = false
        selectedFiles = emptySet()
    }

    fun saveToGalleryToast(filenames: Collection<String>) {
        viewModel.saveWallpapersToGallery(filenames) { saved, alreadyThere, failed ->
            val parts = mutableListOf<String>()
            if (saved > 0) parts.add("$saved saved to gallery (Pictures/SP Launcher)")
            if (alreadyThere > 0) parts.add("$alreadyThere already in gallery")
            if (failed > 0) parts.add("$failed failed")
            toast(
                if (parts.isEmpty()) "Nothing to save"
                else parts.joinToString(", ")
            )
        }
    }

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
        toast("Gallery wallpaper applied")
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

    // v1.35.0: gallery se kayi photos ek saath — multi-pick (API 33+),
    // with a GetMultipleContents fallback below API 33. Each picked photo
    // is downscaled to 1080x1920 and saved into the launcher's Downloaded
    // list (see LauncherViewModel.importGalleryPhotos), so there is no
    // limit — jitni chaho, utni photos. Failures are counted per photo.
    // v1.35.1: the picker result is acknowledged at once ("Photos mil
    // gayi — import ho raha hai…") and a progress bar shows while the
    // import runs — before, nothing showed until the import finished,
    // so a slow import looked like the picker did nothing at all.
    fun onGalleryPickedMultiple(uris: List<Uri>) {
        if (uris.isEmpty()) return
        toast("Photos received — importing…")
        viewModel.importGalleryPhotos(uris) { added, failed ->
            toast(
                when {
                    added > 0 && failed == 0 -> "$added photos added — see them in Downloaded"
                    added > 0 -> "$added photos added, $failed failed"
                    else -> "Photos could not be added — please try again"
                }
            )
        }
    }
    val pickMultipleLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia()
    ) { uris -> onGalleryPickedMultiple(uris) }
    val pickMultipleLegacyLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetMultipleContents()
    ) { uris -> onGalleryPickedMultiple(uris) }
    fun launchMultiGalleryPicker() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pickMultipleLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        } else {
            pickMultipleLegacyLauncher.launch("image/*")
        }
    }

    // v1.35.1: LazyColumn — only the rows on screen compose and load
    // their thumbnails; the 100-row website list used to compose all at
    // once (see the file header). Everything below is the same content
    // as before, only grouped into lazy items.
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            // v1.34.0 fix: theme background paint karo — bina iske page
            // transparent tha aur peeche Settings dikhta tha.
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
    ) {
        item {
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
                text = "Image wallpaper — shows in both light and dark mode.",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
            )

            Spacer(modifier = Modifier.height(16.dp))

            // ---- Wallpapers online (v1.34.1) ----
            // The GitHub Pages gallery — all 377 photographic wallpapers,
            // full quality. Opens in the browser (same pattern as
            // SupportScreen's Website link); the in-app download list
            // below holds only the 27 wallpapers of the 2027 Special
            // (v1.42.0) and saves them into the launcher.
            Text(
                text = "Wallpapers online",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(8.dp))
            // v1.35.0: bold line above the website card.
            Text(
                text = "For Downloading More Wallpapers, Visit our Website Link Below",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(8.dp))
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        openUri(
                            context,
                            Uri.parse(DownloadedWallpapers.WEBSITE_URL),
                            "No browser found"
                        )
                    },
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.Image,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.size(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Open the website gallery",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "sp-dev-22.github.io/wallpapers — view in full quality",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "You can download wallpapers from the website and save them in the launcher — from the list below.",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
            )

            Spacer(modifier = Modifier.height(16.dp))

            // ---- Wallpaper (v1.34.2) ----
            // No bundled pre-sets any more — just the gallery picker (manual,
            // the user picks his own photos) and "Koi nahi". Website
            // wallpapers live in the Downloaded section below.
            Text(
                text = "Wallpaper",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(8.dp))
            // 4 tiles per row: Gallery (single, applies at once), Gallery
            // multi-pick (v1.35.0: saves into Downloaded), then None (spacers
            // fill the rest).
            val imageTiles: List<ImageTile> =
                listOf(ImageTile.Gallery, ImageTile.MultiGallery, ImageTile.None)
            imageTiles.chunked(4).forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    row.forEach { tile ->
                        when (tile) {
                            ImageTile.Gallery -> ImageActionTile(
                                label = "Choose from gallery",
                                imageModel = (imageSource as? ImageWallpaperSource.Gallery)?.uri,
                                selected = imageSource is ImageWallpaperSource.Gallery,
                                onClick = { launchGalleryPicker() },
                                modifier = Modifier.weight(1f),
                                testTag = "wallpaper_image_gallery"
                            )
                            ImageTile.MultiGallery -> ImageActionTile(
                                label = "Choose several from gallery",
                                imageModel = null,
                                selected = false,
                                onClick = { launchMultiGalleryPicker() },
                                modifier = Modifier.weight(1f),
                                testTag = "wallpaper_image_gallery_multi"
                            )
                            ImageTile.None -> ImageActionTile(
                                label = "None",
                                imageModel = null,
                                selected = imageSource is ImageWallpaperSource.None,
                                onClick = { viewModel.setImageWallpaperSelection("") },
                                modifier = Modifier.weight(1f),
                                testTag = "wallpaper_image_none"
                            )
                        }
                    }
                    // The row holds 3 tiles — fill the rest so the tiles
                    // keep their width.
                    repeat(4 - row.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
            // v1.35.1: import progress — the picker result already toasted
            // above; this bar stays until the import finishes.
            if (importingPhotos) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Importing photos…",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
                )
                Spacer(modifier = Modifier.height(8.dp))
            }
        }

        // ---- Downloaded wallpapers (v1.34.1) ----
        // Website se download karke launcher me save kiye hue — tap karke
        // lagayein. v1.34.2: yehi wallpaper ka ekmatra source hai (bundled
        // pre-sets hat gaye), aur yehi auto wallpaper change ki pool hai.
        if (downloadedFiles.isNotEmpty()) {
            item {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Downloaded (${downloadedFiles.size})",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    if (!selectMode) {
                        TextButton(
                            onClick = {
                                selectMode = true
                                selectedFiles = emptySet()
                            },
                            modifier = Modifier.testTag("wallpapers_select_btn")
                        ) { Text("Select", fontSize = 12.sp) }
                        TextButton(
                            onClick = { saveToGalleryToast(downloadedFiles) },
                            enabled = !savingToGallery,
                            modifier = Modifier.testTag("wallpapers_save_all_btn")
                        ) { Text("Save all to gallery", fontSize = 12.sp) }
                    }
                }
                if (selectMode) {
                    // v1.41.0 select mode bar: tick tiles, then delete
                    // or save the selection together. Manual only.
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${selectedFiles.size} selected",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = {
                            selectedFiles =
                                if (selectedFiles.size == downloadedFiles.size) {
                                    emptySet()
                                } else {
                                    downloadedFiles.toSet()
                                }
                        }) {
                            Text(
                                if (selectedFiles.size == downloadedFiles.size) {
                                    "Clear"
                                } else {
                                    "Select all"
                                },
                                fontSize = 12.sp
                            )
                        }
                        TextButton(
                            onClick = {
                                saveToGalleryToast(selectedFiles)
                                exitSelectMode()
                            },
                            enabled = selectedFiles.isNotEmpty() && !savingToGallery,
                            modifier = Modifier.testTag("wallpapers_save_selected_btn")
                        ) { Text("Save to gallery", fontSize = 12.sp) }
                        TextButton(
                            onClick = { pendingDeleteSelected = true },
                            enabled = selectedFiles.isNotEmpty(),
                            modifier = Modifier.testTag("wallpapers_delete_selected_btn")
                        ) {
                            Text(
                                "Delete",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                        TextButton(onClick = { exitSelectMode() }) {
                            Text("Cancel", fontSize = 12.sp)
                        }
                    }
                }
                if (savingToGallery) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Saving to gallery…",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
            // v1.39.0: every downloaded wallpaper — website download or
            // imported gallery photo — gets a manual delete button
            // (with confirmation). Nothing ever auto-deletes a
            // downloaded wallpaper. v1.41.0: long-press (or Select)
            // ticks several for delete/save together, and every tile
            // can save itself to the gallery.
            items(downloadedRows, key = { it.firstOrNull() ?: "" }) { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    row.forEach { filename ->
                        val isMyPhoto = filename.startsWith("myphoto_")
                        val displayName = if (isMyPhoto) {
                            "My photo ${myPhotoLabels[filename] ?: ""}"
                        } else {
                            // Catalogue name, or a readable name from
                            // the file name for older downloads no longer
                            // in the 2027 Special catalogue.
                            ImageWallpapers.downloadedDisplayName(filename)
                        }
                        DownloadedWallpaperTile(
                            model = File(downloadedDir, filename),
                            name = displayName,
                            selected = imageSource is ImageWallpaperSource.Downloaded &&
                                imageSource.filename == filename,
                            selectMode = selectMode,
                            checked = filename in selectedFiles,
                            onClick = {
                                if (selectMode) {
                                    selectedFiles = if (filename in selectedFiles) {
                                        selectedFiles - filename
                                    } else {
                                        selectedFiles + filename
                                    }
                                } else {
                                    viewModel.setImageWallpaperSelection(
                                        ImageWallpapers.downloadedSelection(filename)
                                    )
                                }
                            },
                            onLongClick = {
                                if (!selectMode) {
                                    selectMode = true
                                    selectedFiles = setOf(filename)
                                }
                            },
                            onDelete = { pendingDelete = filename to displayName },
                            onSaveToGallery = {
                                saveToGalleryToast(listOf(filename))
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    repeat(4 - row.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
        }

        // ---- Website se download karein (v1.34.1) ----
        // Neeche wali list se koi bhi wallpaper download karke launcher me
        // save karein. Fail hone par error toast dikhega, crash nahi hoga.
        item {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "🎉 2027 Special — 27 new wallpapers",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Made only for 2027. Full-quality JPG, saved in the launcher — internet needed.",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
            )
            Spacer(modifier = Modifier.height(8.dp))
        }
        // v1.35.1: lazy rows with stable keys — only the rows on screen
        // compose, and Coil only fetches their thumbnails (off-screen
        // loads are cancelled when a row scrolls away). This is the fix
        // for the slow open / ANR: before, all 100 rows composed at once.
        items(ImageWallpapers.WEBSITE_WALLPAPERS, key = { it.id }) { wallpaper ->
            val filename = DownloadedWallpapers.filename(wallpaper.id)
            val isDownloaded = downloadedFiles.contains(filename)
            val isDownloading = downloadingId == wallpaper.id
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
                    .clickable(enabled = isDownloaded) {
                        viewModel.setImageWallpaperSelection(
                            ImageWallpapers.downloadedSelection(filename)
                        )
                        toast("Wallpaper applied")
                    },
                verticalAlignment = Alignment.CenterVertically
            ) {
                // v1.34.2: thumbnail — the local saved JPG when downloaded
                // (offline, no internet needed), else the website thumb
                // (Coil caches it on disk after the first load, so it shows
                // offline afterwards). A muted box sits behind the image,
                // so a missing thumb never leaves a broken row.
                Box(
                    modifier = Modifier
                        .size(width = 36.dp, height = 64.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                        )
                ) {
                    if (isDownloaded) {
                        AsyncImage(
                            model = DownloadedWallpapers.file(context, filename),
                            contentDescription = wallpaper.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else if (wallpaper.id.startsWith("ny27_")) {
                        // 2027 Special thumbs are base64 text on the site;
                        // fetch + decode, cached in memory per row.
                        Ny27Thumb(
                            wallpaperId = wallpaper.id,
                            contentDescription = wallpaper.name,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        AsyncImage(
                            model = DownloadedWallpapers.thumbUrl(wallpaper.id),
                            contentDescription = wallpaper.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
                Spacer(modifier = Modifier.size(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = wallpaper.name,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = if (isDownloaded) "Saved — tap to apply"
                        else wallpaper.tags.joinToString(" · ")
                            .ifBlank { "sp-dev-22.github.io/wallpapers" },
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                    )
                }
                when {
                    isDownloading -> CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp
                    )
                    isDownloaded -> {
                        Text(
                            text = "Saved",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Medium
                        )
                        IconButton(onClick = {
                            if (!viewModel.shareDownloadedWallpaper(filename)) {
                                toast("Could not share")
                            }
                        }) {
                            Icon(Icons.Default.Share, contentDescription = "Share")
                        }
                    }
                    else -> Button(onClick = {
                        viewModel.downloadWebsiteWallpaper(wallpaper) { ok ->
                            toast(
                                if (ok) "Downloaded — see it in Downloaded"
                                else "Download failed — check your internet"
                            )
                        }
                    }) {
                        Icon(
                            Icons.Default.Download,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.size(4.dp))
                        Text(text = "Download", fontSize = 12.sp)
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(36.dp))
        }
    }

    // v1.39.0: confirm before deleting a downloaded wallpaper. If it
    // is the applied wallpaper, deleting clears the selection to
    // none (handled in LauncherViewModel.deleteDownloadedWallpaper).
    pendingDelete?.let { (filename, displayName) ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Delete wallpaper?", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "\"$displayName\" will be removed from Downloaded. " +
                        "If it is your current wallpaper, the plain background will show instead."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    pendingDelete = null
                    if (viewModel.deleteDownloadedWallpaper(filename)) {
                        toast("Wallpaper deleted")
                    } else {
                        toast("Could not delete the wallpaper")
                    }
                }) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("Cancel") }
            }
        )
    }

    // v1.41.0: confirm before deleting the whole selection. If the
    // applied wallpaper is in it, deleting clears the selection to
    // none (same as the single delete).
    if (pendingDeleteSelected) {
        val appliedInSelection = imageSource is ImageWallpaperSource.Downloaded &&
            imageSource.filename in selectedFiles
        AlertDialog(
            onDismissRequest = { pendingDeleteSelected = false },
            title = {
                Text(
                    "Delete ${selectedFiles.size} wallpapers?",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    "The selected wallpapers will be removed from Downloaded." +
                        if (appliedInSelection) {
                            " Your current wallpaper is one of them, so the " +
                                "plain background will show instead."
                        } else {
                            ""
                        }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    pendingDeleteSelected = false
                    val (deleted, failed) =
                        viewModel.deleteDownloadedWallpapers(selectedFiles)
                    exitSelectMode()
                    toast(
                        when {
                            failed == 0 -> "$deleted wallpapers deleted"
                            deleted > 0 -> "$deleted deleted, $failed could not be deleted"
                            else -> "Could not delete the wallpapers"
                        }
                    )
                }) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteSelected = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

/**
 * One tile in the image-wallpaper grid (v1.34.0): the gallery picker
 * or "none". (v1.34.2: the bundled pre-set tile is gone with the
 * pre-sets.)
 */
private sealed interface ImageTile {
    object Gallery : ImageTile
    /** v1.35.0: multi-pick — saves photos into the Downloaded list. */
    object MultiGallery : ImageTile
    object None : ImageTile
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DownloadedWallpaperTile(
    /** A File (downloaded wallpaper) shown as a tile. */
    model: Any,
    name: String,
    /** True when this is the applied wallpaper. */
    selected: Boolean,
    onClick: () -> Unit,
    /** Long-press enters select mode with this tile ticked (v1.41.0). */
    onLongClick: (() -> Unit)? = null,
    /** Select mode is on: tap ticks/unticks, per-tile buttons hide. */
    selectMode: Boolean = false,
    /** Ticked in select mode. */
    checked: Boolean = false,
    /** Manual delete action (v1.39.0: every downloaded wallpaper). */
    onDelete: (() -> Unit)? = null,
    /** Save this one wallpaper to the gallery (v1.41.0). */
    onSaveToGallery: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(9f / 16f)
                .clip(RoundedCornerShape(8.dp))
                .border(
                    width = if (selected || checked) 2.dp else 1.dp,
                    color = if (selected || checked) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(8.dp)
                )
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = onLongClick
                )
        ) {
            AsyncImage(
                model = model,
                contentDescription = name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            if (selected) {
                ImageTileCheckBadge()
            }
            if (selectMode) {
                // Selection tick, top-start (applied check stays top-end).
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(4.dp)
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(
                            if (checked) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.surface.copy(alpha = 0.75f)
                        )
                        .border(
                            width = 1.dp,
                            color = MaterialTheme.colorScheme.primary,
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (checked) {
                        Icon(
                            Icons.Default.Check,
                            contentDescription = "Selected",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = name,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (!selectMode && onSaveToGallery != null) {
                IconButton(
                    onClick = onSaveToGallery,
                    modifier = Modifier.size(24.dp)
                ) {
                    Icon(
                        Icons.Default.Download,
                        contentDescription = "Save to gallery",
                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            if (!selectMode && onDelete != null) {
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(24.dp)
                ) {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = "Delete wallpaper",
                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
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

/** Opens a link in the browser — same pattern as SupportScreen's openUri. */
private fun openUri(context: Context, uri: Uri, failure: String) {
    try {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, failure, Toast.LENGTH_SHORT).show()
    } catch (_: Exception) {
        Toast.makeText(context, failure, Toast.LENGTH_SHORT).show()
    }
}

/**
 * A 2027 Special catalogue thumbnail (v1.42.0): the site hosts these as
 * base64 text, so the row fetches and decodes the small JPG itself.
 * Failure simply leaves the muted box behind it — never a crash.
 */
@Composable
private fun Ny27Thumb(
    wallpaperId: String,
    contentDescription: String,
    modifier: Modifier = Modifier
) {
    var bitmap by remember(wallpaperId) {
        mutableStateOf<android.graphics.Bitmap?>(null)
    }
    LaunchedEffect(wallpaperId) {
        val bytes = withContext(Dispatchers.IO) {
            DownloadedWallpapers.fetchThumbJpeg(wallpaperId)
        }
        if (bytes != null) {
            bitmap = withContext(Dispatchers.Default) {
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            }
        }
    }
    bitmap?.let { bmp ->
        Image(
            bitmap = bmp.asImageBitmap(),
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = modifier
        )
    }
}
