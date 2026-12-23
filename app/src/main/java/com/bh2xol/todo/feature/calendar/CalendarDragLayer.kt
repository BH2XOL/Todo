package com.bh2xol.todo.feature.calendar

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bh2xol.todo.core.model.TodoItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

/*
 * Calendar drag & resize — three layer architecture:
 *
 *  1. Grid layer     : the month / week views. Only provide geometry (column width, row height).
 *  2. Task bar layer : stateless bars. They never translate or resize themselves; while dragged they
 *                      simply fade in place (keeping their slot, so nothing reflows).
 *  3. Ghost layer    : [CalendarDragGhostOverlay], hosted once in the calendar root Box. It is the only
 *                      thing that moves during a drag (placement / draw phase only, no recomposition),
 *                      so it can cross week rows without clipping or z-index fights.
 *
 * After release the ghost stays at the snapped target ("optimistic preview") until fresh items arrive,
 * which removes the snap-back flash while the repository refresh is in flight. Invalid drops animate
 * the ghost back to its origin.
 */

internal val LocalCalendarDragController = staticCompositionLocalOf<CalendarDragController?> { null }

internal enum class CalendarDragPhase { IDLE, DRAGGING, PENDING, RETURNING }

internal class CalendarDragSession(
    val item: TodoItem,
    val axis: CalendarDragAxis,
    val mode: CalendarDragMode,
    /** Bar bounds in calendar-root coordinates at drag start. */
    val originRect: Rect,
    val colWidthPx: Float,
    /** DAYS: month week-row height (0 = horizontal only). TIMED: hour height. */
    val rowHeightPx: Float,
    /** Minimal visual extent along the resize axis. */
    val minExtentPx: Float,
    val minDeltaY: Float,
    val maxDeltaY: Float,
    val clipRectProvider: (() -> Rect?)?,
    val accent: Color,
    val title: String,
    val subtitle: String?,
    val zone: ZoneId,
)

@Stable
internal class CalendarDragController(private val scope: CoroutineScope) {
    /** Coordinates of the calendar root Box hosting the ghost overlay. */
    var rootCoordinates: LayoutCoordinates? = null

    /** Persists the updated item. Returns false when validation failed (ghost springs back). */
    var onCommit: (TodoItem) -> Boolean = { false }

    /** Latest items list seen by the calendar (updated from composition). */
    var currentItems: List<TodoItem>? = null
    var use24Hour: Boolean = true

    var pagerLocked by mutableStateOf(false)
        private set

    /** True while an edge handle is pressed or a drag is active; locks pager AND scroll containers. */
    val scrollLocked: Boolean
        get() = pagerLocked || phase == CalendarDragPhase.DRAGGING
    var session by mutableStateOf<CalendarDragSession?>(null)
        private set
    var phase by mutableStateOf(CalendarDragPhase.IDLE)
        private set

    private var dx by mutableFloatStateOf(0f)
    private var dy by mutableFloatStateOf(0f)
    private var settleFraction by mutableFloatStateOf(0f)
    private var settleFrom = Rect.Zero
    private var settleTo = Rect.Zero
    private var pendingSnapshot: List<TodoItem>? = null
    private var settleJob: Job? = null

    fun isFaded(itemId: String): Boolean = session?.item?.id == itemId

    /** Called on pointer DOWN on a resize handle: stops the pager before touch slop is reached. */
    fun lockPager() {
        pagerLocked = true
    }

    fun releasePagerLock() {
        if (phase != CalendarDragPhase.DRAGGING) pagerLocked = false
    }

    fun begin(newSession: CalendarDragSession) {
        settleJob?.cancel()
        settleJob = null
        pendingSnapshot = null
        dx = 0f
        dy = 0f
        settleFraction = 0f
        session = newSession
        phase = CalendarDragPhase.DRAGGING
        pagerLocked = true
    }

    fun dragBy(delta: Offset) {
        val s = session ?: return
        if (phase != CalendarDragPhase.DRAGGING) return
        val clamped = clampDelta(s, Offset(dx + delta.x, dy + delta.y))
        dx = clamped.x
        dy = clamped.y
    }

