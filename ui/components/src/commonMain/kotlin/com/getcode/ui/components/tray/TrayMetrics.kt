package com.getcode.ui.components.tray

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.getcode.theme.ButtonMetrics

/**
 * The tray's fixed values: iOS's `TrayMetrics` (the shared tokens' `metrics.tray`), with the
 * Android geometry that §0 of the redesign plan decided (the screen inset and concentric corners).
 * Held to the tokens by `TrayTokenConformanceTest`.
 */
object TrayMetrics {

    // Layout

    /** The card's inner padding. */
    val Padding: Dp = 24.dp
    val IconToTitle: Dp = 12.dp
    val TitleToBody: Dp = 12.dp
    val BodyToContent: Dp = 16.dp
    val ContentToActions: Dp = 24.dp

    /** The header icon. */
    val IconSize: Dp = 64.dp

    /** The close control's drawn circle. */
    val CloseSize: Dp = 36.dp

    /** The close X's drawn extent, edge to edge. */
    val CloseGlyphSize: Dp = 12.dp
    val CloseStroke: Dp = 2.5.dp

    /** The close control's tap target: M3's 48 dp minimum, where iOS's is 44. */
    val CloseHitSize: Dp = 48.dp

    /** Between two actions: the button gap. */
    val ActionGap: Dp = ButtonMetrics.Gap

    /** The widest a card gets, centred, on a tablet or in landscape. */
    val MaxWidth: Dp = 640.dp

    // Geometry

    /** How far the card floats in from the screen's sides and bottom (above the nav bar or keyboard). */
    val ScreenInset: Dp = 8.dp

    /**
     * The display corner radius assumed where the device can't say: below API 31 and on desktop.
     * 36 - 8 gives the M3 extra-large 28.
     */
    val FallbackDisplayCornerRadius: Dp = 36.dp

    /** The smallest the card's corners get, on a display with tight or square corners. */
    val MinimumCornerRadius: Dp = 28.dp

    /**
     * The card's corner radius on a display whose corners have [displayCornerRadius]: concentric
     * with them across the [ScreenInset], never under [MinimumCornerRadius].
     */
    fun cornerRadius(displayCornerRadius: Dp): Dp =
        (displayCornerRadius - ScreenInset).coerceAtLeast(MinimumCornerRadius)

    // Type and ink

    /** The body ink's opacity over `textMain`. */
    const val BodyAlpha: Float = 0.6f

    // Rows

    val RowHeight: Dp = 56.dp
    val RowRadius: Dp = 16.dp
    val RowGap: Dp = 8.dp
    val RowIconSize: Dp = 22.dp
    val RowCheckSize: Dp = 20.dp
    val RowInset: Dp = 16.dp
    val RowIconGap: Dp = 12.dp

    // Error fade

    /** The red's opacity at the error card's top edge. */
    const val ErrorFadeStrength: Float = 0.39f

    /** How far down the error card the red reaches before it's gone, as a share of its height. */
    const val ErrorFadeLength: Float = 0.865f

    /** How much darker the error card is than a standard one, under the red. */
    const val ErrorFadeDarkness: Float = 0.53f
}
