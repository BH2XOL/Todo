package com.bh2xol.todo.feature.assistant

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal enum class MdTableAlign { START, CENTER, END }

internal sealed interface MdBlock {
    data class Heading(val level: Int, val text: String) : MdBlock
    data class Paragraph(val text: String) : MdBlock
    data class CodeBlock(val language: String, val code: String) : MdBlock
    data class BulletItem(val indent: Int, val text: String) : MdBlock
    data class CheckItem(val indent: Int, val checked: Boolean, val text: String) : MdBlock
    data class NumberedItem(val marker: String, val indent: Int, val text: String) : MdBlock
    data class Quote(val text: String) : MdBlock
    data class Table(
        val headers: List<String>,
        val alignments: List<MdTableAlign>,
        val rows: List<List<String>>,
    ) : MdBlock
    data object Divider : MdBlock
}

/**
 * Lightweight pure-Compose Markdown renderer for AI assistant replies and task notes
 * (headings, bold, italic, strikethrough, inline code, fenced code blocks,
 * bullet/numbered/checklist lists, GFM tables, blockquotes, and horizontal rules).
 */
@Composable
fun MarkdownText(
    markdown: String,
    modifier: Modifier = Modifier,
    textColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    val blocks = remember(markdown) { parseMarkdownBlocks(markdown) }
    val primaryColor = MaterialTheme.colorScheme.primary
    val codeBg = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.7f)
    val mutedColor = MaterialTheme.colorScheme.onSurfaceVariant
    val outlineColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.75f)
    val headerBg = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.75f)
    val zebraBg = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.5f)

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        blocks.forEach { block ->
            when (block) {
                is MdBlock.Heading -> {
                    val style = when (block.level) {
                        1 -> MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                        2 -> MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                        else -> MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                    }
                    Text(
                        text = parseInlineMarkdown(block.text, primaryColor, codeBg),
                        style = style,
                        color = textColor,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                is MdBlock.Paragraph -> {
                    Text(
                        text = parseInlineMarkdown(block.text, primaryColor, codeBg),
                        style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
                        color = textColor,
                    )
                }
                is MdBlock.CodeBlock -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(codeBg)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (block.language.isNotBlank()) {
                            Text(
                                text = block.language,
                                style = MaterialTheme.typography.labelSmall,
                                color = mutedColor,
                            )
                        }
                        Box(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                            Text(
                                text = block.code,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                    lineHeight = 19.sp,
                                ),
                                color = textColor,
                            )
                        }
                    }
                }
                is MdBlock.BulletItem -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = (block.indent * 14).dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Text(
                            text = "•",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                            color = primaryColor,
                            modifier = Modifier.padding(end = 6.dp),
                        )
                        Text(
                            text = parseInlineMarkdown(block.text, primaryColor, codeBg),
                            style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
                            color = textColor,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                is MdBlock.CheckItem -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = (block.indent * 14).dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Text(
                            text = if (block.checked) "☑" else "☐",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (block.checked) primaryColor else mutedColor,
                            modifier = Modifier.padding(end = 6.dp),
                        )
                        Text(
                            text = parseInlineMarkdown(block.text, primaryColor, codeBg),
                            style = MaterialTheme.typography.bodyMedium.copy(
                                lineHeight = 22.sp,
                                textDecoration = if (block.checked) TextDecoration.LineThrough else null,
                            ),
                            color = if (block.checked) mutedColor else textColor,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                is MdBlock.NumberedItem -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = (block.indent * 14).dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Text(
                            text = block.marker,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = primaryColor,
                            modifier = Modifier.padding(end = 6.dp),
                        )
                        Text(
                            text = parseInlineMarkdown(block.text, primaryColor, codeBg),
                            style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
                            color = textColor,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                is MdBlock.Table -> {
                    val colCount = block.headers.size.coerceAtLeast(1)
                    val tableShape = RoundedCornerShape(10.dp)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(tableShape)
                            .border(0.8.dp, outlineColor, tableShape)
                            .horizontalScroll(rememberScrollState()),
                    ) {
                        Column(modifier = Modifier.width(IntrinsicSize.Max)) {
                            // Header row
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(headerBg),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                for (c in 0 until colCount) {
                                    val align = when (block.alignments.getOrNull(c)) {
                                        MdTableAlign.CENTER -> TextAlign.Center
                                        MdTableAlign.END -> TextAlign.End
                                        else -> TextAlign.Start
                                    }
                                    Box(
                                        modifier = Modifier
                                            .widthIn(min = 84.dp, max = 260.dp)
                                            .weight(1f)
                                            .padding(horizontal = 10.dp, vertical = 7.dp),
                                    ) {
                                        Text(
                                            text = parseInlineMarkdown(block.headers.getOrElse(c) { "" }, primaryColor, codeBg),
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                fontWeight = FontWeight.SemiBold,
                                                lineHeight = 18.sp,
                                            ),
                                            color = textColor,
                                            textAlign = align,
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                }
                            }
                            block.rows.forEachIndexed { rIdx, rowCells ->
                                HorizontalDivider(thickness = 0.6.dp, color = outlineColor)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(if (rIdx % 2 == 1) zebraBg else Color.Transparent),
                                    verticalAlignment = Alignment.Top,
                                ) {
                                    for (c in 0 until colCount) {
                                        val align = when (block.alignments.getOrNull(c)) {
                                            MdTableAlign.CENTER -> TextAlign.Center
                                            MdTableAlign.END -> TextAlign.End
                                            else -> TextAlign.Start
                                        }
                                        Box(
                                            modifier = Modifier
                                                .widthIn(min = 84.dp, max = 260.dp)
                                                .weight(1f)
                                                .padding(horizontal = 10.dp, vertical = 6.dp),
                                        ) {
                                            Text(
                                                text = parseInlineMarkdown(rowCells.getOrElse(c) { "" }, primaryColor, codeBg),
                                                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                                                color = textColor,
                                                textAlign = align,
                                                modifier = Modifier.fillMaxWidth(),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                is MdBlock.Quote -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .height(20.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(primaryColor.copy(alpha = 0.55f)),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = parseInlineMarkdown(block.text, primaryColor, codeBg),
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontStyle = FontStyle.Italic,
                                lineHeight = 21.sp,
                            ),
                            color = mutedColor,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                MdBlock.Divider -> {
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 4.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                    )
                }
            }
        }
    }
}

private fun splitTableRow(line: String): List<String> {
    var trimmed = line.trim()
    if (trimmed.startsWith("|")) trimmed = trimmed.substring(1)
    if (trimmed.endsWith("|") && !trimmed.endsWith("\\|")) {
        trimmed = trimmed.dropLast(1)
    }
    val cells = mutableListOf<String>()
    val buf = StringBuilder()
    var escaped = false
    for (ch in trimmed) {
        when {
            escaped -> {
                buf.append(ch)
                escaped = false
            }
            ch == '\\' -> escaped = true
            ch == '|' -> {
                cells.add(buf.toString().trim())
                buf.clear()
            }
            else -> buf.append(ch)
        }
    }
    cells.add(buf.toString().trim())
    return cells
}

private fun parseTableSeparator(line: String): List<MdTableAlign>? {
    val trimmed = line.trim()
    if (!trimmed.contains('|') && !trimmed.contains('-')) return null
    val cells = splitTableRow(trimmed)
    if (cells.isEmpty()) return null
    val aligns = mutableListOf<MdTableAlign>()
    val sepCellRegex = Regex("^:?-{2,}:?$")
    for (c in cells) {
        if (!sepCellRegex.matches(c)) return null
        aligns.add(
            when {
                c.startsWith(":") && c.endsWith(":") -> MdTableAlign.CENTER
                c.endsWith(":") -> MdTableAlign.END
                else -> MdTableAlign.START
            }
        )
    }
    return aligns
}

internal fun parseMarkdownBlocks(raw: String): List<MdBlock> {
    val lines = raw.replace("\r\n", "\n").split("\n")
    val out = mutableListOf<MdBlock>()
    val paragraphBuffer = mutableListOf<String>()

    fun flushParagraph() {
        if (paragraphBuffer.isNotEmpty()) {
            out.add(MdBlock.Paragraph(paragraphBuffer.joinToString("\n")))
            paragraphBuffer.clear()
        }
    }

    var i = 0
    val headingRegex = Regex("^(#{1,6})\\s+(.*)$")
    val checkRegex = Regex("^(\\s*)[-*+]\\s+\\[([ xX])]\\s+(.*)$")
    val bulletRegex = Regex("^(\\s*)[-*+]\\s+(.*)$")
    val numberRegex = Regex("^(\\s*)(\\d+[.)])\\s+(.*)$")
    val dividerRegex = Regex("^(\\s*[-*_]{3,}\\s*)$")

    while (i < lines.size) {
        val line = lines[i]
        val trimmed = line.trim()

        if (trimmed.startsWith("```")) {
            flushParagraph()
            val lang = trimmed.removePrefix("```").trim()
            val codeLines = mutableListOf<String>()
            i++
            while (i < lines.size && !lines[i].trim().startsWith("```")) {
                codeLines.add(lines[i])
                i++
            }
            out.add(MdBlock.CodeBlock(lang, codeLines.joinToString("\n")))
            i++
            continue
        }

        if (trimmed.isEmpty()) {
            flushParagraph()
            i++
            continue
        }

        // GFM Table: header row containing '|' followed immediately by separator row
        if (trimmed.contains('|') && i + 1 < lines.size) {
            val aligns = parseTableSeparator(lines[i + 1])
            if (aligns != null) {
                val headers = splitTableRow(trimmed)
                if (headers.size == aligns.size || headers.isNotEmpty()) {
                    flushParagraph()
                    val colCount = maxOf(headers.size, aligns.size)
                    val normHeaders = List(colCount) { idx -> headers.getOrElse(idx) { "" } }
                    val normAligns = List(colCount) { idx -> aligns.getOrElse(idx) { MdTableAlign.START } }
                    val rows = mutableListOf<List<String>>()
                    i += 2
                    while (i < lines.size) {
                        val rowLine = lines[i].trim()
                        if (rowLine.isEmpty() || !rowLine.contains('|')) break
                        val cells = splitTableRow(rowLine)
                        rows.add(List(colCount) { idx -> cells.getOrElse(idx) { "" } })
                        i++
                    }
                    out.add(MdBlock.Table(normHeaders, normAligns, rows))
                    continue
                }
            }
        }

        if (dividerRegex.matches(line)) {
            flushParagraph()
            out.add(MdBlock.Divider)
            i++
            continue
        }

        val headingMatch = headingRegex.matchEntire(trimmed)
        if (headingMatch != null) {
            flushParagraph()
            out.add(MdBlock.Heading(headingMatch.groupValues[1].length, headingMatch.groupValues[2]))
            i++
            continue
        }

        if (trimmed.startsWith("> ")) {
            flushParagraph()
            out.add(MdBlock.Quote(trimmed.removePrefix("> ").trim()))
            i++
            continue
        }

        val checkMatch = checkRegex.matchEntire(line)
        if (checkMatch != null) {
            flushParagraph()
            val indent = (checkMatch.groupValues[1].length / 2).coerceAtMost(4)
            val checked = checkMatch.groupValues[2].equals("x", ignoreCase = true)
            out.add(MdBlock.CheckItem(indent, checked, checkMatch.groupValues[3]))
            i++
            continue
        }

        val bulletMatch = bulletRegex.matchEntire(line)
        if (bulletMatch != null) {
            flushParagraph()
            val indent = (bulletMatch.groupValues[1].length / 2).coerceAtMost(4)
            out.add(MdBlock.BulletItem(indent, bulletMatch.groupValues[2]))
            i++
            continue
        }

        val numberMatch = numberRegex.matchEntire(line)
        if (numberMatch != null) {
            flushParagraph()
            val indent = (numberMatch.groupValues[1].length / 2).coerceAtMost(4)
            out.add(MdBlock.NumberedItem(numberMatch.groupValues[2], indent, numberMatch.groupValues[3]))
            i++
            continue
        }

        paragraphBuffer.add(line)
        i++
    }
    flushParagraph()
    return out
}

private fun parseInlineMarkdown(
    text: String,
    accentColor: Color,
    codeBg: Color,
): AnnotatedString = buildAnnotatedString {
    var i = 0
    while (i < text.length) {
        when {
            text.startsWith("**", i) -> {
                val end = text.indexOf("**", i + 2)
                if (end > i + 2) {
                    pushStyle(SpanStyle(fontWeight = FontWeight.SemiBold))
                    append(text.substring(i + 2, end))
                    pop()
                    i = end + 2
                } else {
                    append("**")
                    i += 2
                }
            }
            text.startsWith("~~", i) -> {
                val end = text.indexOf("~~", i + 2)
                if (end > i + 2) {
                    pushStyle(SpanStyle(textDecoration = TextDecoration.LineThrough))
                    append(text.substring(i + 2, end))
                    pop()
                    i = end + 2
                } else {
                    append("~~")
                    i += 2
                }
            }
            text[i] == '`' -> {
                val end = text.indexOf('`', i + 1)
                if (end > i + 1) {
                    pushStyle(
                        SpanStyle(
                            fontFamily = FontFamily.Monospace,
                            background = codeBg,
                            color = accentColor,
                        ),
                    )
                    append(" ${text.substring(i + 1, end)} ")
                    pop()
                    i = end + 1
                } else {
                    append('`')
                    i++
                }
            }
            text[i] == '*' && (i + 1 < text.length && text[i + 1] != ' ') -> {
                val end = text.indexOf('*', i + 1)
                if (end > i + 1) {
                    pushStyle(SpanStyle(fontStyle = FontStyle.Italic))
                    append(text.substring(i + 1, end))
                    pop()
                    i = end + 1
                } else {
                    append('*')
                    i++
                }
            }
            else -> {
                append(text[i])
                i++
            }
        }
    }
}
