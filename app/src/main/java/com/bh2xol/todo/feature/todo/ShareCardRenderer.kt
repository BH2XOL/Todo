package com.bh2xol.todo.feature.todo

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.bh2xol.todo.core.model.OutlineNode
import com.bh2xol.todo.core.model.TaskStatus
import com.bh2xol.todo.core.model.TodoItem
import com.bh2xol.todo.core.ui.AppTimeFormatter
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * Renders a crisp, minimalist shareable PNG card for a TodoItem and its outline subtree.
 */
object ShareCardRenderer {

    private const val CARD_WIDTH = 1080
    private const val OUTER_MARGIN = 56f
    private const val INNER_PAD_H = 64f
    private const val INNER_PAD_TOP = 64f
    private const val INNER_PAD_BOTTOM = 52f
    private const val ACCENT_BAR_HEIGHT = 12f
    private const val CARD_RADIUS = 36f
    private const val MIN_HEIGHT = 640
    private const val MAX_HEIGHT = 4096

    private data class PreparedNode(
        val node: OutlineNode,
        val indentPx: Float,
        val textLayout: StaticLayout,
    )

    fun renderToCachePng(
        context: Context,
        item: TodoItem,
        outline: List<OutlineNode>,
        use24Hour: Boolean = true,
    ): File {
        val cardLeft = OUTER_MARGIN
        val cardRight = CARD_WIDTH - OUTER_MARGIN
        val contentWidth = (cardRight - cardLeft - INNER_PAD_H * 2).toInt().coerceAtLeast(200)

        val accentColor = item.colorHex.toInt()
        val bgColor = Color.parseColor("#F6F8FA")
        val cardColor = Color.parseColor("#FFFFFF")
        val borderColor = Color.parseColor("#E2E8F0")
        val titleColor = Color.parseColor("#0F172A")
        val bodyColor = Color.parseColor("#334155")
        val mutedColor = Color.parseColor("#64748B")
        val subtleColor = Color.parseColor("#94A3B8")
        val dividerColor = Color.parseColor("#EEF2F6")
        val doneGreen = Color.parseColor("#16A34A")

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = titleColor
            textSize = 52f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val metaPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mutedColor
            textSize = 30f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
        val notePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = bodyColor
            textSize = 32f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
        val itemPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = titleColor
            textSize = 34f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
        val doneItemPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = subtleColor
            textSize = 34f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            isStrikeThruText = true
        }
        val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = subtleColor
            textSize = 26f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }

        // Build layouts to measure exact height
        val titleLayout = buildLayout(item.title.ifBlank { "无标题" }, titlePaint, contentWidth)

        val metaParts = buildList {
            if (item.startAtMillis != null && item.endAtMillis != null) {
                add(
                    "${AppTimeFormatter.formatDateTime(item.startAtMillis, use24Hour)} ~ " +
                        AppTimeFormatter.formatDateTime(item.endAtMillis, use24Hour),
                )
            } else if (item.startAtMillis != null) {
                add(AppTimeFormatter.formatDateTime(item.startAtMillis, use24Hour))
            }
            if (item.tags.isNotEmpty()) {
                add(item.tags.joinToString("  ") { "#$it" })
            }
        }
        val metaText = metaParts.joinToString("   ·   ")
        val metaLayout = if (metaText.isNotBlank()) buildLayout(metaText, metaPaint, contentWidth) else null

        val noteText = item.note.trim()
        val noteLayout = if (noteText.isNotBlank()) buildLayout(noteText, notePaint, contentWidth) else null

        val circleRadius = 14f
        val circleGap = 22f
        val preparedNodes = outline.map { node ->
            val indentPx = (node.depth.coerceAtMost(5) * 44f)
            val labelPrefix = "${node.numberLabel}. "
            val availableWidth = (contentWidth - indentPx - circleRadius * 2 - circleGap).toInt().coerceAtLeast(160)
            val paint = if (node.item.status.isDoneOrAbandoned) doneItemPaint else itemPaint
            val layout = buildLayout("$labelPrefix${node.item.title}", paint, availableWidth)
            PreparedNode(node = node, indentPx = indentPx, textLayout = layout)
        }

        // Measure total height
        var cursorY = OUTER_MARGIN + ACCENT_BAR_HEIGHT + INNER_PAD_TOP
        cursorY += titleLayout.height
        if (metaLayout != null) {
            cursorY += 20f + metaLayout.height
        }
        if (noteLayout != null) {
            cursorY += 28f + noteLayout.height
        }
        if (preparedNodes.isNotEmpty()) {
            cursorY += 36f // divider spacing
            cursorY += 32f
            preparedNodes.forEachIndexed { idx, pn ->
                cursorY += maxOf(pn.textLayout.height.toFloat(), circleRadius * 2 + 8f)
                if (idx < preparedNodes.lastIndex) cursorY += 22f
            }
        }
        cursorY += 44f // footer divider + spacing
        cursorY += 42f // footer text
        cursorY += INNER_PAD_BOTTOM + OUTER_MARGIN

        val totalHeight = cursorY.toInt().coerceIn(MIN_HEIGHT, MAX_HEIGHT)
        val bitmap = Bitmap.createBitmap(CARD_WIDTH, totalHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // Background
        canvas.drawColor(bgColor)

        // Card container
        val cardRect = RectF(cardLeft, OUTER_MARGIN, cardRight, totalHeight - OUTER_MARGIN)
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = cardColor
            style = Paint.Style.FILL
            setShadowLayer(24f, 0f, 8f, Color.argb(18, 15, 23, 42))
        }
        canvas.drawRoundRect(cardRect, CARD_RADIUS, CARD_RADIUS, cardPaint)

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = borderColor
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }
        canvas.drawRoundRect(cardRect, CARD_RADIUS, CARD_RADIUS, borderPaint)

        // Top accent bar clipped inside rounded card top
        canvas.save()
        val clipPath = android.graphics.Path().apply {
            addRoundRect(cardRect, CARD_RADIUS, CARD_RADIUS, android.graphics.Path.Direction.CW)
        }
        canvas.clipPath(clipPath)
        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            style = Paint.Style.FILL
        }
        canvas.drawRect(cardLeft, OUTER_MARGIN, cardRight, OUTER_MARGIN + ACCENT_BAR_HEIGHT, accentPaint)
        canvas.restore()

        val contentLeft = cardLeft + INNER_PAD_H
        var y = OUTER_MARGIN + ACCENT_BAR_HEIGHT + INNER_PAD_TOP

        // Title
        drawLayout(canvas, titleLayout, contentLeft, y)
        y += titleLayout.height

        // Meta (schedule & tags)
        if (metaLayout != null) {
            y += 20f
            drawLayout(canvas, metaLayout, contentLeft, y)
            y += metaLayout.height
        }

        // Note
        if (noteLayout != null) {
            y += 28f
            drawLayout(canvas, noteLayout, contentLeft, y)
            y += noteLayout.height
        }

        // Outline items
        val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = dividerColor
            strokeWidth = 2f
        }
        val circleStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBD5E1")
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        val circleFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = doneGreen
            style = Paint.Style.FILL
        }
        val checkStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.STROKE
            strokeWidth = 3.5f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }

        if (preparedNodes.isNotEmpty()) {
            y += 36f
            canvas.drawLine(contentLeft, y, cardRight - INNER_PAD_H, y, dividerPaint)
            y += 32f

            preparedNodes.forEachIndexed { idx, pn ->
                val itemLeft = contentLeft + pn.indentPx
                val cx = itemLeft + circleRadius
                val firstLineMid = y + pn.textLayout.getLineBaseline(0) - 11f

                if (pn.node.item.status == TaskStatus.COMPLETED) {
                    canvas.drawCircle(cx, firstLineMid, circleRadius, circleFillPaint)
                    val path = android.graphics.Path().apply {
                        moveTo(cx - 6f, firstLineMid)
                        lineTo(cx - 1.5f, firstLineMid + 5f)
                        lineTo(cx + 6.5f, firstLineMid - 5f)
                    }
                    canvas.drawPath(path, checkStrokePaint)
                } else if (pn.node.item.status == TaskStatus.ABANDONED) {
                    val abandonedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = subtleColor
                        style = Paint.Style.STROKE
                        strokeWidth = 3f
                    }
                    canvas.drawCircle(cx, firstLineMid, circleRadius, abandonedPaint)
                    canvas.drawLine(cx - 5f, firstLineMid, cx + 5f, firstLineMid, abandonedPaint)
                } else {
                    canvas.drawCircle(cx, firstLineMid, circleRadius, circleStrokePaint)
                }

                val textX = itemLeft + circleRadius * 2 + circleGap
                drawLayout(canvas, pn.textLayout, textX, y)

                val rowHeight = maxOf(pn.textLayout.height.toFloat(), circleRadius * 2 + 8f)
                y += rowHeight
                if (idx < preparedNodes.lastIndex) y += 22f
            }
        }

        // Footer
        val footerY = cardRect.bottom - INNER_PAD_BOTTOM
        canvas.drawLine(contentLeft, footerY - 36f, cardRight - INNER_PAD_H, footerY - 36f, dividerPaint)
        val dateStr = LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE)
        val doneCount = outline.count { it.item.status == TaskStatus.COMPLETED }
        val leftFooter = if (outline.isNotEmpty()) "Todo  ·  $doneCount/${outline.size}" else "Todo"
        canvas.drawText(leftFooter, contentLeft, footerY, footerPaint)
        val dateWidth = footerPaint.measureText(dateStr)
        canvas.drawText(dateStr, cardRight - INNER_PAD_H - dateWidth, footerY, footerPaint)

        // Save PNG to cache
        val outDir = File(context.cacheDir, "shared_cards").apply { mkdirs() }
        val outFile = File(outDir, "card_${item.id.take(8)}.png")
        FileOutputStream(outFile).use { fos ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, fos)
        }
        bitmap.recycle()
        return outFile
    }

    private fun buildLayout(text: String, paint: TextPaint, width: Int): StaticLayout {
        return StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(6f, 1.12f)
            .setIncludePad(false)
            .build()
    }

    private fun drawLayout(canvas: Canvas, layout: StaticLayout, x: Float, y: Float) {
        canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
    }
}
