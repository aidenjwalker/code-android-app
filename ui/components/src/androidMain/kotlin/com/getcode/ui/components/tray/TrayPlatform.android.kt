package com.getcode.ui.components.tray

import android.os.Build
import android.view.RoundedCorner
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import com.getcode.ui.core.rememberAnimationScale

@Composable
internal actual fun displayCornerRadius(): Dp {
    val density = LocalDensity.current
    val radiusPx = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val insets = LocalView.current.rootWindowInsets
        listOfNotNull(
            insets?.getRoundedCorner(RoundedCorner.POSITION_BOTTOM_LEFT),
            insets?.getRoundedCorner(RoundedCorner.POSITION_BOTTOM_RIGHT),
        ).maxOfOrNull { it.radius } ?: 0
    } else {
        0
    }
    return if (radiusPx > 0) with(density) { radiusPx.toDp() } else TrayMetrics.FallbackDisplayCornerRadius
}

@Composable
internal actual fun TrayBackHandler(enabled: Boolean, onBack: () -> Unit) {
    // A predictive back gesture commits through the same callback.
    BackHandler(enabled = enabled, onBack = onBack)
}

@Composable
internal actual fun rememberTrayReducesMotion(): Boolean = rememberAnimationScale().value == 0f
