package com.getcode.navigation.scenes

import android.view.View
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import com.getcode.navigation.AppHome
import com.getcode.navigation.NavMetadataKeys
import com.getcode.navigation.Sheet
import com.getcode.navigation.TraySheet
import com.getcode.navigation.core.EmptyCodeNavigator
import com.getcode.navigation.core.LocalCodeNavigator
import com.getcode.navigation.metadata
import com.getcode.navigation.scrim.LocalScrimController
import com.getcode.navigation.scrim.ScrimController
import com.getcode.navigation.testNavigator
import com.getcode.theme.DesignSystem
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

private data object DemoTray : Sheet, TraySheet

private const val CardTag = "tray-card"

/**
 * A route marked [TraySheet] draws its content as a floating card: inset from the screen's sides
 * and bottom, on a sheet with no surface, dismissed by a tap beside it or a drag, never by a tap on
 * it.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w400dp-h800dp")
class TraySheetSceneTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private var backCount = 0

    private var view: View? = null

    private fun showTray(cardHeight: Dp = CardHeight) {
        backCount = 0
        val baseEntry = NavEntry<NavKey>(key = AppHome) { Box(Modifier.fillMaxSize()) }
        val trayEntry = NavEntry<NavKey>(key = DemoTray) {
            Box(Modifier.fillMaxWidth().height(cardHeight).background(Color.Gray).testTag(CardTag))
        }
        val scene = ModalBottomSheetScene(
            key = DemoTray,
            previousEntries = listOf(baseEntry),
            overlaidEntries = listOf(baseEntry),
            entry = trayEntry,
            sheetProperties = BottomSheetProperties(),
            onBack = { backCount++ },
            metadata = DemoTray::class.metadata(),
            navResultStore = EmptyCodeNavigator.resultStore,
            lastNavKey = { AppHome },
        )
        composeTestRule.setContent {
            view = LocalView.current
            DesignSystem {
                CompositionLocalProvider(
                    LocalCodeNavigator provides testNavigator(AppHome, DemoTray),
                    LocalScrimController provides ScrimController(),
                ) {
                    scene.content()
                }
            }
        }
        composeTestRule.waitForIdle()
    }

    @Test
    fun `the marker sets the tray key`() {
        assertEquals(true, DemoTray::class.metadata()[NavMetadataKeys.IsTraySheet.key])
    }

    @Test
    fun `the card floats the screen inset in from the sides and bottom`() {
        showTray()

        val root = composeTestRule.onRoot().getBoundsInRoot()
        val card = composeTestRule.onNodeWithTag(CardTag).getBoundsInRoot()
        assertEquals(TraySheetDefaults.ScreenInset, card.left)
        assertEquals(root.right - TraySheetDefaults.ScreenInset, card.right)
        assertEquals(root.bottom - TraySheetDefaults.ScreenInset, card.bottom)
        assertEquals(CardHeight, card.bottom - card.top)
    }

    @Test
    fun `a tap on the card does not dismiss it`() {
        showTray()

        composeTestRule.onNodeWithTag(CardTag).performClick()
        composeTestRule.waitForIdle()

        assertEquals(0, backCount)
    }

    @Test
    fun `a tap beside the card dismisses it`() {
        showTray()

        // In the bottom inset, under the card: the sheet's band, not the scrim.
        composeTestRule.onNodeWithTag(CardTag).performTouchInput {
            click(Offset(centerX, height + 4.dp.toPx()))
        }
        composeTestRule.waitForIdle()

        assertEquals(1, backCount)
    }

    @Test
    fun `dragging the card down dismisses it`() {
        showTray()

        composeTestRule.onNodeWithTag(CardTag).performTouchInput { swipeDown() }
        composeTestRule.waitForIdle()

        assertEquals(1, backCount)
    }

    @Test
    fun `with the keyboard up a tall card stops the screen inset below the top`() {
        showTray(cardHeight = 760.dp)
        val keyboard = 300.dp
        val keyboardPx = with(composeTestRule.density) { keyboard.roundToPx() }

        composeTestRule.runOnUiThread {
            ViewCompat.dispatchApplyWindowInsets(
                view!!,
                WindowInsetsCompat.Builder()
                    .setInsets(WindowInsetsCompat.Type.ime(), Insets.of(0, 0, 0, keyboardPx))
                    .setVisible(WindowInsetsCompat.Type.ime(), true)
                    .build(),
            )
        }
        composeTestRule.waitForIdle()

        val root = composeTestRule.onRoot().getBoundsInRoot()
        val card = composeTestRule.onNodeWithTag(CardTag).getBoundsInRoot()
        assertEquals(root.bottom - keyboard - TraySheetDefaults.ScreenInset, card.bottom)
        assertEquals(TraySheetDefaults.ScreenInset, card.top)
    }

    @Test
    fun `the card's cap leaves the inset at both ends, above the bars and the keyboard`() {
        assertEquals(
            800 - 24 - 48 - 300 - 2 * 8,
            trayCardMaxHeight(
                containerHeight = 800,
                statusBarsTop = 24,
                bottomInset = 48,
                keyboardLift = 300,
                screenInset = 8,
            ),
        )
        assertEquals(0, trayCardMaxHeight(100, 24, 48, 300, 8))
    }

    private companion object {
        val CardHeight = 240.dp
    }
}
