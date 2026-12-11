package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.util.ProgressCalc
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Progress Bars (v1.22.0) — replaces the "Aaj ka Task" (Today 3 Tasks) widget.
 * One page per day: today, the three days before it and the three days after
 * it, swiped like the Checklist and Alerts widgets. Each page shows five bars
 * — Checklist, Study Tasks, Alerts, Study Popups and Focus — as done/total.
 *
 * (v1.28.0: the old "Tasks" bar is gone — it measured the same list as the
 * "Checklist" bar, so the two were one feature under two names. The Checklist
 * bar counts due-dated items plus undated pending items for today.)
 *
 * Alerts have no done flag, so their bar means "reminders fired / scheduled
 * that day". A day with nothing in a category shows 0/0, never a fake 100%.
 */
@Composable
fun ProgressBarsCard(
    days: List<ProgressCalc.ProgressDay>,
    onOpenTasks: () -> Unit = {},
    onOpenAlerts: () -> Unit = {},
    onOpenStudyManager: () -> Unit = {},
    onOpenStudyPopups: () -> Unit = {},
    // v1.25.0: Focus — tap opens the Focus app.
    onOpenFocus: () -> Unit = {},
    // v1.35.0: when an image wallpaper is applied, the card goes
    // transparent like the Goals widget (same alpha); otherwise solid.
    // (ProgressScreen does not pass these, so it stays solid there.)
    isDarkTheme: Boolean = false,
    hasImageWallpaper: Boolean = false,
    modifier: Modifier = Modifier,
    // v1.23.0: widget toggles can hide the Checklist and Study Popups rows.
    showChecklist: Boolean = true,
    showPopups: Boolean = true
) {
    if (days.isEmpty()) return
    // Today sits in the middle of the seven days.
    val todayIndex = days.indexOfFirst { it.offset == 0 }.coerceAtLeast(0)
    val pagerState = rememberPagerState(
        initialPage = todayIndex,
        pageCount = { days.size }
    )

    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .testTag("progress_bars_card"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (hasImageWallpaper) {
                MaterialTheme.colorScheme.surfaceVariant.copy(
                    alpha = if (isDarkTheme) 0.35f else 0.5f
                )
            } else {
                MaterialTheme.colorScheme.surfaceVariant
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "PROGRESS",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    ),
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "Swipe to change day",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f)
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("progress_pager")
            ) { page ->
                val day = days[page]
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = dayTitle(day),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(bottom = 6.dp)
                    )
                    // v1.28.0: the single "Checklist" bar (the old "Tasks"
                    // bar measured the same list — one feature, one name).
                    ProgressRow(
                        label = "Study Tasks",
                        progress = day.study,
                        onClick = onOpenStudyManager
                    )
                    ProgressRow(
                        label = "Alerts",
                        progress = day.alerts,
                        onClick = onOpenAlerts
                    )
                    if (showChecklist) {
                        ProgressRow(
                            label = "Checklist",
                            progress = day.checklist,
                            onClick = onOpenTasks
                        )
                    }
                    if (showPopups) {
                        ProgressRow(
                            label = "Study Popups",
                            progress = day.popups,
                            onClick = onOpenStudyPopups
                        )
                    }
                    // Focus (v1.25.0): sessions done/started, with the
                    // minutes actually spent that day beside it.
                    ProgressRow(
                        label = "Focus · ${day.focusMinutes}m",
                        progress = day.focus,
                        onClick = onOpenFocus
                    )
                }
            }

            if (days.size > 1) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(days.size) { index ->
                        val selected = pagerState.currentPage == index
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 3.dp)
                                .size(if (selected) 6.dp else 4.dp)
                                .clip(CircleShape)
                                .background(
                                    if (selected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.25f)
                                )
                        )
                    }
                }
            }
        }
    }
}

private fun dayTitle(day: ProgressCalc.ProgressDay): String {
    val date = SimpleDateFormat("d MMM yyyy", Locale.getDefault())
        .format(Date(day.sampleMillis))
    return if (day.offset == 0) "Today · $date" else "${day.label} · $date"
}

@Composable
private fun ProgressRow(
    label: String,
    progress: ProgressCalc.DayProgress,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable { onClick() }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            modifier = Modifier.width(96.dp)
        )
        LinearProgressIndicator(
            progress = { progress.fraction },
            modifier = Modifier
                .weight(1f)
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp)),
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.12f)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = "${progress.done}/${progress.total}",
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.75f)
        )
    }
}
