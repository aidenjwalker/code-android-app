package com.getcode.ui.components.tray

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp

@Composable
internal actual fun displayCornerRadius(): Dp = TrayMetrics.FallbackDisplayCornerRadius

@Composable
internal actual fun TrayBackHandler(enabled: Boolean, onBack: () -> Unit) = Unit

@Composable
internal actual fun rememberTrayReducesMotion(): Boolean = false