    fun end() {
        val s = session ?: return
        if (phase != CalendarDragPhase.DRAGGING) return
        pagerLocked = false
        val delta = effectiveDelta(s)
        val from = rectFor(s, delta)
        val snap = CalendarDragMath.snap(s.axis, s.mode, delta.x, delta.y, s.colWidthPx, s.rowHeightPx)
        if (snap.isZero) {
            settle(from, s.originRect, clearAfter = true)
            return
        }
        val updated = CalendarDragMath.resolve(s.item, s.axis, s.mode, snap, s.zone)
        if (updated.startAtMillis == s.item.startAtMillis && updated.endAtMillis == s.item.endAtMillis) {
            settle(from, s.originRect, clearAfter = true)
            return
        }
        pendingSnapshot = currentItems
        val ok = runCatching { onCommit(updated) }.getOrDefault(false)
        if (ok) {
            settle(from, rectFor(s, snappedDelta(s, delta)), clearAfter = false)
        } else {
            pendingSnapshot = null
            settle(from, s.originRect, clearAfter = true)
        }
    }

    fun cancel() {
        val s = session
        pagerLocked = false
        if (s == null || phase != CalendarDragPhase.DRAGGING) return
        settle(rectFor(s, effectiveDelta(s)), s.originRect, clearAfter = true)
    }

    fun clear() {
        val job = settleJob
        settleJob = null
        session = null
        phase = CalendarDragPhase.IDLE
        pendingSnapshot = null
        dx = 0f
        dy = 0f
        settleFraction = 0f
        pagerLocked = false
        job?.cancel()
    }

    /** Fresh items arrived → the real bar is now at its new slot, drop the optimistic ghost. */
    fun onItemsChanged(items: List<TodoItem>) {
        if (phase == CalendarDragPhase.PENDING && pendingSnapshot != null && items !== pendingSnapshot) {
            clear()
        }
    }

