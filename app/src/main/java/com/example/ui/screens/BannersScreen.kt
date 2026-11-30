package com.example.ui.screens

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AiBanner
import com.example.data.model.AiBannerColors
import com.example.ui.LauncherViewModel
import com.example.ui.components.bannerPalette

/**
 * Banners (v1.21.0): every banner the AI chat wrote (and any the user writes),
 * with one tap to put it on Home or send it as a notification.
 */
@Composable
fun BannersScreen(
    viewModel: LauncherViewModel,
    isDarkTheme: Boolean,
    onBack: () -> Unit
) {
    val banners by viewModel.aiBanners.collectAsState()
    val activeBanner by viewModel.activeBanner.collectAsState()
    var adding by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("banners_screen")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("banners_back_btn")) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Back")
            }
            Text(
                text = "Banners",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = { adding = true },
                modifier = Modifier.testTag("banners_add_btn")
            ) {
                Icon(Icons.Default.Add, contentDescription = "New banner")
            }
        }

        if (banners.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Abhi koi banner nahi hai.\nAI chat me likho \"ek banner banao\" —\nya + se khud banao.",
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    start = 16.dp, end = 16.dp, top = 4.dp, bottom = 32.dp
                )
            ) {
                items(banners, key = { it.id }) { banner ->
                    BannerRow(
                        banner = banner,
                        isDarkTheme = isDarkTheme,
                        isActive = banner.id == activeBanner?.id,
                        onShowOnHome = { viewModel.setActiveBanner(banner.id) },
                        onNotify = { viewModel.notifyBanner(banner) },
                        onDelete = { viewModel.deleteBanner(banner.id) }
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                }
            }
        }
    }

    if (adding) {
        BannerEditorDialog(
            isDarkTheme = isDarkTheme,
            onSave = { title, body, color ->
                viewModel.addBanner(title, body, color)
                adding = false
            },
            onDismiss = { adding = false }
        )
    }
}

@Composable
private fun BannerRow(
    banner: AiBanner,
    isDarkTheme: Boolean,
    isActive: Boolean,
    onShowOnHome: () -> Unit,
    onNotify: () -> Unit,
    onDelete: () -> Unit
) {
    val palette = bannerPalette(banner.colorKey, isDarkTheme)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("banner_row_${banner.id}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = palette.background),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 6.dp, top = 12.dp, bottom = 6.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (banner.createdByAi) "AI BANNER" else "BANNER",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    ),
                    color = palette.accent.copy(alpha = 0.75f),
                    modifier = Modifier.weight(1f)
                )
                if (isActive) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(palette.accent.copy(alpha = 0.16f))
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "Home par",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.accent
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = banner.title,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = palette.accent
            )
            if (banner.body.isNotBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = banner.body,
                    fontSize = 13.sp,
                    color = palette.accent.copy(alpha = 0.85f)
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(
                    onClick = onShowOnHome,
                    enabled = !isActive,
                    modifier = Modifier.testTag("banner_home_btn")
                ) {
                    Text(
                        text = if (isActive) "Home par hai" else "Home par dikhao",
                        fontSize = 12.sp,
                        color = palette.accent.copy(alpha = if (isActive) 0.5f else 1f)
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                IconButton(onClick = onNotify) {
                    Icon(
                        Icons.Default.NotificationsActive,
                        contentDescription = "Send as notification",
                        modifier = Modifier.size(18.dp),
                        tint = palette.accent.copy(alpha = 0.75f)
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = "Delete banner",
                        modifier = Modifier.size(18.dp),
                        tint = palette.accent.copy(alpha = 0.75f)
                    )
                }
            }
        }
    }
}

@Composable
private fun BannerEditorDialog(
    isDarkTheme: Boolean,
    onSave: (title: String, body: String, colorKey: String) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var color by remember { mutableStateOf(AiBannerColors.DEFAULT) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New banner", fontWeight = FontWeight.Bold) },
        text = {
            Column {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Heading") },
                    placeholder = { Text("Aaj 2 ghante Maths") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("banner_title_field")
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = body,
                    onValueChange = { body = it },
                    label = { Text("Line (optional)") },
                    placeholder = { Text("Ek chapter, ek mock test") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AiBannerColors.KEYS.forEach { key ->
                        val palette = bannerPalette(key, isDarkTheme)
                        val selected = key == color
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(palette.background)
                                .clickable { color = key }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = AiBannerColors.label(key),
                                fontSize = 11.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                color = palette.accent
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (title.isNotBlank()) onSave(title.trim(), body.trim(), color)
                },
                modifier = Modifier.testTag("banner_save_btn")
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
