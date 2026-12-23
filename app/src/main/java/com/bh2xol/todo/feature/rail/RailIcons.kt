package com.bh2xol.todo.feature.rail

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.bh2xol.todo.core.model.NavModule
import com.bh2xol.todo.core.model.Priority
import com.bh2xol.todo.core.theme.LocalIsDarkTheme
import com.bh2xol.todo.core.theme.LocalTodoThemePack
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun NavModuleIcon(
    module: NavModule,
    modifier: Modifier = Modifier,
    size: Dp = 22.dp,
    tint: Color = LocalContentColor.current,
) {
    when (module) {
        NavModule.TODO -> TodoCheckBoxIcon(tint = tint, modifier = modifier.size(size))
        NavModule.CALENDAR -> CalendarGridIcon(tint = tint, modifier = modifier.size(size))
        NavModule.SEARCH -> SearchMagnifierIcon(tint = tint, modifier = modifier.size(size))
        NavModule.QUADRANT -> QuadrantCloverIcon(tint = tint, modifier = modifier.size(size))
        NavModule.POMODORO -> PomodoroRingDotIcon(tint = tint, modifier = modifier.size(size))
        NavModule.HABIT -> HabitPinClockIcon(tint = tint, modifier = modifier.size(size))
        NavModule.COUNTDOWN -> CountdownCalendarStarIcon(tint = tint, modifier = modifier.size(size))
        NavModule.ASSISTANT -> AssistantSparkleIcon(tint = tint, modifier = modifier.size(size))
        NavModule.SETTINGS -> SettingsHexagonIcon(tint = tint, modifier = modifier.size(size))
    }
}

private fun DrawScope.scale24(): Float = minOf(size.width, size.height) / 24f

/** 2. Todo: filled rounded square with transparent cutout checkmark. */
@Composable
fun TodoCheckBoxIcon(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)) {
        val s = scale24()
        drawRoundRect(
            color = tint,
            topLeft = Offset(3.5f * s, 3.5f * s),
            size = Size(17f * s, 17f * s),
            cornerRadius = CornerRadius(4.5f * s, 4.5f * s),
        )
        val check = Path().apply {
            moveTo(7.8f * s, 12.4f * s)
            lineTo(10.6f * s, 15.2f * s)
            lineTo(16.4f * s, 9.4f * s)
        }
        drawPath(
            path = check,
            color = Color.Black,
            style = Stroke(width = 2.3f * s, cap = StrokeCap.Round, join = StrokeJoin.Round),
            blendMode = BlendMode.Clear,
        )
    }
}

/** 3. Calendar view: filled calendar body with cutout divider and date dots. */
@Composable
fun CalendarGridIcon(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)) {
        val s = scale24()
        drawLine(tint, Offset(8f * s, 2.7f * s), Offset(8f * s, 5.3f * s), strokeWidth = 2f * s, cap = StrokeCap.Round)
        drawLine(tint, Offset(16f * s, 2.7f * s), Offset(16f * s, 5.3f * s), strokeWidth = 2f * s, cap = StrokeCap.Round)
        drawRoundRect(
            color = tint,
            topLeft = Offset(3.5f * s, 4.7f * s),
            size = Size(17f * s, 15.8f * s),
            cornerRadius = CornerRadius(3f * s, 3f * s),
        )
        drawLine(Color.Black, Offset(3.5f * s, 9.2f * s), Offset(20.5f * s, 9.2f * s), strokeWidth = 1.6f * s, blendMode = BlendMode.Clear)
        listOf(
            Offset(8.5f, 13.2f), Offset(12f, 13.2f), Offset(15.5f, 13.2f),
            Offset(8.5f, 16.8f), Offset(12f, 16.8f),
        ).forEach { pt ->
            drawCircle(Color.Black, radius = 1.15f * s, center = Offset(pt.x * s, pt.y * s), blendMode = BlendMode.Clear)
        }
    }
}