    private fun settle(from: Rect, to: Rect, clearAfter: Boolean) {
        settleJob?.cancel()
        settleFrom = from
        settleTo = to
        settleFraction = 0f
        phase = if (clearAfter) CalendarDragPhase.RETURNING else CalendarDragPhase.PENDING
        settleJob = scope.launch {
            animate(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = if (clearAfter) 220 else 140,
                    easing = FastOutSlowInEasing,
                ),
            ) { value, _ -> settleFraction = value }
            if (!clearAfter) delay(PENDING_TIMEOUT_MS)
            clear()
        }
    }

    // ---- geometry (read from layout / draw phase only) ----

    private fun clampDelta(s: CalendarDragSession, raw: Offset): Offset {
        val maxShrinkX = (s.originRect.width - s.minExtentPx).coerceAtLeast(0f)
        val maxShrinkY = (s.originRect.height - s.minExtentPx).coerceAtLeast(0f)
        return when (s.axis) {
            CalendarDragAxis.DAYS -> when (s.mode) {
                CalendarDragMode.MOVE -> Offset(raw.x, if (s.rowHeightPx > 0f) raw.y else 0f)
                CalendarDragMode.RESIZE_START -> Offset(raw.x.coerceAtMost(maxShrinkX), 0f)
                CalendarDragMode.RESIZE_END -> Offset(raw.x.coerceAtLeast(-maxShrinkX), 0f)
            }
            CalendarDragAxis.TIMED -> {
                val minY = when (s.mode) {
                    CalendarDragMode.MOVE, CalendarDragMode.RESIZE_START -> s.minDeltaY
                    CalendarDragMode.RESIZE_END -> (-maxShrinkY).coerceAtLeast(s.minDeltaY)
                }
                val maxY = when (s.mode) {
                    CalendarDragMode.MOVE, CalendarDragMode.RESIZE_END -> s.maxDeltaY
                    CalendarDragMode.RESIZE_START -> maxShrinkY.coerceAtMost(s.maxDeltaY)
                }.coerceAtLeast(minY)
                val x = if (s.mode == CalendarDragMode.MOVE) raw.x else 0f
                Offset(x, raw.y.coerceIn(minY, maxY))
            }
        }
    }

    private fun effectiveDelta(s: CalendarDragSession): Offset = clampDelta(s, Offset(dx, dy))

    private fun snappedDelta(s: CalendarDragSession, d: Offset): Offset {
        val colW = s.colWidthPx.coerceAtLeast(1f)
        val rawSnapped = when (s.axis) {
            CalendarDragAxis.DAYS -> {
                val x = (d.x / colW).roundToInt() * colW
                val y = if (s.mode == CalendarDragMode.MOVE && s.rowHeightPx > 0f) {
                    (d.y / s.rowHeightPx).roundToInt() * s.rowHeightPx
                } else {
                    0f
                }
                Offset(x, y)
            }
            CalendarDragAxis.TIMED -> {
                val stepPx = (s.rowHeightPx * CalendarDragMath.MINUTES_PER_STEP / 60f).coerceAtLeast(1f)
                val x = if (s.mode == CalendarDragMode.MOVE) (d.x / colW).roundToInt() * colW else 0f
                Offset(x, (d.y / stepPx).roundToInt() * stepPx)
            }
        }
        return clampDelta(s, rawSnapped)
    }

    private fun rectFor(s: CalendarDragSession, d: Offset): Rect {
        val o = s.originRect
        return when (s.mode) {
            CalendarDragMode.MOVE -> o.translate(d)
            CalendarDragMode.RESIZE_START -> if (s.axis == CalendarDragAxis.DAYS) {
                Rect(o.left + d.x, o.top, o.right, o.bottom)
            } else {
                Rect(o.left, o.top + d.y, o.right, o.bottom)
            }
            CalendarDragMode.RESIZE_END -> if (s.axis == CalendarDragAxis.DAYS) {
                Rect(o.left, o.top, o.right + d.x, o.bottom)
            } else {
                Rect(o.left, o.top, o.right, o.bottom + d.y)
            }
        }
    }

    fun ghostRect(): Rect {
        val s = session ?: return Rect.Zero
        return when (phase) {
            CalendarDragPhase.DRAGGING -> rectFor(s, effectiveDelta(s))
            CalendarDragPhase.IDLE -> s.originRect
            else -> lerp(settleFrom, settleTo, settleFraction)
        }
    }

    /** Snapped landing slot shown as a dashed outline while dragging. */
    fun dropTargetRect(): Rect? {
        val s = session ?: return null
        if (phase != CalendarDragPhase.DRAGGING) return null
        return rectFor(s, snappedDelta(s, effectiveDelta(s)))
    }

    fun previewLabel(): String? {
        val s = session ?: return null
        if (phase != CalendarDragPhase.DRAGGING) return null
        val d = effectiveDelta(s)
        val snap = CalendarDragMath.snap(s.axis, s.mode, d.x, d.y, s.colWidthPx, s.rowHeightPx)
        val target = CalendarDragMath.resolve(s.item, s.axis, s.mode, snap, s.zone, nowMillis = 0L)
        return formatRange(target, s.axis, s.zone, use24Hour)
    }

    companion object {
        private const val PENDING_TIMEOUT_MS = 1_500L
        private val DATE_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("M/d", Locale.getDefault())
        private val TIME_24: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault())
        private val TIME_12: DateTimeFormatter = DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault())

        fun formatRange(item: TodoItem, axis: CalendarDragAxis, zone: ZoneId, use24Hour: Boolean): String? {
            val startMs = item.startAtMillis ?: return null
            val start = Instant.ofEpochMilli(startMs).atZone(zone)
            val end = Instant.ofEpochMilli(item.endAtMillis ?: startMs).atZone(zone)
            return when (axis) {
                CalendarDragAxis.DAYS -> {
                    val s = start.toLocalDate()
                    val e = end.toLocalDate()
                    if (s == e) DATE_FMT.format(s) else "${DATE_FMT.format(s)} – ${DATE_FMT.format(e)}"
                }
                CalendarDragAxis.TIMED -> {
                    val tf = if (use24Hour) TIME_24 else TIME_12
                    if (start.toLocalDate() == end.toLocalDate()) {
                        "${DATE_FMT.format(start)}  ${tf.format(start)} – ${tf.format(end)}"
                    } else {
                        "${DATE_FMT.format(start)} ${tf.format(start)} – ${DATE_FMT.format(end)} ${tf.format(end)}"
                    }
                }
            }
        }
    }
}

