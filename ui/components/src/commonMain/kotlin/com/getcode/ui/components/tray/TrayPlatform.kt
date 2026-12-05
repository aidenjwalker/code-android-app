package com.getcode.ui.components.tray

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp

/**
 * The device's display corner radius at the bottom: `WindowInsets.getRoundedCorner` on API 31+,
 * [TrayMetrics.FallbackDisplayCornerRadius] below 31, on a display that reports none, and on desktop.
 */
@Composable
internal expect fun displayCornerRadius(): Dp

/** Runs [onBack] for system back and predictive back while [enabled]; nothing on desktop. */
@Composable
internal expect fun TrayBackHandler(enabled: Boolean, onBack: () -> Unit)

/** Whether motion is off (Android's animator duration scale at 0): the tray keeps its fades only. */
@Composable
internal expect fun rememberTrayReducesMotion(): Boolean
