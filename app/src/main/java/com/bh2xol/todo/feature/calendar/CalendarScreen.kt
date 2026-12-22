package com.bh2xol.todo.feature.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bh2xol.todo.core.i18n.tr
import com.bh2xol.todo.core.model.TodoItem
import com.bh2xol.todo.core.ui.AppSpacing
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth

/**
 * Three-granularity Calendar View: Year / Month / Week.
 */
@Composable
fun CalendarScreen(
    allItems: List<TodoItem>,
    firstDayOfWeek: DayOfWeek = DayOfWeek.MONDAY,
    isCompactPhone: Boolean = false,
    onOpenItem: (TodoItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    var mode by remember { mutableStateOf(CalendarMode.MONTH) }
    var currentYear by remember { mutableIntStateOf(LocalDate.now().year) }
    var currentMonth by remember { mutableStateOf(YearMonth.now()) }
    var currentWeekStart by remember {
        mutableStateOf(CalendarProjection.startOfWeek(LocalDate.now(), firstDayOfWeek))
    }

    LaunchedEffect(firstDayOfWeek) {
        currentWeekStart = CalendarProjection.startOfWeek(currentWeekStart, firstDayOfWeek)
    }

    val pagePadding = if (isCompactPhone) AppSpacing.pagePadPhone else AppSpacing.pagePadPad

    val title = when (mode) {
        CalendarMode.YEAR -> "$currentYear 年"
        CalendarMode.MONTH -> "${currentMonth.year} 年 ${currentMonth.monthValue} 月"
        CalendarMode.WEEK -> {
            val end = currentWeekStart.plusDays(6)
            "${currentWeekStart.monthValue}/${currentWeekStart.dayOfMonth} – ${end.monthValue}/${end.dayOfMonth}"
        }
    }

    val onPrev: () -> Unit = {
        when (mode) {
            CalendarMode.YEAR -> currentYear -= 1
            CalendarMode.MONTH -> currentMonth = currentMonth.minusMonths(1)
            CalendarMode.WEEK -> currentWeekStart = currentWeekStart.minusWeeks(1)
        }
    }

    val onNext: () -> Unit = {
        when (mode) {
            CalendarMode.YEAR -> currentYear += 1
            CalendarMode.MONTH -> currentMonth = currentMonth.plusMonths(1)
            CalendarMode.WEEK -> currentWeekStart = currentWeekStart.plusWeeks(1)
        }
    }

    val onToday: () -> Unit = {
        val today = LocalDate.now()
        currentYear = today.year
        currentMonth = YearMonth.from(today)
        currentWeekStart = CalendarProjection.startOfWeek(today, firstDayOfWeek)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(pagePadding),
        verticalArrangement = Arrangement.spacedBy(AppSpacing.md),
    ) {
        CalendarTopBar(
            title = title,
            mode = mode,
            isCompactPhone = isCompactPhone,
            onPrev = onPrev,
            onNext = onNext,
            onToday = onToday,
            onSelectMode = { mode = it },
        )

        when (mode) {
            CalendarMode.YEAR -> YearBusyView(
                year = currentYear,
                allItems = allItems,
                firstDayOfWeek = firstDayOfWeek,
                isCompactPhone = isCompactPhone,
                onSelectMonth = { ym ->
                    currentMonth = ym
                    mode = CalendarMode.MONTH
                },
                modifier = Modifier.weight(1f),
            )

            CalendarMode.MONTH -> MonthParentBarsView(
                month = currentMonth,
                allItems = allItems,
                firstDayOfWeek = firstDayOfWeek,
                onOpenItem = onOpenItem,
                modifier = Modifier.weight(1f),
            )

            CalendarMode.WEEK -> WeekChildTimetableView(
                weekStart = currentWeekStart,
                allItems = allItems,
                isCompactPhone = isCompactPhone,
                onOpenItem = onOpenItem,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun CalendarTopBar(
    title: String,
    mode: CalendarMode,
    isCompactPhone: Boolean,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onToday: () -> Unit,
    onSelectMode: (CalendarMode) -> Unit,
) {
    val todayLabel = tr("calendar.today", "今天")
    val modes = listOf(
        CalendarMode.YEAR to tr("calendar.year", "年"),
        CalendarMode.MONTH to tr("calendar.month", "月"),
        CalendarMode.WEEK to tr("calendar.week", "周"),
    )

    if (isCompactPhone) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.sm),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    IconButton(onClick = onPrev, modifier = Modifier.size(36.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.ChevronLeft,
                            contentDescription = "Previous",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    IconButton(onClick = onNext, modifier = Modifier.size(36.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = "Next",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                TextButton(onClick = onToday) {
                    Text(
                        text = todayLabel,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }

            CalendarModeSelector(
                mode = mode,
                modes = modes,
                onSelectMode = onSelectMode,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.xs),
            ) {
                IconButton(onClick = onPrev, modifier = Modifier.size(36.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.ChevronLeft,
                        contentDescription = "Previous",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                IconButton(onClick = onNext, modifier = Modifier.size(36.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = "Next",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.width(AppSpacing.xs))
                TextButton(onClick = onToday) {
                    Text(
                        text = todayLabel,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }

            CalendarModeSelector(
                mode = mode,
                modes = modes,
                onSelectMode = onSelectMode,
            )
        }
    }
}

@Composable
private fun CalendarModeSelector(
    mode: CalendarMode,
    modes: List<Pair<CalendarMode, String>>,
    onSelectMode: (CalendarMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
    SingleChoiceSegmentedButtonRow(modifier = modifier) {
        modes.forEachIndexed { idx, (m, label) ->
            SegmentedButton(
                selected = mode == m,
                onClick = { onSelectMode(m) },
                shape = SegmentedButtonDefaults.itemShape(idx, modes.size),
                icon = {},
                colors = SegmentedButtonDefaults.colors(
                    activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    inactiveContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    inactiveContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    activeBorderColor = borderColor,
                    inactiveBorderColor = borderColor,
                ),
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun YearBusyView(
    year: Int,
    allItems: List<TodoItem>,
    firstDayOfWeek: DayOfWeek,
    isCompactPhone: Boolean,
    onSelectMonth: (YearMonth) -> Unit,
    modifier: Modifier = Modifier,
) {
    val busyDates = remember(year, allItems) { CalendarProjection.busyDatesForYear(year, allItems) }
    val today = remember { LocalDate.now() }
    val currentYm = remember(today) { YearMonth.from(today) }

    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(AppSpacing.md),
    ) {
        Surface(
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
            shape = RoundedCornerShape(10.dp),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = AppSpacing.md, vertical = AppSpacing.sm),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                )
                Text(
                    text = "$year 年 · 共 ${busyDates.size} 天有安排",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }

        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = if (isCompactPhone) 156.dp else 196.dp),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.md),
            horizontalArrangement = Arrangement.spacedBy(AppSpacing.md),
            modifier = Modifier.weight(1f),
        ) {
            items(12) { idx ->
                val ym = YearMonth.of(year, idx + 1)
                val isCurrentMonth = ym == currentYm
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.medium)
                        .border(
                            width = 0.5.dp,
                            color = if (isCurrentMonth) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                            } else {
                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                            },
                            shape = MaterialTheme.shapes.medium,
                        )
                        .clickable { onSelectMonth(ym) },
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                ) {
                    Column(
                        modifier = Modifier.padding(AppSpacing.md),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "${ym.monthValue} 月",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isCurrentMonth) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                        )
                        MiniYearMonthGrid(
                            ym = ym,
                            busyDates = busyDates,
                            today = today,
                            firstDayOfWeek = firstDayOfWeek,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniYearMonthGrid(
    ym: YearMonth,
    busyDates: Set<LocalDate>,
    today: LocalDate,
    firstDayOfWeek: DayOfWeek,
) {
    val first = ym.atDay(1)
    val shift = (first.dayOfWeek.value - firstDayOfWeek.value + 7) % 7
    val days = ym.lengthOfMonth()
    val rows = (shift + days + 6) / 7
    val busyColor = MaterialTheme.colorScheme.primary

    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(modifier = Modifier.fillMaxWidth()) {
            for (i in 0 until 7) {
                val dow = DayOfWeek.of(((firstDayOfWeek.value - 1 + i) % 7) + 1)
                Text(
                    text = shortDayLabel(dow),
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    fontSize = 9.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                )
            }
        }

        for (r in 0 until rows) {
            Row(modifier = Modifier.fillMaxWidth()) {
                for (c in 0 until 7) {
                    val d = r * 7 + c - shift + 1
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(20.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (d in 1..days) {
                            val date = ym.atDay(d)
                            val isBusy = date in busyDates
                            val isToday = date == today
                            Box(
                                modifier = Modifier
                                    .size(18.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            isBusy -> busyColor.copy(alpha = 0.85f)
                                            isToday -> busyColor.copy(alpha = 0.14f)
                                            else -> Color.Transparent
                                        }
                                    )
                                    .then(
                                        if (isToday && !isBusy) {
                                            Modifier.border(1.dp, busyColor.copy(alpha = 0.6f), CircleShape)
                                        } else {
                                            Modifier
                                        }
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = d.toString(),
                                    fontSize = 9.sp,
                                    fontWeight = if (isToday || isBusy) FontWeight.SemiBold else FontWeight.Normal,
                                    color = when {
                                        isBusy -> MaterialTheme.colorScheme.onPrimary
                                        isToday -> busyColor
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthParentBarsView(
    month: YearMonth,
    allItems: List<TodoItem>,
    firstDayOfWeek: DayOfWeek,
    onOpenItem: (TodoItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spans = remember(month, allItems) { CalendarProjection.parentSpansForMonth(month, allItems) }
    val today = remember { LocalDate.now() }
    val first = month.atDay(1)
    val shift = (first.dayOfWeek.value - firstDayOfWeek.value + 7) % 7
    val days = month.lengthOfMonth()
    val weekCount = (shift + days + 6) / 7
    val dividerColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)

    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(AppSpacing.xs),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 2.dp),
        ) {
            for (i in 0 until 7) {
                val dow = DayOfWeek.of(((firstDayOfWeek.value - 1 + i) % 7) + 1)
                Text(
                    text = dayLabel(dow),
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Surface(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .border(0.5.dp, dividerColor, MaterialTheme.shapes.medium),
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                for (w in 0 until weekCount) {
                    val weekCells = (0 until 7).map { col ->
                        val dayNum = w * 7 + col - shift + 1
                        if (dayNum in 1..days) month.atDay(dayNum) else null
                    }
                    val weekFirst = weekCells.firstOrNull { it != null }
                    val weekLast = weekCells.lastOrNull { it != null }
                    val weekSpans = if (weekFirst != null && weekLast != null) {
                        spans.filter { !it.endDate.isBefore(weekFirst) && !it.startDate.isAfter(weekLast) }
                    } else {
                        emptyList()
                    }
                    val hasOverflow = weekSpans.size > 4
                    val visibleSpans = if (hasOverflow) weekSpans.take(3) else weekSpans
                    val hiddenCount = weekSpans.size - visibleSpans.size

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                    ) {
                        // Subtle vertical column dividers
                        Row(modifier = Modifier.fillMaxSize()) {
                            for (col in 0 until 7) {
                                Spacer(modifier = Modifier.weight(1f).fillMaxHeight())
                                if (col < 6) {
                                    VerticalDivider(
                                        thickness = 0.5.dp,
                                        color = dividerColor.copy(alpha = 0.55f),
                                    )
                                }
                            }
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(vertical = 4.dp, horizontal = 2.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                weekCells.forEach { d ->
                                    val isToday = d == today
                                    Box(
                                        modifier = Modifier.weight(1f),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (d != null) {
                                            Box(
                                                modifier = Modifier
                                                    .size(22.dp)
                                                    .clip(CircleShape)
                                                    .background(
                                                        if (isToday) {
                                                            MaterialTheme.colorScheme.primary
                                                        } else {
                                                            Color.Transparent
                                                        }
                                                    ),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Text(
                                                    text = d.dayOfMonth.toString(),
                                                    fontSize = 11.sp,
                                                    fontWeight = if (isToday) FontWeight.SemiBold else FontWeight.Normal,
                                                    color = if (isToday) {
                                                        MaterialTheme.colorScheme.onPrimary
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurface
                                                    },
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            Spacer(Modifier.height(3.dp))

                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                visibleSpans.forEach { span ->
                                    val accent = Color(span.colorHex)
                                    Row(modifier = Modifier.fillMaxWidth()) {
                                        var col = 0
                                        while (col < 7) {
                                            val cellDate = weekCells[col]
                                            if (cellDate != null && !cellDate.isBefore(span.startDate) && !cellDate.isAfter(span.endDate)) {
                                                var runEnd = col
                                                while (runEnd + 1 < 7) {
                                                    val nextDate = weekCells[runEnd + 1]
                                                    if (nextDate != null && !nextDate.isBefore(span.startDate) && !nextDate.isAfter(span.endDate)) {
                                                        runEnd++
                                                    } else {
                                                        break
                                                    }
                                                }
                                                val spanCols = runEnd - col + 1
                                                val leftConnected = cellDate.isAfter(span.startDate)
                                                val rightConnected = weekCells[runEnd]!!.isBefore(span.endDate)
                                                val shape = RoundedCornerShape(
                                                    topStart = if (leftConnected) 0.dp else 6.dp,
                                                    bottomStart = if (leftConnected) 0.dp else 6.dp,
                                                    topEnd = if (rightConnected) 0.dp else 6.dp,
                                                    bottomEnd = if (rightConnected) 0.dp else 6.dp,
                                                )
                                                Box(
                                                    modifier = Modifier
                                                        .weight(spanCols.toFloat())
                                                        .height(19.dp)
                                                        .padding(
                                                            start = if (leftConnected) 0.dp else 2.dp,
                                                            end = if (rightConnected) 0.dp else 2.dp,
                                                        )
                                                        .clip(shape)
                                                        .background(accent.copy(alpha = 0.18f))
                                                        .border(0.75.dp, accent.copy(alpha = 0.45f), shape)
                                                        .clickable { onOpenItem(span.item) }
                                                        .padding(horizontal = 6.dp),
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    Text(
                                                        text = span.item.title,
                                                        color = MaterialTheme.colorScheme.onSurface,
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.Medium,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                }
                                                col = runEnd + 1
                                            } else {
                                                Spacer(modifier = Modifier.weight(1f).height(19.dp))
                                                col++
                                            }
                                        }
                                    }
                                }

                                if (hasOverflow) {
                                    Text(
                                        text = "+$hiddenCount 更多",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontSize = 10.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }

                    if (w < weekCount - 1) {
                        HorizontalDivider(thickness = 0.5.dp, color = dividerColor)
                    }
                }
            }
        }
    }
}

@Composable
private fun WeekChildTimetableView(
    weekStart: LocalDate,
    allItems: List<TodoItem>,
    isCompactPhone: Boolean,
    onOpenItem: (TodoItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val blocks = remember(weekStart, allItems) { CalendarProjection.childBlocksForWeek(weekStart, allItems) }
    val days = remember(weekStart) { (0 until 7).map { weekStart.plusDays(it.toLong()) } }
    val today = remember { LocalDate.now() }
    val nowMinutes = remember {
        val now = LocalTime.now()
        now.hour * 60 + now.minute
    }
    val hourHeight = if (isCompactPhone) 48.dp else 54.dp
    val timeAxisWidth = if (isCompactPhone) 42.dp else 50.dp
    val scrollState = rememberScrollState()
    val density = LocalDensity.current
    val dividerColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)

    // Scroll initially to 08:00 so daytime hours are visible immediately
    LaunchedEffect(Unit) {
        val targetPx = with(density) { (hourHeight * 8).roundToPx() }
        scrollState.scrollTo(targetPx)
    }

    Surface(
        modifier = modifier
            .fillMaxSize()
            .border(0.5.dp, dividerColor, MaterialTheme.shapes.medium),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // 7-day table header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = AppSpacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Spacer(modifier = Modifier.width(timeAxisWidth))
                days.forEach { d ->
                    val isToday = d == today
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = dayLabel(d.dayOfWeek),
                            fontSize = 11.sp,
                            color = if (isToday) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isToday) MaterialTheme.colorScheme.primary else Color.Transparent
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = d.dayOfMonth.toString(),
                                fontSize = 12.sp,
                                fontWeight = if (isToday) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (isToday) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                            )
                        }
                    }
                }
            }

            HorizontalDivider(thickness = 0.5.dp, color = dividerColor)

            // 24h vertical timetable
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(scrollState),
            ) {
                // Left time axis
                Column(modifier = Modifier.width(timeAxisWidth)) {
                    for (h in 0 until 24) {
                        Box(
                            modifier = Modifier
                                .height(hourHeight)
                                .fillMaxWidth()
                                .padding(top = 2.dp, end = 6.dp),
                            contentAlignment = Alignment.TopEnd,
                        ) {
                            Text(
                                text = "%02d:00".format(h),
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                            )
                        }
                    }
                }

                // 7 day columns
                days.forEachIndexed { idx, day ->
                    val dayBlocks = blocks.filter { it.date == day }
                    val isToday = day == today

                    if (idx > 0) {
                        VerticalDivider(
                            modifier = Modifier.height(hourHeight * 24),
                            thickness = 0.5.dp,
                            color = dividerColor.copy(alpha = 0.6f),
                        )
                    }

                    BoxWithConstraints(
                        modifier = Modifier
                            .weight(1f)
                            .height(hourHeight * 24)
                            .background(
                                if (isToday) {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.03f)
                                } else {
                                    Color.Transparent
                                }
                            ),
                    ) {
                        // Subtle hour grid lines
                        Column(modifier = Modifier.fillMaxSize()) {
                            for (h in 0 until 24) {
                                Box(
                                    modifier = Modifier
                                        .height(hourHeight)
                                        .fillMaxWidth(),
                                ) {
                                    if (h > 0) {
                                        HorizontalDivider(
                                            thickness = 0.5.dp,
                                            color = dividerColor.copy(alpha = 0.45f),
                                        )
                                    }
                                }
                            }
                        }

                        // Render overlapping child task blocks side-by-side in lanes
                        dayBlocks.forEach { block ->
                            val colCount = block.columnCount.coerceAtLeast(1)
                            val colIndex = block.columnIndex.coerceIn(0, colCount - 1)
                            val colWidth = maxWidth / colCount
                            val xOffset = colWidth * colIndex
                            val topDp = hourHeight * (block.startMinuteOfDay / 60f)
                            val heightDp = (hourHeight * ((block.endMinuteOfDay - block.startMinuteOfDay) / 60f))
                                .coerceAtLeast(22.dp)

                            val shape = RoundedCornerShape(
                                topStart = if (block.continuesFromPrevDay) 0.dp else 6.dp,
                                bottomStart = if (block.continuesFromPrevDay) 0.dp else 6.dp,
                                topEnd = if (block.continuesToNextDay) 0.dp else 6.dp,
                                bottomEnd = if (block.continuesToNextDay) 0.dp else 6.dp,
                            )
                            val hPadStart = if (block.continuesFromPrevDay && colIndex == 0) 0.dp else 1.5.dp
                            val hPadEnd = if (block.continuesToNextDay && colIndex == colCount - 1) 0.dp else 1.5.dp
                            val accent = Color(block.colorHex)

                            Box(
                                modifier = Modifier
                                    .offset(x = xOffset, y = topDp)
                                    .width(colWidth)
                                    .height(heightDp)
                                    .padding(start = hPadStart, end = hPadEnd, top = 1.dp, bottom = 1.dp)
                                    .clip(shape)
                                    .background(accent.copy(alpha = 0.16f))
                                    .border(0.9.dp, accent.copy(alpha = 0.5f), shape)
                                    .clickable { onOpenItem(block.childItem) }
                                    .padding(horizontal = 4.dp, vertical = 2.dp),
                            ) {
                                Text(
                                    text = block.childItem.title,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontSize = 10.sp,
                                    lineHeight = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        // Subtle current-time indicator on today's column
                        if (isToday) {
                            val nowTop = hourHeight * (nowMinutes / 60f)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .offset(y = (nowTop - 3.dp).coerceAtLeast(0.dp)),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary),
                                )
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(1.5.dp)
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.8f)),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun dayLabel(dow: DayOfWeek): String = when (dow) {
    DayOfWeek.MONDAY -> "周一"
    DayOfWeek.TUESDAY -> "周二"
    DayOfWeek.WEDNESDAY -> "周三"
    DayOfWeek.THURSDAY -> "周四"
    DayOfWeek.FRIDAY -> "周五"
    DayOfWeek.SATURDAY -> "周六"
    DayOfWeek.SUNDAY -> "周日"
}

private fun shortDayLabel(dow: DayOfWeek): String = when (dow) {
    DayOfWeek.MONDAY -> "一"
    DayOfWeek.TUESDAY -> "二"
    DayOfWeek.WEDNESDAY -> "三"
    DayOfWeek.THURSDAY -> "四"
    DayOfWeek.FRIDAY -> "五"
    DayOfWeek.SATURDAY -> "六"
    DayOfWeek.SUNDAY -> "日"
}