/** Everything a bar needs to describe itself to the drag layer. */
internal class CalendarDragSpec(
    val item: TodoItem,
    val axis: CalendarDragAxis,
    val allowMove: Boolean,
    val allowResizeStart: Boolean,
    val allowResizeEnd: Boolean,
    val colWidthPx: Float,
    val rowHeightPx: Float,
    val minExtentPx: Float,
    val accent: Color,
    val title: String,
    val subtitle: String?,
    val zone: ZoneId,
    val minDeltaY: Float = Float.NEGATIVE_INFINITY,
    val maxDeltaY: Float = Float.POSITIVE_INFINITY,
    val clipRectProvider: (() -> Rect?)? = null,
)

private class CoordinatesHolder {
    var coordinates: LayoutCoordinates? = null
}

private enum class PressOutcome { TAP, CANCEL, LONG_PRESS }

/**
 * Unified gesture handling for a calendar bar / block:
 * - DOWN inside an edge hot zone → pager locked immediately, down consumed, resize starts after a tiny slop
 *   (tap without movement still opens the inspector).
 * - DOWN elsewhere → tap opens the inspector, long-press starts a move, a quick swipe is left to the
 *   pager / scroll containers.
 */
@Composable
internal fun rememberCalendarDragModifier(
    spec: CalendarDragSpec,
    edgeHotZone: Dp,
    onTap: () -> Unit,
): Modifier {
    val controller = LocalCalendarDragController.current ?: return Modifier.clickable(onClick = onTap)
    val latestSpec by rememberUpdatedState(spec)
    val latestTap by rememberUpdatedState(onTap)
    val haptic = LocalHapticFeedback.current
    val latestHaptic by rememberUpdatedState(haptic)
    val holder = remember { CoordinatesHolder() }
    val edgePx = with(LocalDensity.current) { edgeHotZone.toPx() }

    return Modifier
        .onGloballyPositioned { holder.coordinates = it }
        .pointerInput(controller, spec.item.id, spec.axis, edgePx) {
            fun startSession(mode: CalendarDragMode): Boolean {
                val root = controller.rootCoordinates ?: return false
                val own = holder.coordinates ?: return false
                if (!root.isAttached || !own.isAttached) return false
                val s = latestSpec
                controller.begin(
                    CalendarDragSession(
                        item = s.item,
                        axis = s.axis,
                        mode = mode,
                        originRect = root.localBoundingBoxOf(own, clipBounds = false),
                        colWidthPx = s.colWidthPx,
                        rowHeightPx = s.rowHeightPx,
                        minExtentPx = s.minExtentPx,
                        minDeltaY = s.minDeltaY,
                        maxDeltaY = s.maxDeltaY,
                        clipRectProvider = s.clipRectProvider,
                        accent = s.accent,
                        title = s.title,
                        subtitle = s.subtitle,
                        zone = s.zone,
                    )
                )
                return true
            }

            awaitEachGesture {
                var sessionStarted = false
                try {
                    val down = awaitFirstDown(requireUnconsumed = true)
                    val spec0 = latestSpec
                    val horizontal = spec0.axis == CalendarDragAxis.DAYS
                    val extent = (if (horizontal) size.width else size.height).toFloat()
                    val pos = if (horizontal) down.position.x else down.position.y
                    val edge = edgePx.coerceAtMost(extent * 0.34f)
                    val mode = when {
                        spec0.allowResizeStart && pos <= edge -> CalendarDragMode.RESIZE_START
                        spec0.allowResizeEnd && pos >= extent - edge -> CalendarDragMode.RESIZE_END
                        else -> CalendarDragMode.MOVE
                    }

                    if (mode != CalendarDragMode.MOVE) {
                        // Lock the pager on DOWN, before touch slop, and own the whole stream.
                        down.consume()
                        controller.lockPager()
                        val slop = viewConfiguration.touchSlop * 0.4f
                        var accumulated = Offset.Zero
                        while (true) {
                            val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id }
                            if (change == null) {
                                controller.releasePagerLock()
                                return@awaitEachGesture
                            }
                            if (!change.pressed) {
                                change.consume()
                                controller.releasePagerLock()
                                latestTap()
                                return@awaitEachGesture
                            }
                            accumulated += change.positionChange()
                            change.consume()
                            if (accumulated.getDistance() > slop) break
                        }
                        if (!startSession(mode)) {
                            controller.releasePagerLock()
                            return@awaitEachGesture
                        }
                        sessionStarted = true
                        latestHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        controller.dragBy(accumulated)
                        if (dragLoop(down.id, controller)) controller.end() else controller.cancel()
                    } else {
                        val timeout = if (spec0.allowMove) viewConfiguration.longPressTimeoutMillis else null
                        when (awaitTapOrLongPress(down, timeout)) {
                            PressOutcome.TAP -> latestTap()
                            PressOutcome.CANCEL -> Unit
                            PressOutcome.LONG_PRESS -> {
                                if (startSession(CalendarDragMode.MOVE)) {
                                    sessionStarted = true
                                    latestHaptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    if (dragLoop(down.id, controller)) controller.end() else controller.cancel()
                                }
                            }
                        }
                    }
                } catch (e: CancellationException) {
                    if (sessionStarted) controller.cancel() else controller.releasePagerLock()
                    throw e
                }
            }
        }
}