/** Today directory icon: calendar frame showing live day-of-month number inside. */
@Composable
fun TodayCalendarIcon(dayOfMonth: Int, tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)) {
        val s = scale24()
        drawLine(tint, Offset(8f * s, 2.7f * s), Offset(8f * s, 5.3f * s), strokeWidth = 2f * s, cap = StrokeCap.Round)
        drawLine(tint, Offset(16f * s, 2.7f * s), Offset(16f * s, 5.3f * s), strokeWidth = 2f * s, cap = StrokeCap.Round)
        drawRoundRect(
            color = tint,
            topLeft = Offset(3.5f * s, 4.7f * s),
            size = Size(17f * s, 15.8f * s),
            cornerRadius = CornerRadius(3f * s, 3f * s),
        )
        drawLine(Color.Black, Offset(3.5f * s, 9.0f * s), Offset(20.5f * s, 9.0f * s), strokeWidth = 1.5f * s, blendMode = BlendMode.Clear)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.BLACK
            textAlign = Paint.Align.CENTER
            textSize = 8.4f * s
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.CLEAR)
        }
        val textY = 14.8f * s - (paint.descent() + paint.ascent()) / 2f
        drawContext.canvas.nativeCanvas.drawText(dayOfMonth.toString(), 12f * s, textY, paint)
    }
}

/** Inbox directory icon: cardboard box SVG. */
@Composable
fun InboxBoxIcon(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)) {
        val s = scale24()
        val box = Path().apply {
            moveTo(4.2f * s, 8.2f * s)
            lineTo(6.2f * s, 4.2f * s)
            lineTo(17.8f * s, 4.2f * s)
            lineTo(19.8f * s, 8.2f * s)
            lineTo(19.8f * s, 19.2f * s)
            lineTo(4.2f * s, 19.2f * s)
            close()
        }
        drawPath(box, color = tint)
        drawLine(Color.Black, Offset(4.2f * s, 8.6f * s), Offset(19.8f * s, 8.6f * s), strokeWidth = 1.5f * s, blendMode = BlendMode.Clear)
        val slot = Path().apply {
            moveTo(9f * s, 12.2f * s)
            lineTo(15f * s, 12.2f * s)
        }
        drawPath(slot, Color.Black, style = Stroke(width = 1.8f * s, cap = StrokeCap.Round), blendMode = BlendMode.Clear)
    }
}

/** Move action icon: folder/file with an arrow inside. */
@Composable
fun MoveFolderArrowIcon(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)) {
        val s = scale24()
        val folder = Path().apply {
            moveTo(3.5f * s, 6f * s)
            lineTo(9.5f * s, 6f * s)
            lineTo(11.3f * s, 8f * s)
            lineTo(20.5f * s, 8f * s)
            lineTo(20.5f * s, 19f * s)
            lineTo(3.5f * s, 19f * s)
            close()
        }
        drawPath(folder, color = tint)
        val arrow = Path().apply {
            moveTo(8f * s, 13.5f * s)
            lineTo(16f * s, 13.5f * s)
            moveTo(13.2f * s, 10.8f * s)
            lineTo(16f * s, 13.5f * s)
            lineTo(13.2f * s, 16.2f * s)
        }
        drawPath(
            arrow,
            Color.Black,
            style = Stroke(width = 1.9f * s, cap = StrokeCap.Round, join = StrokeJoin.Round),
            blendMode = BlendMode.Clear,
        )
    }
}

/** New folder icon with mathematically centered plus sign inside the folder body. */
@Composable
fun CreateFolderCenteredIcon(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)) {
        val s = scale24()
        val folder = Path().apply {
            moveTo(3.5f * s, 6f * s)
            lineTo(9.5f * s, 6f * s)
            lineTo(11.3f * s, 8f * s)
            lineTo(20.5f * s, 8f * s)
            lineTo(20.5f * s, 19f * s)
            lineTo(3.5f * s, 19f * s)
            close()
        }
        drawPath(folder, color = tint)
        // Folder main rectangle spans x=[3.5, 20.5] (center 12.0), y=[8.0, 19.0] (center 13.5)
        val cx = 12f * s
        val cy = 13.5f * s
        val half = 3.2f * s
        drawLine(
            color = Color.Black,
            start = Offset(cx - half, cy),
            end = Offset(cx + half, cy),
            strokeWidth = 2f * s,
            cap = StrokeCap.Round,
            blendMode = BlendMode.Clear,
        )
        drawLine(
            color = Color.Black,
            start = Offset(cx, cy - half),
            end = Offset(cx, cy + half),
            strokeWidth = 2f * s,
            cap = StrokeCap.Round,
            blendMode = BlendMode.Clear,
        )
    }
}

