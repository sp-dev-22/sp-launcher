package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AiBanner
import com.example.data.model.CountdownItem
import com.example.util.Countdowns

/** The two colours one banner colour needs: a soft fill and a readable accent. */
data class BannerPalette(val background: Color, val accent: Color)

/**
 * One banner colour, resolved for light and dark themes (v1.21.0).
 * Fixed values, not theme colours: a banner says its own thing whatever the
 * palette, and every pair keeps a readable contrast.
 */
fun bannerPalette(key: String, dark: Boolean): BannerPalette = when (key) {
    "pink" -> if (dark) BannerPalette(Color(0xFF3A1B26), Color(0xFFF48FB1))
    else BannerPalette(Color(0xFFFCE4EC), Color(0xFFAD1457))

    "green" -> if (dark) BannerPalette(Color(0xFF17321E), Color(0xFF81C784))
    else BannerPalette(Color(0xFFE8F5E9), Color(0xFF2E7D32))

    "orange" -> if (dark) BannerPalette(Color(0xFF3A2712), Color(0xFFFFB74D))
    else BannerPalette(Color(0xFFFFF3E0), Color(0xFFE65100))

    "purple" -> if (dark) BannerPalette(Color(0xFF2E1B33), Color(0xFFBA68C8))
    else BannerPalette(Color(0xFFF3E5F5), Color(0xFF6A1B9A))

    "grey" -> if (dark) BannerPalette(Color(0xFF2A2A2E), Color(0xFFBDBDBD))
    else BannerPalette(Color(0xFFEEEEEE), Color(0xFF424242))

    else -> if (dark) BannerPalette(Color(0xFF16324A), Color(0xFF64B5F6))
    else BannerPalette(Color(0xFFE3F2FD), Color(0xFF1565C0))
}

/**
 * The Home banner (v1.21.0): the one banner the user made active, drawn above
 * "Aaj ka Task". The X takes it off Home but keeps it in the banner list.
 */
@Composable
fun BannerCard(
    banner: AiBanner,
    isDarkTheme: Boolean,
    onDismiss: () -> Unit,
    onOpenBanners: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = bannerPalette(banner.colorKey, isDarkTheme)

    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .testTag("home_banner"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = palette.background),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 6.dp, top = 8.dp, bottom = 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "BANNER",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    ),
                    color = palette.accent.copy(alpha = 0.8f),
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = onOpenBanners,
                    modifier = Modifier.testTag("home_banner_all")
                ) {
                    Text("Sab", fontSize = 12.sp, color = palette.accent)
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(28.dp)
                        .testTag("home_banner_close")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Hide banner",
                        tint = palette.accent.copy(alpha = 0.7f),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Text(
                text = banner.title,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = palette.accent
            )
            if (banner.body.isNotBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = banner.body,
                    fontSize = 12.sp,
                    color = palette.accent.copy(alpha = 0.85f)
                )
            }
        }
    }
}

/**
 * The countdown strip (v1.21.0): the next three deadlines with "12 din baaki"
 * beside each. Finished ones keep their place at the bottom, greyed out.
 */
@Composable
fun CountdownCard(
    items: List<CountdownItem>,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier
) {
    val now = System.currentTimeMillis()
    val shown = remember(items, now) { Countdowns.sortForHome(items, now).take(3) }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .testTag("countdown_card"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 6.dp, top = 8.dp, bottom = 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "COUNTDOWN",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    ),
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = onOpen,
                    modifier = Modifier.testTag("countdown_card_all")
                ) {
                    Text("Sab", fontSize = 12.sp)
                }
            }

            shown.forEach { item ->
                val days = Countdowns.daysLeft(item, now)
                val past = days < 0
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 10.dp, top = 2.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = item.title,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface.copy(
                            alpha = if (past) 0.45f else 0.9f
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                if (past) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)
                                else MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                            )
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = Countdowns.label(days),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (past) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                            else MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}
