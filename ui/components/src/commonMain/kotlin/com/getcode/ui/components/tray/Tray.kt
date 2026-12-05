package com.getcode.ui.components.tray

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.MultiContentMeasurePolicy
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import com.getcode.theme.CodeTheme
import com.getcode.ui.components.resources.Res
import com.getcode.ui.components.resources.cd_trayBack
import com.getcode.ui.components.resources.cd_trayClose
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filter
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

/**
 * A tray for a stepped [flow]: the header (the step's [icon], or a [headerTitle] level with the X
 * for a step with no icon), the step's [page] (a [TrayPage]) and its [actions] in a [TrayActionBar].
 *
 * The X goes back a step, or calls [onClose] on the root; with [onClose] null the root shows no X.
 * System back and predictive back go back a step too, and on the root fall through to the host. A
 * change of step cross-fades the page (and a changed icon) on [TrayMotion] and the card grows or
 * shrinks to it on [TrayMotion.Resize], its top edge moving while the actions stay put.
 *
 * This is the card alone. Present it with a tray host: a route marked `TraySheet`, or
 * `InWindowTraySheet`. A page taller than the screen allows scrolls between the header and actions.
 */
@Composable
fun <Step : Any> TrayStack(
    flow: TrayFlow<Step>,
    onClose: (() -> Unit)?,
    actions: (Step) -> List<TrayAction>,
    modifier: Modifier = Modifier,
    icon: (Step) -> TrayIcon? = { null },
    headerTitle: (Step) -> String? = { null },
    style: TrayStyle = TrayStyle.Standard,
    page: @Composable (Step) -> Unit,
) {
    val reducesMotion = rememberTrayReducesMotion()
    val step = flow.current
    val stepActions = actions(step)

    TrayBackHandler(enabled = flow.canGoBack) { flow.back() }

    TrayCard(
        style = style,
        modifier = modifier,
        header = {
            TrayHeader(
                content = HeaderContent(icon(step), headerTitle(step)),
                iconColor = style.iconColor,
                reducesMotion = reducesMotion,
                close = when {
                    flow.canGoBack -> CloseAction(Res.string.cd_trayBack) { flow.back() }
                    onClose != null -> CloseAction(Res.string.cd_trayClose, onClose)
                    else -> null
                },
            )
        },
        page = {
            AnimatedContent(
                targetState = step,
                transitionSpec = TrayMotion.pageTransition(reducesMotion),
                contentAlignment = Alignment.TopStart,
                label = "Tray page",
            ) { shown ->
                Box(Modifier.fillMaxWidth()) { page(shown) }
            }
        },
        actions = if (stepActions.isEmpty()) null else {
            { TrayActionBar(stepActions) }
        },
    )
}

/**
 * A one-step tray: a [title], an optional [message] and [content], the [icon] and the [actions].
 * The X calls [onClose]; with it null there is no X.
 */
@Composable
fun Tray(
    title: String,
    actions: List<TrayAction>,
    onClose: (() -> Unit)?,
    modifier: Modifier = Modifier,
    message: String? = null,
    icon: TrayIcon? = null,
    style: TrayStyle = TrayStyle.Standard,
    content: (@Composable () -> Unit)? = null,
) {
    val flow = rememberTrayFlow(SingleStep)
    TrayStack(
        flow = flow,
        onClose = onClose,
        actions = { actions },
        modifier = modifier,
        icon = { icon },
        style = style,
    ) {
        TrayPage(title = title, message = message, content = content)
    }
}

private object SingleStep

// Header

private data class HeaderContent(val icon: TrayIcon?, val title: String?)

private class CloseAction(
    val description: StringResource,
    val onClick: () -> Unit,
)