/** 4. Search: hollow lens magnifying glass. */
@Composable
fun SearchMagnifierIcon(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val s = scale24()
        drawCircle(
            color = tint,
            radius = 6.3f * s,
            center = Offset(10.8f * s, 10.8f * s),
            style = Stroke(width = 2.1f * s),
        )
        drawLine(
            color = tint,
            start = Offset(15.4f * s, 15.4f * s),
            end = Offset(20.5f * s, 20.5f * s),
            strokeWidth = 2.2f * s,
            cap = StrokeCap.Round,
        )
    }
}

/** 5. Quadrant: filled 4-leaf clover quadrants. */
@Composable
fun QuadrantCloverIcon(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val s = scale24()
        // Top-left, top-right, bottom-left, bottom-right clover petals
        val rects = listOf(
            Offset(3.5f, 3.5f),
            Offset(13f, 3.5f),
            Offset(3.5f, 13f),
            Offset(13f, 13f),
        )
        rects.forEach { topLeft ->
            drawRoundRect(
                color = tint,
                topLeft = Offset(topLeft.x * s, topLeft.y * s),
                size = Size(7.5f * s, 7.5f * s),
                cornerRadius = CornerRadius(2.8f * s, 2.8f * s),
            )
        }
    }
}

/** 6. Pomodoro: hollow large circle + filled center dot. */
@Composable
fun PomodoroRingDotIcon(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val s = scale24()
        drawCircle(
            color = tint,
            radius = 8.5f * s,
            center = Offset(12f * s, 12f * s),
            style = Stroke(width = 2f * s),
        )
        drawCircle(
            color = tint,
            radius = 3f * s,
            center = Offset(12f * s, 12f * s),
        )
    }
}

/** 7. Habit: filled map-pin silhouette + cutout 3-o'clock hands. */
@Composable
fun HabitPinClockIcon(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)) {
        val s = scale24()
        val pin = Path().apply {
            moveTo(12f * s, 2.5f * s)
            cubicTo(7.7f * s, 2.5f * s, 4.2f * s, 5.9f * s, 4.2f * s, 10.2f * s)
            cubicTo(4.2f * s, 15.3f * s, 10.5f * s, 20.4f * s, 11.5f * s, 21.2f * s)
            cubicTo(11.8f * s, 21.45f * s, 12.2f * s, 21.45f * s, 12.5f * s, 21.2f * s)
            cubicTo(13.5f * s, 20.4f * s, 19.8f * s, 15.3f * s, 19.8f * s, 10.2f * s)
            cubicTo(19.8f * s, 5.9f * s, 16.3f * s, 2.5f * s, 12f * s, 2.5f * s)
            close()
        }
        drawPath(pin, color = tint)

        val hands = Path().apply {
            moveTo(12f * s, 6.2f * s)
            lineTo(12f * s, 10.4f * s)
            lineTo(15.2f * s, 10.4f * s)
        }
        drawPath(
            hands,
            Color.Black,
            style = Stroke(width = 2f * s, cap = StrokeCap.Round, join = StrokeJoin.Round),
            blendMode = BlendMode.Clear,
        )
    }
}

