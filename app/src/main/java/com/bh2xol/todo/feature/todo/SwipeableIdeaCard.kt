package com.bh2xol.todo.feature.todo

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.bh2xol.todo.core.i18n.LocalI18n
import com.bh2xol.todo.core.i18n.tr
import com.bh2xol.todo.core.model.TaskStatus
import com.bh2xol.todo.core.model.TodoItem
import com.bh2xol.todo.core.theme.LocalTodoThemePack
import com.bh2xol.todo.core.theme.accessibleAccentColor
import com.bh2xol.todo.core.ui.AppSoftBadge
import com.bh2xol.todo.core.ui.AppSpacing
import com.bh2xol.todo.core.ui.AppTimeFormatter
import com.bh2xol.todo.core.ui.LocalIsCompactPhone
import com.bh2xol.todo.core.ui.cardSurfaceColor
import com.bh2xol.todo.feature.rail.MoveFolderArrowIcon
import com.bh2xol.todo.feature.rail.PriorityFlagIcon
import kotlin.math.roundToInt

/**
 * Fresh, airy swipeable task card inspired by Things 3 & TickTick:
 * - Swipe Right: complete task with smooth spring snap-back
 * - Swipe Left: reveal Move, Date, Delete actions
 */
@Composable
fun SwipeableIdeaCard(
    item: TodoItem,
    childCount: Int,
    completedChildCount: Int = 0,
    selected: Boolean,
    dimCompleted: Boolean,
    use24Hour: Boolean = true,
    onClick: () -> Unit,
    onCompleteGreen: () -> Unit,
    onRequestMove: () -> Unit,
    onRequestDelete: () -> Unit,
    onRequestDate: () -> Unit,
    modifier: Modifier = Modifier,
    parentBadgeLabel: String? = null,
    accentColorHexOverride: Long? = null,
) {
    val density = LocalDensity.current
    val maxLeftRevealPx = with(density) { 156.dp.toPx() }
    val rightCompleteTriggerPx = with(density) { 88.dp.toPx() }

    var offsetX by remember(item.id) { mutableFloatStateOf(0f) }
    var isDragging by remember(item.id) { mutableStateOf(false) }
    val animatedOffsetX by animateFloatAsState(
        targetValue = offsetX,
        animationSpec = if (isDragging) {
            snap()
        } else {
            spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMedium,
            )
        },
        label = "swipeCardOffset",
    )

    val isCompactPhone = LocalIsCompactPhone.current
    val cardOpacity = LocalTodoThemePack.current.tokens.cardOpacity.coerceIn(0.4f, 1f)
    val isDone = item.status.isDoneOrAbandoned
    val isEnglish = LocalI18n.current.pack?.locale?.startsWith("en", ignoreCase = true) == true
    val cardAlpha = if (dimCompleted && isDone) 0.55f else 1f
    val completeGreen = Color(0xFF16A34A)
    val itemAccent = accessibleAccentColor(accentColorHexOverride ?: item.colorHex)
    val completeLabel = tr("action.complete", "完成")
    val uncompleteLabel = if (item.status == TaskStatus.ABANDONED) {
        tr("action.restart", "恢复待办")
    } else {
        tr("todo.uncomplete", if (isEnglish) "Undo complete" else "取消完成")
    }
    val swipeRevealBg = if (isDone) MaterialTheme.colorScheme.secondary else completeGreen
    val swipeRevealFg = if (isDone) MaterialTheme.colorScheme.onSecondary else Color.White
    val swipeRevealIcon = if (isDone) Icons.AutoMirrored.Filled.Undo else Icons.Default.Check
    val swipeRevealLabel = if (isDone) uncompleteLabel else completeLabel
    val pinLabel = tr("action.pin", "置顶")
    val abandonedLabel = tr("todo.abandoned", "已放弃")
    val setDateLabel = tr("action.set_date", "日期")
    val deleteLabel = tr("action.delete", "删除")

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium),
    ) {
        // Right-swipe completion / undo-completion background
        if (animatedOffsetX > 0.5f) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(swipeRevealBg)
                    .padding(horizontal = AppSpacing.lg),
                contentAlignment = Alignment.CenterStart,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                ) {
                    Icon(
                        imageVector = swipeRevealIcon,
                        contentDescription = swipeRevealLabel,
                        tint = swipeRevealFg,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = swipeRevealLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = swipeRevealFg,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }

        // Left-swipe action tray: Move, Date, Delete
        if (animatedOffsetX < -0.5f) {
            Row(
                modifier = Modifier
                    .matchParentSize()
                    .background(cardSurfaceColor(baseColor = MaterialTheme.colorScheme.surfaceContainer))
                    .padding(end = AppSpacing.sm),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = {
                        offsetX = 0f
                        onRequestMove()
                    },
                ) {
                    MoveFolderArrowIcon(
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                }
                IconButton(
                    onClick = {
                        offsetX = 0f
                        onRequestDate()
                    },
                ) {
                    Icon(
                        imageVector = Icons.Default.DateRange,
                        contentDescription = setDateLabel,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
                IconButton(
                    onClick = {
                        offsetX = 0f
                        onRequestDelete()
                    },
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = deleteLabel,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }

        val containerColor = if (selected) {
            MaterialTheme.colorScheme.primary.copy(alpha = (0.10f * cardOpacity).coerceAtLeast(0.06f))
        } else {
            cardSurfaceColor()
        }

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(animatedOffsetX.roundToInt(), 0) }
                .alpha(cardAlpha)
                .pointerInput(item.id) {
                    detectHorizontalDragGestures(
                        onDragStart = { isDragging = true },
                        onHorizontalDrag = { _, dragAmount ->
                            offsetX = (offsetX + dragAmount).coerceIn(-maxLeftRevealPx, rightCompleteTriggerPx * 1.25f)
                        },
                        onDragCancel = {
                            isDragging = false
                            offsetX = 0f
                        },
                        onDragEnd = {
                            isDragging = false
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
            shape = MaterialTheme.shapes.medium,
            color = containerColor,
            border = if (selected) BorderStroke(1.25.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)) else null,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        horizontal = if (isCompactPhone) AppSpacing.md else AppSpacing.lg,
                        vertical = if (isCompactPhone) 11.dp else 13.dp,
                    ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CircularTaskCheck(
                    checked = item.status.isDoneOrAbandoned,
                    accentColor = itemAccent,
                    completedColor = completeGreen,
                    onClick = onCompleteGreen,
                )

                Spacer(Modifier.width(if (isCompactPhone) AppSpacing.sm else AppSpacing.md))

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                    ) {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                            color = if (item.status.isDoneOrAbandoned) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            textDecoration = if (item.status.isDoneOrAbandoned) TextDecoration.LineThrough else null,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (!parentBadgeLabel.isNullOrBlank()) {
                            AppSoftBadge(
                                text = parentBadgeLabel,
                                containerColor = itemAccent.copy(alpha = 0.12f),
                                contentColor = itemAccent,
                            )
                        }
                        if (item.isPinned) {
                            AppSoftBadge(
                                text = pinLabel,
                                containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                                contentColor = MaterialTheme.colorScheme.primary,
                            )
                        }
                        if (item.status == TaskStatus.ABANDONED) {
                            AppSoftBadge(
                                text = abandonedLabel,
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                            )
                        }
                    }

                    val meta = remember(item.startAtMillis, item.endAtMillis, childCount, completedChildCount, item.tags, use24Hour) {
                        buildMetaLine(
                            item = item,
                            childCount = childCount,
                            completedChildCount = completedChildCount,
                            use24Hour = use24Hour,
                        )
                    }
                    if (meta.isNotBlank()) {
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Spacer(Modifier.width(AppSpacing.sm))
                PriorityFlagIcon(priority = item.priority, size = 18.dp)
            }
        }
    }
}

@Composable
fun CircularTaskCheck(
    checked: Boolean,
    accentColor: Color,
    completedColor: Color = Color(0xFF16A34A),
    onClick: () -> Unit,
    circleSize: Dp = 22.dp,
    touchTargetSize: Dp = circleSize,
) {
    Box(
        modifier = Modifier
            .size(touchTargetSize)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(circleSize)
                .clip(CircleShape)
                .background(if (checked) completedColor else Color.Transparent)
                .border(
                    width = 1.75.dp,
                    color = if (checked) completedColor else accentColor.copy(alpha = 0.72f),
                    shape = CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (checked) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(circleSize * 0.64f),
                )
            }
        }
    }
}

private fun buildMetaLine(
    item: TodoItem,
    childCount: Int,
    completedChildCount: Int,
    use24Hour: Boolean,
): String {
    val parts = mutableListOf<String>()
    if (item.startAtMillis != null && item.endAtMillis != null) {
        parts.add(
            "${AppTimeFormatter.formatDateTime(item.startAtMillis, use24Hour)} ~ " +
                AppTimeFormatter.formatDateTime(item.endAtMillis, use24Hour),
        )
    } else if (item.startAtMillis != null) {
        parts.add(AppTimeFormatter.formatDateTime(item.startAtMillis, use24Hour))
    }
    if (childCount > 0) {
        parts.add("$completedChildCount/$childCount")
    }
    if (item.tags.isNotEmpty()) {
        parts.add(item.tags.joinToString(" ") { "#$it" })
    }
    return parts.joinToString(" · ")
}