@Composable
private fun TrayHeader(
    content: HeaderContent,
    iconColor: Color,
    reducesMotion: Boolean,
    close: CloseAction?,
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        // The same icon on the next step stays put; only a change swaps it.
        AnimatedContent(
            targetState = content,
            modifier = Modifier.weight(1f),
            transitionSpec = {
                if (initialState.icon == null && targetState.icon == null) {
                    TrayMotion.headerTitleTransition<HeaderContent>().invoke(this)
                } else {
                    TrayMotion.pageTransition<HeaderContent>(reducesMotion).invoke(this)
                }
            },
            contentAlignment = Alignment.TopStart,
            label = "Tray header",
        ) { shown ->
            // The weighted region hands its full width down as a minimum; this lets the icon keep
            // its own size at the top left instead of stretching and drawing centred.
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopStart) {
                when {
                    shown.icon != null -> TrayIconView(shown.icon, iconColor)
                    shown.title != null -> Box(
                        Modifier.heightIn(min = TrayMetrics.CloseSize),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        Text(
                            text = shown.title,
                            style = MaterialTheme.typography.titleLarge,
                            color = CodeTheme.colors.textMain,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.semantics { heading() },
                        )
                    }
                    else -> Spacer(Modifier.size(TrayMetrics.CloseSize))
                }
            }
        }
        if (close != null) {
            TrayCloseButton(
                contentDescription = stringResource(close.description),
                onClick = close.onClick,
                // Read last, after the title, page and actions, as iOS's VoiceOver order has it.
                modifier = Modifier.semantics { traversalIndex = 1f },
            )
        } else {
            Spacer(Modifier.size(TrayMetrics.CloseSize))
        }
    }
}

// Card

/**
 * The card: [header], [page] and [actions] on the tray's surface, laid out at their natural height
 * and drawn at a height that springs to it.
 *
 * The card's own size is never the animated height. It takes a taller height at once and keeps a
 * shorter one's old height until the spring settles, so a host sheet sized from it jumps up at once
 * and drops after the card has settled, and never measures every frame (#1929). The surface is
 * drawn bottom-aligned in that size at the animated height; the header rides its top edge, the
 * actions sit on its bottom, and the page between them is clipped to it.
 */
@Composable
internal fun TrayCard(
    style: TrayStyle,
    header: @Composable () -> Unit,
    page: @Composable () -> Unit,
    actions: (@Composable () -> Unit)?,
    modifier: Modifier = Modifier,
    resize: TrayResizeState = rememberTrayResizeState(),
) {
    LaunchedEffect(resize) { resize.run() }

    val radius = TrayMetrics.cornerRadius(displayCornerRadius())
    val surface = CodeTheme.colors.backgroundSecondary
    // iOS's darkness is tuned for the dark card only; on the light card it reads as grey mud.
    val darkness = CodeTheme.colors.scrim
        .copy(alpha = if (CodeTheme.colors.isDark) TrayMetrics.ErrorFadeDarkness else 0f)
    val red = CodeTheme.colors.bannerError
    val fadesRed = style.fadesRed

    val pageScroll = rememberScrollState()
    Layout(
        contents = listOf(
            header,
            { Box(Modifier.verticalScroll(pageScroll)) { page() } },
            actions ?: {},
        ),
        modifier = modifier
            .fillMaxWidth()
            .semantics { isTraversalGroup = true }
            .graphicsLayer {
                shape = TraySurfaceShape(radius, resize.surfaceHeight())
                clip = true
            }
            .drawBehind {
                val height = resize.surfaceHeight()
                val top = size.height - height
                drawRect(surface, topLeft = Offset(0f, top), size = Size(size.width, height))
                if (fadesRed) {
                    drawRect(darkness, topLeft = Offset(0f, top), size = Size(size.width, height))
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(red.copy(alpha = TrayMetrics.ErrorFadeStrength), red.copy(alpha = 0f)),
                            startY = top,
                            endY = top + height * TrayMetrics.ErrorFadeLength,
                        ),
                        topLeft = Offset(0f, top),
                        size = Size(size.width, height),
                    )
                }
            },
        measurePolicy = remember(resize) { TrayCardMeasurePolicy(resize) },
    )
}

private class TrayCardMeasurePolicy(private val resize: TrayResizeState) : MultiContentMeasurePolicy {

