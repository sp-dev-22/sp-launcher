package com.example.ui.components

import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp

/**
 * Scrollable popup content (FUTURE_UPDATES §28): caps a dialog's text
 * area or a bottom sheet's content at a fraction of the screen height
 * and scrolls whatever does not fit, so large system fonts (or long
 * text, like What's New) can never push content or buttons off the
 * screen. The cap is a maximum only — short content keeps its natural
 * height, so small dialogs look exactly as before.
 *
 * Defaults: dialog text areas 70% of the screen (title and buttons
 * stay fixed outside the scroll area, so the whole dialog stays well
 * under 100%); bottom sheets 85% via [SHEET_MAX_HEIGHT_FRACTION].
 *
 * Apply to the content Column (or a lone long Text), before any
 * padding that should scroll with the content. Do not apply to
 * content that is already a LazyColumn/LazyRow with its own cap
 * (e.g. AppActionBottomSheet) — nested same-direction scrolling
 * would fight the sheet's drag.
 */
@Composable
fun Modifier.scrollablePopupContent(
    maxHeightFraction: Float = DIALOG_MAX_HEIGHT_FRACTION
): Modifier {
    val maxHeight = (LocalConfiguration.current.screenHeightDp * maxHeightFraction).dp
    return this
        .heightIn(max = maxHeight)
        .verticalScroll(rememberScrollState())
}

/** Dialog text-area cap: 70% of the screen height. */
const val DIALOG_MAX_HEIGHT_FRACTION = 0.70f

/** Bottom-sheet content cap: 85% of the screen height. */
const val SHEET_MAX_HEIGHT_FRACTION = 0.85f
