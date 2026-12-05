package com.getcode.navigation.scenes

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imeAnimationSource
import androidx.compose.foundation.layout.imeAnimationTarget
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.tappableElement
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp

/**
 * Where a tray's card sits on its sheet. `ui/components`'s `TrayMetrics` holds the same values (its
 * conformance test checks them); this module can't see it.
 */
object TraySheetDefaults {
    /** How far the card floats in from the screen's sides and above the navigation bar or keyboard. */
    val ScreenInset: Dp = 8.dp

    /** The widest a card gets, centred. */
    val MaxWidth: Dp = 640.dp
}

/**
 * A tray's layer on its sheet: [content] (the card) bottom-aligned on a sheet that draws no surface,
 * [TraySheetDefaults.ScreenInset] in from the sides and above the tappable navigation bar (none in
 * gesture navigation, so the card floats over the handle, as iOS's floats over the home indicator),
 * centred up to [TraySheetDefaults.MaxWidth].
 *
 * The keyboard lifts the card by an offset, outside the measure, so the sheet's detent never
 * follows the keyboard's animation frame by frame. The card is capped so that, lifted, it still
 * ends [TraySheetDefaults.ScreenInset] below the status bar; the cap reads the keyboard's height at
 * the ends of its animation only, so it changes once per show or hide, and a card taller than it
 * scrolls its page. A tap beside the card calls [onTapOutside]; one on the card never does.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TraySheetLayer(
    wrapContent: WrapContentDetent,
    onTapOutside: (() -> Unit)?,
    content: @Composable () -> Unit,
) {
    val currentOnTapOutside by rememberUpdatedState(onTapOutside)
    val ime = WindowInsets.ime
    val imeSource = WindowInsets.imeAnimationSource
    val imeTarget = WindowInsets.imeAnimationTarget
    val navigation = WindowInsets.tappableElement
    val bottomInsets = navigation.union(WindowInsets.displayCutout)
        .only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)
    val statusBars = WindowInsets.statusBars
    val containerHeight = LocalWindowInfo.current.containerSize.height
    Box(
        modifier = with(wrapContent) { Modifier.fillMaxWidth().content(alignBottom = true) }
            .pointerInput(Unit) { detectTapGestures { currentOnTapOutside?.invoke() } }
            .windowInsetsPadding(bottomInsets)
            .padding(horizontal = TraySheetDefaults.ScreenInset)
            .padding(bottom = TraySheetDefaults.ScreenInset)
            .offset {
                IntOffset(0, -(ime.getBottom(this) - navigation.getBottom(this)).coerceAtLeast(0))
            },
        contentAlignment = Alignment.BottomCenter,
    ) {
        Box(
            Modifier
                .widthIn(max = TraySheetDefaults.MaxWidth)
                .fillMaxWidth()
                .layout { measurable, constraints ->
                    val keyboard = maxOf(imeSource.getBottom(this), imeTarget.getBottom(this))
                    val cap = trayCardMaxHeight(
                        containerHeight = containerHeight,
                        statusBarsTop = statusBars.getTop(this),
                        bottomInset = bottomInsets.getBottom(this),
                        keyboardLift = (keyboard - navigation.getBottom(this)).coerceAtLeast(0),
                        screenInset = TraySheetDefaults.ScreenInset.roundToPx(),
                    )
                    val maxHeight = minOf(constraints.maxHeight, cap).coerceAtLeast(constraints.minHeight)
                    val placeable = measurable.measure(constraints.copy(maxHeight = maxHeight))
                    layout(placeable.width, placeable.height) { placeable.place(0, 0) }
                }
                // Swallows taps on the card so they never reach the tap-outside handler.
                .pointerInput(Unit) { detectTapGestures { } },
        ) {
            content()
        }
    }
}

/**
 * The tallest a tray's card may be, in pixels, so that sitting [screenInset] above [bottomInset] and
 * lifted by [keyboardLift], its top stays [screenInset] below [statusBarsTop].
 */
internal fun trayCardMaxHeight(
    containerHeight: Int,
    statusBarsTop: Int,
    bottomInset: Int,
    keyboardLift: Int,
    screenInset: Int,
): Int = (containerHeight - statusBarsTop - bottomInset - keyboardLift - 2 * screenInset).coerceAtLeast(0)