    override fun MeasureScope.measure(
        measurables: List<List<Measurable>>,
        constraints: Constraints,
    ): MeasureResult {
        val (headerSlot, pageSlot, actionsSlot) = measurables
        val padding = TrayMetrics.Padding.roundToPx()
        val width = constraints.maxWidth
        val inner = Constraints(maxWidth = (width - 2 * padding).coerceAtLeast(0))

        val header = headerSlot.map { it.measure(inner) }
        val actions = actionsSlot.map { it.measure(inner) }
        val headerHeight = header.maxOfOrNull { it.height } ?: 0
        val actionsHeight = actions.maxOfOrNull { it.height } ?: 0
        val iconToTitle = TrayMetrics.IconToTitle.roundToPx()
        val actionsGap = if (actionsHeight > 0) TrayMetrics.ContentToActions.roundToPx() else 0
        val fixed = padding + headerHeight + iconToTitle + actionsGap + actionsHeight + padding

        val pageMax = if (constraints.hasBoundedHeight) {
            (constraints.maxHeight - fixed).coerceAtLeast(0)
        } else {
            Constraints.Infinity
        }
        val page = pageSlot.map { it.measure(inner.copy(maxHeight = pageMax)) }
        val pageHeight = page.maxOfOrNull { it.height } ?: 0

        val target = fixed + pageHeight
        resize.record(target)
        val height = constraints.constrainHeight(maxOf(resize.held, target))

        return layout(width, height) {
            val surfaceTop = height - resize.surfaceHeight().roundToInt()
            val headerY = surfaceTop + padding
            header.forEach { it.placeRelative(padding, headerY) }
            page.forEach { it.placeRelative(padding, headerY + headerHeight + iconToTitle) }
            actions.forEach { it.placeRelative(padding, height - padding - actionsHeight) }
        }
    }
}

private fun Constraints.constrainHeight(height: Int): Int =
    height.coerceIn(minHeight, if (hasBoundedHeight) maxHeight else Int.MAX_VALUE)

/** A rounded rectangle [surfaceHeight] tall at the bottom of the bounds: the card's drawn surface. */
private class TraySurfaceShape(private val radius: Dp, private val surfaceHeight: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val r = with(density) { radius.toPx() }
        return Outline.Rounded(
            RoundRect(
                left = 0f,
                top = (size.height - surfaceHeight).coerceAtLeast(0f),
                right = size.width,
                bottom = size.height,
                cornerRadius = CornerRadius(r, r),
            )
        )
    }
}

/**
 * The card's heights: the [target] it measures at, the [held] height it reports (never below a
 * height the spring is still leaving), and the animated surface height.
 */
@Stable
internal class TrayResizeState {

    /** The card's natural height, recorded by its measure. */
    var target: Int by mutableIntStateOf(0)
        private set

    /** The height the card reports while a shrink is still settling. */
    var held: Int by mutableIntStateOf(0)
        private set

    private var started by mutableStateOf(false)
    private val surface = Animatable(0f)

    /**
     * Records [height] from the card's measure. The comparison doesn't observe [target], so the
     * measure that writes it never re-runs for it.
     */
    fun record(height: Int) {
        if (Snapshot.withoutReadObservation { target } != height) target = height
    }

    /** The surface's drawn height: the spring's value, or the target before the first settle. */
    fun surfaceHeight(): Float = if (started) surface.value else target.toFloat()

    /** Springs the surface to each new target; the held height drops only once a shrink settles. */
    suspend fun run() {
        snapshotFlow { target }
            .filter { it > 0 }
            .collectLatest { next ->
                if (!started) {
                    surface.snapTo(next.toFloat())
                    held = next
                    started = true
                    return@collectLatest
                }
                held = maxOf(held, next)
                surface.animateTo(next.toFloat(), TrayMotion.Resize)
                held = next
            }
    }
}

@Composable
internal fun rememberTrayResizeState(): TrayResizeState = remember { TrayResizeState() }
