package com.getcode.ui.components.tray

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

/**
 * The steps of one tray flow, from the root to the step on screen, and which way it last moved.
 * Drives the tray's X (back a step, or close on the root), the back gesture and the page
 * transition. Create with [rememberTrayFlow].
 */
@Stable
class TrayFlow<Step : Any>(root: Step) {

    /** Which way the flow last moved. */
    enum class Direction { Forward, Back }

    /** The steps from the root to the current one; never empty. */
    var path: List<Step> by mutableStateOf(listOf(root))
        private set

    /** Which way the flow last moved: forward for a push, back for a pop. */
    var direction: Direction by mutableStateOf(Direction.Forward)
        private set

    /** The step on screen. */
    val current: Step get() = path.last()

    /** Whether there is a step to go back to. */
    val canGoBack: Boolean get() = path.size > 1

    /** Moves forward to [step]. */
    fun push(step: Step) {
        direction = Direction.Forward
        path = path + step
    }

    /** Returns to the previous step; does nothing on the root. */
    fun back() {
        if (!canGoBack) return
        direction = Direction.Back
        path = path.dropLast(1)
    }

    /** Does what the tray's X does: goes back a step, or calls [dismiss] on the root. */
    fun close(dismiss: () -> Unit) {
        if (canGoBack) back() else dismiss()
    }
}

/** A [TrayFlow] that starts at [root] and lives as long as the composition. */
@Composable
fun <Step : Any> rememberTrayFlow(root: Step): TrayFlow<Step> = remember { TrayFlow(root) }
