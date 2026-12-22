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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bh2xol.todo.core.model.TodoItem
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

/**
 * Three-granularity Calendar View: Year / Month / Week.
 */
@Composable
fun CalendarScreen(
    allItems: List<TodoItem>,
    firstDayOfWeek: DayOfWeek = DayOfWeek.MONDAY,
    onOpenItem: (TodoItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    var mode by remember { mutableStateOf(CalendarMode.MONTH) }
    var currentYear by remember { mutableIntStateOf(LocalDate.now().year) }
    var currentMonth by remember { mutableStateOf(YearMonth.now()) }
    var currentWeekStart by remember { mutableStateOf(CalendarProjection.startOfWeek(LocalDate.now(), firstDayOfWeek)) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(
                    onClick = {
                        when (mode) {
                            CalendarMode.YEAR -> currentYear -= 1
                            CalendarMode.MONTH -> currentMonth = currentMonth.minusMonths(1)
                            CalendarMode.WEEK -> currentWeekStart = currentWeekStart.minusWeeks(1)
                        }
                    },
                ) { Text("‹") }

                val title = when (mode) {
                    CalendarMode.YEAR -> "${currentYear} 年"
                    CalendarMode.MONTH -> "${currentMonth.year}年${currentMonth.monthValue}月"
                    CalendarMode.WEEK -> "${currentWeekStart.monthValue}/${currentWeekStart.dayOfMonth} ~ ${currentWeekStart.plusDays(6).monthValue}/${currentWeekStart.plusDays(6).dayOfMonth}"
                }
                Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)

                TextButton(
                    onClick = {
                        when (mode) {
                            CalendarMode.YEAR -> currentYear += 1
                            CalendarMode.MONTH -> currentMonth = currentMonth.plusMonths(1)
                            CalendarMode.WEEK -> currentWeekStart = currentWeekStart.plusWeeks(1)
                        }
                    },
                ) { Text("›") }

                TextButton(
                    onClick = {
                        val today = LocalDate.now()
                        currentYear = today.year
                        currentMonth = YearMonth.from(today)
                        currentWeekStart = CalendarProjection.startOfWeek(today, firstDayOfWeek)
                    },
                ) { Text("回到今天") }
            }

            SingleChoiceSegmentedButtonRow {
                listOf(
                    CalendarMode.YEAR to "年",
                    CalendarMode.MONTH to "月",
                    CalendarMode.WEEK to "周",
                ).forEachIndexed { idx, (m, label) ->
                    SegmentedButton(
                        selected = mode == m,
                        onClick = { mode = m },
                        shape = SegmentedButtonDefaults.itemShape(idx, 3),
                    ) {
                        Text(label)
                    }
                }
            }
        }

        when (mode) {
            CalendarMode.YEAR -> YearBusyView(
                year = currentYear,
                allItems = allItems,
                firstDayOfWeek = firstDayOfWeek,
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
                onOpenItem = onOpenItem,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun YearBusyView(
    year: Int,
    allItems: List<TodoItem>,
    firstDayOfWeek: DayOfWeek,
    onSelectMonth: (YearMonth) -> Unit,
    modifier: Modifier = Modifier,
) {
    val busyDates = remember(year, allItems) { CalendarProjection.busyDatesForYear(year, allItems) }

    Column(modifier = modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer,
            shape = MaterialTheme.shapes.small,
        ) {
            Text(
                text = "$year 年忙碌天数：${busyDates.size} 天（所有父任务统一同色块标出）",
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            )
        }

        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 190.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f),
        ) {
            items(12) { idx ->
                val ym = YearMonth.of(year, idx + 1)
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.medium)
                        .clickable { onSelectMonth(ym) },
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("${ym.monthValue} 月", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        MiniYearMonthGrid(ym, busyDates, firstDayOfWeek)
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
    firstDayOfWeek: DayOfWeek,
) {
    val first = ym.atDay(1)
    val shift = (first.dayOfWeek.value - firstDayOfWeek.value + 7) % 7
    val days = ym.lengthOfMonth()
    val rows = (shift + days + 6) / 7
    val busyColor = MaterialTheme.colorScheme.primary

    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        for (r in 0 until rows) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                for (c in 0 until 7) {
                    val d = r * 7 + c - shift + 1
                    if (d in 1..days) {
                        val date = ym.atDay(d)
                        val isBusy = date in busyDates
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(18.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (isBusy) busyColor else MaterialTheme.colorScheme.surfaceContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = d.toString(),
                                fontSize = 9.sp,
                                color = if (isBusy) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.weight(1f).height(18.dp))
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
    val first = month.atDay(1)
    val shift = (first.dayOfWeek.value - firstDayOfWeek.value + 7) % 7
    val days = month.lengthOfMonth()
    val weekCount = (shift + days + 6) / 7

    Column(modifier = modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(modifier = Modifier.fillMaxWidth()) {
            for (i in 0 until 7) {
                val dow = DayOfWeek.of(((firstDayOfWeek.value - 1 + i) % 7) + 1)
                Text(
                    text = dayLabel(dow),
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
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

                Surface(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                ) {
                    Column(modifier = Modifier.fillMaxSize().padding(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth()) {
                            weekCells.forEach { d ->
                                Text(
                                    text = d?.dayOfMonth?.toString() ?: "",
                                    modifier = Modifier.weight(1f),
                                    textAlign = TextAlign.Center,
                                    fontSize = 11.sp,
                                    fontWeight = if (d == LocalDate.now()) FontWeight.Bold else FontWeight.Normal,
                                    color = if (d == LocalDate.now()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }

                        Spacer(Modifier.height(2.dp))

                        // Connected multi-day parent bars with title centered inside block
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            weekSpans.take(4).forEach { span ->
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
                                                    .height(20.dp)
                                                    .clip(shape)
                                                    .background(Color(span.colorHex))
                                                    .clickable { onOpenItem(span.item) }
                                                    .padding(horizontal = 6.dp),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Text(
                                                    text = span.item.title,
                                                    color = Color.White,
                                                    fontSize = 10.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                            col = runEnd + 1
                                        } else {
                                            Spacer(modifier = Modifier.weight(1f).height(20.dp))
                                            col++
                                        }
                                    }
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
private fun WeekChildTimetableView(
    weekStart: LocalDate,
    allItems: List<TodoItem>,
    onOpenItem: (TodoItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val blocks = remember(weekStart, allItems) { CalendarProjection.childBlocksForWeek(weekStart, allItems) }
    val days = remember(weekStart) { (0 until 7).map { weekStart.plusDays(it.toLong()) } }
    val hourHeight = 44.dp
    val scrollState = rememberScrollState()

    Column(modifier = modifier.fillMaxSize()) {
        // 7-day table header
        Row(modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
            Spacer(modifier = Modifier.width(48.dp))
            days.forEach { d ->
                Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(dayLabel(d.dayOfWeek), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        "${d.monthValue}/${d.dayOfMonth}",
                        fontSize = 12.sp,
                        fontWeight = if (d == LocalDate.now()) FontWeight.Bold else FontWeight.Medium,
                        color = if (d == LocalDate.now()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }

        // 24h vertical timetable
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(scrollState),
        ) {
            // Left time axis
            Column(modifier = Modifier.width(48.dp)) {
                for (h in 0 until 24) {
                    Box(modifier = Modifier.height(hourHeight).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                        Text("%02d:00".format(h), fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            // 7 day columns
            days.forEach { day ->
                val dayBlocks = blocks.filter { it.date == day }
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .height(hourHeight * 24)
                        .border(0.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        for (h in 0 until 24) {
                            Box(modifier = Modifier.height(hourHeight).fillMaxWidth()) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))
                            }
                        }
                    }

                    // Render child task blocks positioned & sized strictly by start/end minute
                    dayBlocks.forEach { block ->
                        val topDp = hourHeight * (block.startMinuteOfDay / 60f)
                        val heightDp = (hourHeight * ((block.endMinuteOfDay - block.startMinuteOfDay) / 60f)).coerceAtLeast(20.dp)
                        val shape = RoundedCornerShape(
                            topStart = if (block.continuesFromPrevDay) 0.dp else 6.dp,
                            bottomStart = if (block.continuesFromPrevDay) 0.dp else 6.dp,
                            topEnd = if (block.continuesToNextDay) 0.dp else 6.dp,
                            bottomEnd = if (block.continuesToNextDay) 0.dp else 6.dp,
                        )
                        val hPadStart = if (block.continuesFromPrevDay) 0.dp else 2.dp
                        val hPadEnd = if (block.continuesToNextDay) 0.dp else 2.dp

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .offset(y = topDp)
                                .height(heightDp)
                                .padding(start = hPadStart, end = hPadEnd, top = 1.dp, bottom = 1.dp)
                                .clip(shape)
                                .background(Color(block.colorHex).copy(alpha = 0.9f))
                                .border(0.8.dp, Color.White.copy(alpha = 0.45f), shape)
                                .clickable { onOpenItem(block.childItem) }
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = block.childItem.title,
                                color = Color.White,
                                fontSize = 10.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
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