/** 8. Countdown: filled calendar + cutout header divider and 5-point star. */
@Composable
fun CountdownCalendarStarIcon(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)) {
        val s = scale24()
        drawLine(tint, Offset(8f * s, 2.7f * s), Offset(8f * s, 5.3f * s), strokeWidth = 2f * s, cap = StrokeCap.Round)
        drawLine(tint, Offset(16f * s, 2.7f * s), Offset(16f * s, 5.3f * s), strokeWidth = 2f * s, cap = StrokeCap.Round)
        drawRoundRect(
            color = tint,
            topLeft = Offset(3.5f * s, 4.7f * s),
            size = Size(17f * s, 15.8f * s),
            cornerRadius = CornerRadius(3f * s, 3f * s),
        )
        drawLine(Color.Black, Offset(3.5f * s, 8.8f * s), Offset(20.5f * s, 8.8f * s), strokeWidth = 1.5f * s, blendMode = BlendMode.Clear)

        val star = buildStarPath(cx = 12f * s, cy = 14.5f * s, outerR = 3.7f * s, innerR = 1.6f * s)
        drawPath(star, Color.Black, blendMode = BlendMode.Clear)
    }
}

/** 9. Assistant: filled 4-pointed sparkle star (icon shape only, model-agnostic). */
@Composable
fun AssistantSparkleIcon(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val s = scale24()
        val star = Path().apply {
            moveTo(12f * s, 2.5f * s)
            cubicTo(12f * s, 8.2f * s, 15.8f * s, 12f * s, 21.5f * s, 12f * s)
            cubicTo(15.8f * s, 12f * s, 12f * s, 15.8f * s, 12f * s, 21.5f * s)
            cubicTo(12f * s, 15.8f * s, 8.2f * s, 12f * s, 2.5f * s, 12f * s)
            cubicTo(8.2f * s, 12f * s, 12f * s, 8.2f * s, 12f * s, 2.5f * s)
            close()
        }
        drawPath(star, color = tint)
    }
}

/** 10. Settings: pointy-top filled hexagon with transparent hollow circle center. */
@Composable
fun SettingsHexagonIcon(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)) {
        val s = scale24()
        val hex = Path().apply {
            moveTo(12f * s, 2.4f * s)
            lineTo(20.3f * s, 7.2f * s)
            lineTo(20.3f * s, 16.8f * s)
            lineTo(12f * s, 21.6f * s)
            lineTo(3.7f * s, 16.8f * s)
            lineTo(3.7f * s, 7.2f * s)
            close()
        }
        drawPath(hex, color = tint)
        drawCircle(
            color = Color.Black,
            radius = 3.3f * s,
            center = Offset(12f * s, 12f * s),
            blendMode = BlendMode.Clear,
        )
    }
}

/** Priority flag SVG: High=Red, Medium=Yellow, Low=Green, None=hollow outline. */
@Composable
fun PriorityFlagIcon(
    priority: Priority,
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
    noneColor: Color? = null,
) {
    val pack = LocalTodoThemePack.current
    val palette = if (LocalIsDarkTheme.current) pack.dark else pack.light
    val flagColor = when (priority) {
        Priority.HIGH -> Color(palette.quadrantHigh)
        Priority.MEDIUM -> Color(palette.quadrantMedium)
        Priority.LOW -> Color(palette.quadrantLow)
        Priority.NONE -> noneColor ?: Color(palette.quadrantNone)
    }
    Canvas(modifier = modifier.size(size)) {
        val s = scale24()
        drawLine(
            color = flagColor,
            start = Offset(6f * s, 3.5f * s),
            end = Offset(6f * s, 20.5f * s),
            strokeWidth = 2f * s,
            cap = StrokeCap.Round,
        )
        val banner = Path().apply {
            moveTo(6.5f * s, 4.2f * s)
            lineTo(18.5f * s, 4.2f * s)
            lineTo(15.6f * s, 8.6f * s)
            lineTo(18.5f * s, 13f * s)
            lineTo(6.5f * s, 13f * s)
            close()
        }
        if (priority == Priority.NONE) {
            drawPath(banner, color = flagColor, style = Stroke(width = 1.8f * s, join = StrokeJoin.Round))
        } else {
            drawPath(banner, color = flagColor)
        }
    }
}

private fun buildStarPath(cx: Float, cy: Float, outerR: Float, innerR: Float): Path {
    val path = Path()
    for (i in 0 until 10) {
        val angle = Math.toRadians((-90 + i * 36).toDouble())
        val r = if (i % 2 == 0) outerR else innerR
        val x = (cx + r * cos(angle)).toFloat()
        val y = (cy + r * sin(angle)).toFloat()
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    return path
}
