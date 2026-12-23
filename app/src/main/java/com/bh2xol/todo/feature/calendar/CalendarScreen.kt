package com.bh2xol.todo.feature.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.outlined.EventNote
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bh2xol.todo.core.i18n.tr
import com.bh2xol.todo.core.model.TaskStatus
import com.bh2xol.todo.core.model.TodoItem
import com.bh2xol.todo.core.theme.accessibleAccentColor
import com.bh2xol.todo.core.ui.AppDropdownMenu
import com.bh2xol.todo.core.ui.AppEmptyState
import com.bh2xol.todo.core.ui.AppSoftBadge
import com.bh2xol.todo.core.ui.AppSpacing
import com.bh2xol.todo.core.ui.LocalIsCompactPhone
import com.bh2xol.todo.core.ui.cardSurfaceColor
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId

/**
 * Three-granularity Calendar View: Year / Month / Week.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalendarScreen(
    allItems: List<TodoItem>,
    firstDayOfWeek: DayOfWeek = DayOfWeek.MONDAY,
    isCompactPhone: Boolean = false,
    onOpenItem: (TodoItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val compact = isCompactPhone || LocalIsCompactPhone.current
    var mode by remember { mutableStateOf(CalendarMode.MONTH) }
    var currentYear by remember { mutableIntStateOf(LocalDate.now().year) }
    var currentMonth by remember { mutableStateOf(YearMonth.now()) }
    var currentWeekStart by remember {
        mutableStateOf(CalendarProjection.startOfWeek(LocalDate.now(), firstDayOfWeek))
    }
    var selectedMonthDay by remember { mutableStateOf<LocalDate?>(null) }

    LaunchedEffect(firstDayOfWeek) {
        currentWeekStart = CalendarProjection.startOfWeek(currentWeekStart, firstDayOfWeek)
    }

    val pagePadding = if (compact) AppSpacing.pagePadPhone else AppSpacing.pagePadPad

    val title = when (mode) {
        CalendarMode.YEAR -> "$currentYear 年"
        CalendarMode.MONTH -> "${currentMonth.year} 年 ${currentMonth.monthValue} 月"
        CalendarMode.WEEK -> {
            val end = currentWeekStart.plusDays(6)
            "${currentWeekStart.monthValue}/${currentWeekStart.dayOfMonth} – ${end.monthValue}/${end.dayOfMonth}"
        }
    }

    val onPrev: () -> Unit = {
        selectedMonthDay = null
        when (mode) {
            CalendarMode.YEAR -> currentYear -= 1
            CalendarMode.MONTH -> currentMonth = currentMonth.minusMonths(1)
            CalendarMode.WEEK -> currentWeekStart = currentWeekStart.minusWeeks(1)
        }
    }

    val onNext: () -> Unit = {
        selectedMonthDay = null
        when (mode) {
            CalendarMode.YEAR -> currentYear += 1
            CalendarMode.MONTH -> currentMonth = currentMonth.plusMonths(1)
            CalendarMode.WEEK -> currentWeekStart = currentWeekStart.plusWeeks(1)
        }
    }

    val onToday: () -> Unit = {
        selectedMonthDay = null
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
            isCompactPhone = compact,
            onPrev = onPrev,
            onNext = onNext,
            onToday = onToday,
            onSelectMode = {
                selectedMonthDay = null
                mode = it
            },
        )

        when (mode) {
            CalendarMode.YEAR -> YearBusyView(
                year = currentYear,
                allItems = allItems,
                firstDayOfWeek = firstDayOfWeek,
                isCompactPhone = compact,
                onSelectMonth = { ym ->
                    currentMonth = ym
                    selectedMonthDay = null
                    mode = CalendarMode.MONTH
                },
                modifier = Modifier.weight(1f),
            )

            CalendarMode.MONTH -> MonthParentBarsView(
                month = currentMonth,
                allItems = allItems,
                firstDayOfWeek = firstDayOfWeek,
                selectedMonthDay = selectedMonthDay,
                onSelectDay = { selectedMonthDay = it },
                onOpenItem = onOpenItem,
                modifier = Modifier.weight(1f),
            )

            CalendarMode.WEEK -> WeekChildTimetableView(
                weekStart = currentWeekStart,
                allItems = allItems,
                isCompactPhone = compact,
                onOpenItem = onOpenItem,
                modifier = Modifier.weight(1f),
            )
        }
    }

    val activeMonthDay = selectedMonthDay
    if (mode == CalendarMode.MONTH && activeMonthDay != null) {
        val daySchedule = remember(activeMonthDay, allItems) {
            CalendarProjection.buildDaySchedule(activeMonthDay, allItems)
        }
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { selectedMonthDay = null },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            DayScheduleSheetContent(
                schedule = daySchedule,
                onOpenItem = { item ->
                    selectedMonthDay = null
                    onOpenItem(item)
                },
                onClose = { selectedMonthDay = null },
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
    var expanded by remember { mutableStateOf(false) }
    val activeLabel = modes.firstOrNull { it.first == mode }?.second ?: tr("calendar.month", "月")

    Box(modifier = modifier) {
        Surface(
            onClick = { expanded = true },
            shape = CircleShape,
            color = cardSurfaceColor(),
            border = androidx.compose.foundation.BorderStroke(
                0.8.dp,
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
            ),
        ) {
            Row(
                modifier = Modifier.padding(start = 14.dp, end = 8.dp, top = 7.dp, bottom = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = activeLabel,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        AppDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            modes.forEach { (m, label) ->
                val isSelected = m == mode
                DropdownMenuItem(
                    text = {
                        Text(
                            text = label,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                        )
                    },
                    trailingIcon = if (isSelected) {
                        {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    } else {
                        null
                    },
                    onClick = {
                        expanded = false
                        onSelectMode(m)
                    },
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
                    color = cardSurfaceColor(),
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
    val busyColor = MaterialTheme.colorScheme.primary

    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            for (i in 0 until 7) {
                val dow = DayOfWeek.of(((firstDayOfWeek.value - 1 + i) % 7) + 1)
                Text(
                    text = shortDayLabel(dow),
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 9.sp,
                        lineHeight = 11.sp,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                )
            }
        }

        // Fixed 6 rows so all 12 month cards share identical height and align cleanly
        for (r in 0 until 6) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                for (c in 0 until 7) {
                    val d = r * 7 + c - shift + 1
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(22.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (d in 1..days) {
                            val date = ym.atDay(d)
                            val isBusy = date in busyDates
                            val isToday = date == today
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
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
                                    textAlign = TextAlign.Center,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 10.sp,
                                        lineHeight = 10.sp,
                                        fontWeight = if (isToday || isBusy) FontWeight.SemiBold else FontWeight.Normal,
                                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                                    ),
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
    selectedMonthDay: LocalDate?,
    onSelectDay: (LocalDate) -> Unit,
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
            color = cardSurfaceColor(),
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

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                    ) {
                        // Clickable day cells + subtle vertical column dividers
                        Row(modifier = Modifier.fillMaxSize()) {
                            for (col in 0 until 7) {
                                val cellDate = weekCells[col]
                                val isSelected = cellDate != null && cellDate == selectedMonthDay
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .background(
                                            if (isSelected) {
                                                MaterialTheme.colorScheme.primary.copy(alpha = 0.09f)
                                            } else {
                                                Color.Transparent
                                            }
                                        )
                                        .then(
                                            if (cellDate != null) {
                                                Modifier.clickable { onSelectDay(cellDate) }
                                            } else {
                                                Modifier
                                            }
                                        ),
                                )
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
                                    val isSelected = d != null && d == selectedMonthDay
                                    val chineseInfo = remember(d) { d?.let { ChineseCalendarHelper.getDayInfo(it) } }
                                    Box(
                                        modifier = Modifier.weight(1f),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (d != null && chineseInfo != null) {
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(1.dp),
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(22.dp)
                                                            .clip(CircleShape)
                                                            .background(
                                                                when {
                                                                    isToday -> MaterialTheme.colorScheme.primary
                                                                    isSelected -> MaterialTheme.colorScheme.primaryContainer
                                                                    else -> Color.Transparent
                                                                }
                                                            )
                                                            .then(
                                                                if (isSelected && !isToday) {
                                                                    Modifier.border(
                                                                        1.dp,
                                                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.65f),
                                                                        CircleShape,
                                                                    )
                                                                } else {
                                                                    Modifier
                                                                }
                                                            ),
                                                        contentAlignment = Alignment.Center,
                                                    ) {
                                                        Text(
                                                            text = d.dayOfMonth.toString(),
                                                            fontSize = 11.sp,
                                                            fontWeight = if (isToday || isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                                            style = MaterialTheme.typography.labelSmall.copy(
                                                                platformStyle = PlatformTextStyle(includeFontPadding = false),
                                                            ),
                                                            color = when {
                                                                isToday -> MaterialTheme.colorScheme.onPrimary
                                                                isSelected -> MaterialTheme.colorScheme.onPrimaryContainer
                                                                else -> MaterialTheme.colorScheme.onSurface
                                                            },
                                                        )
                                                    }
                                                    if (chineseInfo.holidayBadge != HolidayBadge.NONE) {
                                                        val isRest = chineseInfo.holidayBadge == HolidayBadge.REST
                                                        val badgeBg = if (isRest) Color(0xFFDC2626) else Color(0xFF64748B)
                                                        Box(
                                                            modifier = Modifier
                                                                .align(Alignment.TopEnd)
                                                                .offset(x = 12.dp, y = (-2).dp)
                                                                .size(13.dp)
                                                                .clip(CircleShape)
                                                                .background(badgeBg),
                                                            contentAlignment = Alignment.Center,
                                                        ) {
                                                            Text(
                                                                text = if (isRest) "休" else "班",
                                                                fontSize = 8.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                style = MaterialTheme.typography.labelSmall.copy(
                                                                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                                                                ),
                                                                color = Color.White,
                                                            )
                                                        }
                                                    }
                                                }
                                                Text(
                                                    text = chineseInfo.shortLabel,
                                                    fontSize = 9.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Clip,
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                                                    ),
                                                    color = when {
                                                        chineseInfo.isSpecialLabel -> MaterialTheme.colorScheme.primary
                                                        chineseInfo.lunarDay == 1 -> MaterialTheme.colorScheme.onSurface
                                                        else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f)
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
                                    val accent = accessibleAccentColor(span.colorHex)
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
                                    Row(modifier = Modifier.fillMaxWidth()) {
                                        weekCells.forEach { cellDate ->
                                            val dayHiddenCount = if (cellDate == null) {
                                                0
                                            } else {
                                                weekSpans.count {
                                                    !cellDate.isBefore(it.startDate) &&
                                                        !cellDate.isAfter(it.endDate) &&
                                                        it !in visibleSpans
                                                }
                                            }
                                            Box(
                                                modifier = Modifier.weight(1f),
                                                contentAlignment = Alignment.CenterStart,
                                            ) {
                                                if (cellDate != null && dayHiddenCount > 0) {
                                                    Text(
                                                        text = "+$dayHiddenCount 更多",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontSize = 10.sp,
                                                        color = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier
                                                            .clip(RoundedCornerShape(4.dp))
                                                            .clickable { onSelectDay(cellDate) }
                                                            .padding(horizontal = 2.dp, vertical = 1.dp),
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                }
                                            }
                                        }
                                    }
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
    val timeAxisWidth = if (isCompactPhone) 44.dp else 50.dp
    val dayColumnWidth = 96.dp
    val scrollState = rememberScrollState()
    val horizontalScrollState = rememberScrollState()
    val density = LocalDensity.current
    val dividerColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)

    // Scroll initially to 08:00 so daytime hours are visible immediately
    LaunchedEffect(Unit) {
        val targetPx = with(density) { (hourHeight * 8).roundToPx() }
        scrollState.scrollTo(targetPx)
    }

    // On compact phones, center horizontal scroll near today when viewing the current week
    LaunchedEffect(isCompactPhone, weekStart) {
        if (isCompactPhone) {
            val todayIndex = days.indexOf(today)
            val targetX = if (todayIndex >= 2) {
                with(density) { (dayColumnWidth * (todayIndex - 1)).roundToPx() }
            } else {
                0
            }
            horizontalScrollState.scrollTo(targetX)
        }
    }

    Surface(
        modifier = modifier
            .fillMaxSize()
            .border(0.5.dp, dividerColor, MaterialTheme.shapes.medium),
        shape = MaterialTheme.shapes.medium,
        color = cardSurfaceColor(),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // 7-day table header (left spacer sticky, 7 day headers synced horizontally on phones)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = AppSpacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Spacer(modifier = Modifier.width(timeAxisWidth))
                Row(
                    modifier = if (isCompactPhone) {
                        Modifier
                            .weight(1f)
                            .horizontalScroll(horizontalScrollState)
                    } else {
                        Modifier.weight(1f)
                    },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    days.forEachIndexed { idx, d ->
                        if (idx > 0) {
                            Spacer(modifier = Modifier.width(0.5.dp))
                        }
                        val isToday = d == today
                        Column(
                            modifier = if (isCompactPhone) {
                                Modifier.width(dayColumnWidth)
                            } else {
                                Modifier.weight(1f)
                            },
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
            }

            HorizontalDivider(thickness = 0.5.dp, color = dividerColor)

            // 24h vertical timetable with sticky left hour axis
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(scrollState),
            ) {
                // Sticky left time axis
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

                // 7 day columns (horizontally scrollable strip on compact phones, full-width on wide Pads)
                Row(
                    modifier = if (isCompactPhone) {
                        Modifier
                            .weight(1f)
                            .horizontalScroll(horizontalScrollState)
                    } else {
                        Modifier.weight(1f)
                    },
                ) {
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
                            modifier = (if (isCompactPhone) {
                                Modifier.width(dayColumnWidth)
                            } else {
                                Modifier.weight(1f)
                            })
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
                                val accent = accessibleAccentColor(block.colorHex)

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
}

@Composable
private fun DayScheduleSheetContent(
    schedule: DaySchedule,
    onOpenItem: (TodoItem) -> Unit,
    onClose: () -> Unit,
) {
    val today = remember { LocalDate.now() }
    val isToday = schedule.date == today
    val dateTitle = "${schedule.date.year} 年 ${schedule.date.monthValue} 月 ${schedule.date.dayOfMonth} 日 · ${dayLabel(schedule.date.dayOfWeek)}"

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = AppSpacing.lg),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = AppSpacing.lg, vertical = AppSpacing.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
            ) {
                Text(
                    text = dateTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (isToday) {
                    AppSoftBadge(text = tr("calendar.today", "今天"))
                }
                val sheetChinese = remember(schedule.date) { ChineseCalendarHelper.getDayInfo(schedule.date) }
                val extraParts = buildList {
                    add("${sheetChinese.lunarMonthName}${sheetChinese.lunarDayName}")
                    sheetChinese.solarTerm?.let { add(it) }
                    sheetChinese.festival?.let { if (it != sheetChinese.solarTerm) add(it) }
                    when (sheetChinese.holidayBadge) {
                        HolidayBadge.REST -> add("法定休假")
                        HolidayBadge.WORK -> add("调休上班")
                        HolidayBadge.NONE -> Unit
                    }
                }
                Text(
                    text = extraParts.joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = onClose, modifier = Modifier.size(36.dp)) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = tr("action.close", "关闭"),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        HorizontalDivider(
            thickness = 0.5.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
        )

        if (schedule.isEmpty) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = AppSpacing.xl),
                contentAlignment = Alignment.Center,
            ) {
                AppEmptyState(
                    icon = Icons.Outlined.EventNote,
                    title = tr("calendar.day_empty", "当天暂无日程安排"),
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = AppSpacing.lg, vertical = AppSpacing.md),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.md),
            ) {
                if (schedule.parentEntries.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                        ) {
                            Text(
                                text = "日程任务",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            AppSoftBadge(text = schedule.parentEntries.size.toString())
                        }

                        schedule.parentEntries.forEach { entry ->
                            val accent = accessibleAccentColor(entry.colorHex)
                            val isDone = entry.item.status == TaskStatus.COMPLETED
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(MaterialTheme.shapes.medium)
                                    .border(
                                        0.5.dp,
                                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                                        MaterialTheme.shapes.medium,
                                    )
                                    .clickable { onOpenItem(entry.item) },
                                shape = MaterialTheme.shapes.medium,
                                color = cardSurfaceColor(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = AppSpacing.md, vertical = 11.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(AppSpacing.md),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(4.dp)
                                            .height(32.dp)
                                            .clip(RoundedCornerShape(2.dp))
                                            .background(accent),
                                    )
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        Text(
                                            text = entry.item.title,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium,
                                            color = if (isDone) {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            },
                                            textDecoration = if (isDone) TextDecoration.LineThrough else TextDecoration.None,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        val metaText = if (entry.isMultiDay) {
                                            "${entry.startDate.monthValue}/${entry.startDate.dayOfMonth} – ${entry.endDate.monthValue}/${entry.endDate.dayOfMonth} · 跨天日程"
                                        } else {
                                            formatParentSingleDayMeta(entry.item)
                                        }
                                        Text(
                                            text = metaText,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = accent,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    if (isDone) {
                                        AppSoftBadge(text = tr("todo.completed_section", "已完成"))
                                    }
                                    Icon(
                                        imageVector = Icons.Rounded.ChevronRight,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                if (schedule.childEntries.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                        ) {
                            Text(
                                text = "时段安排",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            AppSoftBadge(text = schedule.childEntries.size.toString())
                        }

                        schedule.childEntries.forEach { entry ->
                            val accent = accessibleAccentColor(entry.rootColorHex)
                            val isDone = entry.childItem.status == TaskStatus.COMPLETED
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(MaterialTheme.shapes.medium)
                                    .border(
                                        0.5.dp,
                                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                                        MaterialTheme.shapes.medium,
                                    )
                                    .clickable { onOpenItem(entry.childItem) },
                                shape = MaterialTheme.shapes.medium,
                                color = cardSurfaceColor(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = AppSpacing.md, vertical = 11.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(AppSpacing.md),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(accent),
                                    )
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        Text(
                                            text = entry.childItem.title,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium,
                                            color = if (isDone) {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            },
                                            textDecoration = if (isDone) TextDecoration.LineThrough else TextDecoration.None,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(AppSpacing.xs),
                                        ) {
                                            Text(
                                                text = formatChildScheduleTime(entry),
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.Medium,
                                                color = accent,
                                                maxLines = 1,
                                            )
                                            entry.parentItem?.let { parent ->
                                                Text(
                                                    text = "· ${parent.title}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                    }
                                    if (isDone) {
                                        AppSoftBadge(text = tr("todo.completed_section", "已完成"))
                                    }
                                    Icon(
                                        imageVector = Icons.Rounded.ChevronRight,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatParentSingleDayMeta(
    item: TodoItem,
    zone: ZoneId = ZoneId.systemDefault(),
): String {
    val startMs = item.startAtMillis ?: return "当天"
    val sTime = Instant.ofEpochMilli(startMs).atZone(zone).toLocalTime()
    val endMs = item.endAtMillis
    val startStr = "%02d:%02d".format(sTime.hour, sTime.minute)
    if (endMs != null && endMs > startMs) {
        val eTime = Instant.ofEpochMilli(endMs).atZone(zone).toLocalTime()
        val endStr = "%02d:%02d".format(eTime.hour, eTime.minute)
        return "$startStr – $endStr"
    }
    return if (sTime.hour == 0 && sTime.minute == 0) "全天" else startStr
}

private fun formatMinuteOfDay(minute: Int): String {
    val clamped = minute.coerceIn(0, 24 * 60)
    return "%02d:%02d".format(clamped / 60, clamped % 60)
}

private fun formatChildScheduleTime(entry: DayChildEntry): String {
    return when {
        entry.continuesFromPrevDay && entry.continuesToNextDay -> "00:00 – 24:00"
        entry.continuesFromPrevDay -> "00:00 – ${formatMinuteOfDay(entry.endMinuteOfDay)}"
        entry.continuesToNextDay -> "${formatMinuteOfDay(entry.startMinuteOfDay)} – 24:00"
        entry.endMinuteOfDay > entry.startMinuteOfDay ->
            "${formatMinuteOfDay(entry.startMinuteOfDay)} – ${formatMinuteOfDay(entry.endMinuteOfDay)}"
        else -> formatMinuteOfDay(entry.startMinuteOfDay)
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