private suspend fun AwaitPointerEventScope.awaitTapOrLongPress(
    down: PointerInputChange,
    timeoutMillis: Long?,
): PressOutcome {
    val waitForRelease: suspend AwaitPointerEventScope.() -> PressOutcome = {
        var outcome: PressOutcome? = null
        while (outcome == null) {
            val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id }
            outcome = when {
                change == null -> PressOutcome.CANCEL
                !change.pressed -> if (change.isConsumed) {
                    PressOutcome.CANCEL
                } else {
                    change.consume()
                    PressOutcome.TAP
                }
                change.isConsumed -> PressOutcome.CANCEL
                (change.position - down.position).getDistance() > viewConfiguration.touchSlop -> PressOutcome.CANCEL
                else -> null
            }
        }
        outcome
    }
    return if (timeoutMillis == null) {
        waitForRelease()
    } else {
        withTimeoutOrNull(timeoutMillis, waitForRelease) ?: PressOutcome.LONG_PRESS
    }
}

/** Feeds pointer deltas into the controller. Returns true on a normal release, false if the pointer was lost. */
private suspend fun AwaitPointerEventScope.dragLoop(
    pointerId: PointerId,
    controller: CalendarDragController,
): Boolean {
    while (true) {
        val change = awaitPointerEvent().changes.firstOrNull { it.id == pointerId } ?: return false
        if (!change.pressed) {
            change.consume()
            return true
        }
        val delta = change.positionChange()
        change.consume()
        if (delta != Offset.Zero) controller.dragBy(delta)
    }
}

/**
 * Top-level ghost layer. Must be placed in the same Box whose coordinates are given to
 * [CalendarDragController.rootCoordinates], above the calendar content.
 */
