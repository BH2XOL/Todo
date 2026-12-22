package com.bh2xol.todo.feature.todo

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bh2xol.todo.core.model.TaskStatus
import com.bh2xol.todo.core.model.TodoItem
import com.bh2xol.todo.feature.rail.MoveFolderArrowIcon
import com.bh2xol.todo.feature.rail.PriorityFlagIcon
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

/**
 * Idea / Task Card implementing Scheme A gestures:
 * - Swipe Left: reveals 3 action buttons (Move with folder-arrow icon, Delete, Set Date)
 * - Swipe Right: green complete action
 */
@Composable
fun SwipeableIdeaCard(
    item: TodoItem,
    childCount: Int,
    selected: Boolean,
    dimCompleted: Boolean,
    onClick: () -> Unit,
    onCompleteGreen: () -> Unit,
    onRequestMove: () -> Unit,
    onRequestDelete: () -> Unit,
    onRequestDate: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val maxLeftRevealPx = with(density) { 156.dp.toPx() }
    val rightCompleteTriggerPx = with(density) { 88.dp.toPx() }
    var offsetX by remember(item.id) { mutableFloatStateOf(0f) }

    val cardAlpha = if (dimCompleted && item.status.isDoneOrAbandoned) 0.5f else 1f
    val borderColor = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium),
    ) {
        // Right-swipe green completion background
        if (offsetX > 0f) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(Color(0xFF1E8E3E))
                    .padding(horizontal = 20.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Check, contentDescription = "完成", tint = Color.White)
                    Text("绿色完成", color = Color.White, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        // Left-swipe 3 buttons: Move (folder+arrow), Delete, Set Date
        if (offsetX < 0f) {
            Row(
                modifier = Modifier
                    .matchParentSize()
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .padding(end = 8.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = {
                    offsetX = 0f
                    onRequestMove()
                }) {
                    MoveFolderArrowIcon(tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                }
                IconButton(onClick = {
                    offsetX = 0f
                    onRequestDate()
                }) {
                    Icon(Icons.Default.DateRange, contentDescription = "设置日期", tint = MaterialTheme.colorScheme.tertiary)
                }
                IconButton(onClick = {
                    offsetX = 0f
                    onRequestDelete()
                }) {
                    Icon(Icons.Default.Delete, contentDescription = "删除", tint = MaterialTheme.colorScheme.error)
                }
            }
        }

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(offsetX.roundToInt(), 0) }
                .alpha(cardAlpha)
                .pointerInput(item.id) {
                    detectHorizontalDragGestures(
                        onHorizontalDrag = { _, dragAmount ->
                            offsetX = (offsetX + dragAmount).coerceIn(-maxLeftRevealPx, rightCompleteTriggerPx * 1.2f)
                        },
                        onDragEnd = {
                            when {
                                offsetX >= rightCompleteTriggerPx -> {
                                    offsetX = 0f
                                    onCompleteGreen()
                                }
                                offsetX <= -maxLeftRevealPx * 0.45f -> {
                                    offsetX = -maxLeftRevealPx
                                }
                                else -> offsetX = 0f
                            }
                        },
                    )
                }
                .clickable {
                    if (offsetX != 0f) offsetX = 0f else onClick()
                },
            colors = CardDefaults.cardColors(
                containerColor = if (selected) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
                } else {
                    MaterialTheme.colorScheme.surfaceContainerLow
                },
            ),
            border = if (selected) androidx.compose.foundation.BorderStroke(1.5.dp, borderColor) else null,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(
                    checked = item.status.isDoneOrAbandoned,
                    onCheckedChange = { onCompleteGreen() },
                )
                Spacer(Modifier.width(6.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color(item.colorHex)),
                        )
                        Text(
                            text = item.title,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            fontWeight = FontWeight.Medium,
                            textDecoration = if (item.status.isDoneOrAbandoned) TextDecoration.LineThrough else null,
                        )
                        if (item.isPinned) {
                            BadgePill("顶置", MaterialTheme.colorScheme.primary.copy(alpha = 0.14f), MaterialTheme.colorScheme.primary)
                        }
                        if (item.status == TaskStatus.ABANDONED) {
                            BadgePill("已放弃", MaterialTheme.colorScheme.errorContainer, MaterialTheme.colorScheme.onErrorContainer)
                        }
                    }
                    val meta = buildMetaLine(item, childCount)
                    if (meta.isNotBlank()) {
                        Spacer(Modifier.height(3.dp))
                        Text(meta, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                    }
                }
                PriorityFlagIcon(priority = item.priority, size = 18.dp)
            }
        }
    }
}

@Composable
private fun BadgePill(text: String, bg: Color, fg: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .padding(horizontal = 6.dp, vertical = 1.dp),
    ) {
        Text(text, fontSize = 10.sp, color = fg, fontWeight = FontWeight.Medium)
    }
}

private fun buildMetaLine(item: TodoItem, childCount: Int): String {
    val fmt = DateTimeFormatter.ofPattern("MM-dd HH:mm").withZone(ZoneId.systemDefault())
    val parts = mutableListOf<String>()
    if (item.startAtMillis != null && item.endAtMillis != null) {
        parts.add("${fmt.format(Instant.ofEpochMilli(item.startAtMillis))} ~ ${fmt.format(Instant.ofEpochMilli(item.endAtMillis))}")
    } else if (item.startAtMillis != null) {
        parts.add(fmt.format(Instant.ofEpochMilli(item.startAtMillis)))
    }
    if (childCount > 0) parts.add("子项 $childCount")
    if (item.tags.isNotEmpty()) parts.add(item.tags.joinToString(" ") { "#$it" })
    return parts.joinToString(" · ")
}
