package com.flipcash.app.balance.internal

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.getcode.ui.components.button.FlipcashButton
import com.getcode.ui.components.button.FlipcashButtonStyle

/**
 * One of the Money tab's two action buttons (node 13729:744): Add Money is [primary] and draws
 * Filled, Withdraw is not and draws Subtle.
 */
@Composable
internal fun MoneyActionButton(
    text: String,
    primary: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) = FlipcashButton(
    text = text,
    modifier = modifier,
    style = if (primary) FlipcashButtonStyle.Filled else FlipcashButtonStyle.Subtle,
    onClick = onClick,
)