@Composable
internal fun CalendarDragGhostOverlay(
    controller: CalendarDragController,
    modifier: Modifier = Modifier,
) {
    val session = controller.session ?: return
    val accent = session.accent
    val ghostShape = RoundedCornerShape(6.dp)
    val surface = MaterialTheme.colorScheme.surface
    val label by remember(session) { derivedStateOf { controller.previewLabel() } }

    Box(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clipToRootRect { session.clipRectProvider?.invoke() },
        ) {
            // Snapped landing slot (draw phase only).
            Spacer(
                modifier = Modifier
                    .fillMaxSize()
                    .drawBehind {
                        val target = controller.dropTargetRect() ?: return@drawBehind
                        val radius = CornerRadius(6.dp.toPx())
                        drawRoundRect(
                            color = accent.copy(alpha = 0.10f),
                            topLeft = target.topLeft,
                            size = target.size,
                            cornerRadius = radius,
                        )
                        drawRoundRect(
                            color = accent.copy(alpha = 0.75f),
                            topLeft = target.topLeft,
                            size = target.size,
                            cornerRadius = radius,
                            style = Stroke(
                                width = 1.2.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx())),
                            ),
                        )
                    },
            )

            // Floating ghost: geometry is read in the layout phase only → no recomposition per frame.
            Box(
                modifier = Modifier
                    .placeAtRect { controller.ghostRect() }
                    .graphicsLayer {
                        shadowElevation = 8.dp.toPx()
                        shape = ghostShape
                        clip = true
                    }
                    .background(surface)
                    .background(accent.copy(alpha = 0.26f))
                    .border(1.2.dp, accent.copy(alpha = 0.85f), ghostShape)
                    .padding(horizontal = 8.dp, vertical = 2.dp),
                contentAlignment = if (session.axis == CalendarDragAxis.DAYS) Alignment.CenterStart else Alignment.TopStart,
            ) {
                if (session.axis == CalendarDragAxis.DAYS) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        if (!session.subtitle.isNullOrBlank()) {
                            Text(
                                text = session.subtitle,
                                fontSize = 9.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(0.45f, fill = false),
                            )
                            Text(text = "·", fontSize = 9.sp, color = accent)
                        }
                        Text(
                            text = session.title,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier.padding(vertical = 2.dp),
                        verticalArrangement = Arrangement.spacedBy(1.dp),
                    ) {
                        if (!session.subtitle.isNullOrBlank()) {
                            Text(
                                text = session.subtitle,
                                fontSize = 9.sp,
                                lineHeight = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Text(
                            text = session.title,
                            fontSize = 10.5.sp,
                            lineHeight = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        // Snapped target date / time pill (kept unclipped, clamped inside root bounds).
        val text = label
        if (text != null) {
            Box(
                modifier = Modifier.placeNextToRect {
                    val raw = controller.ghostRect()
                    val clip = session.clipRectProvider?.invoke()
                    if (clip == null) raw else raw.intersect(clip).let { if (it.isEmpty) raw else it }
                },
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.inverseSurface,
                    shadowElevation = 3.dp,
                ) {
                    Text(
                        text = text,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.inverseOnSurface,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }
        }
    }
}

private fun Modifier.clipToRootRect(rect: () -> Rect?): Modifier = drawWithContent {
    val r = rect()
    if (r == null) {
        drawContent()
    } else {
        clipRect(left = r.left, top = r.top, right = r.right, bottom = r.bottom) {
            this@drawWithContent.drawContent()
        }
    }
}

/** Measures the content exactly to [rect] and places it at its top-left (layout phase read). */
private fun Modifier.placeAtRect(rect: () -> Rect): Modifier = layout { measurable, constraints ->
    val r = rect()
    val w = r.width.roundToInt().coerceAtLeast(1)
    val h = r.height.roundToInt().coerceAtLeast(1)
    val placeable = measurable.measure(Constraints.fixed(w, h))
    val layoutW = if (constraints.hasBoundedWidth) constraints.maxWidth else w
    val layoutH = if (constraints.hasBoundedHeight) constraints.maxHeight else h
    layout(layoutW, layoutH) {
        placeable.place(r.left.roundToInt(), r.top.roundToInt())
    }
}

/** Places wrap-content above [rect] (or below when there is no room), clamped horizontally. */
private fun Modifier.placeNextToRect(rect: () -> Rect): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
    val layoutW = if (constraints.hasBoundedWidth) constraints.maxWidth else placeable.width
    val layoutH = if (constraints.hasBoundedHeight) constraints.maxHeight else placeable.height
    layout(layoutW, layoutH) {
        val r = rect()
        val gap = 6.dp.roundToPx()
        val x = r.left.roundToInt().coerceIn(0, (layoutW - placeable.width).coerceAtLeast(0))
        val above = r.top.roundToInt() - placeable.height - gap
        val y = (if (above >= 0) above else (r.bottom.roundToInt() + gap))
            .coerceIn(0, (layoutH - placeable.height).coerceAtLeast(0))
        placeable.place(x, y)
    }
}
