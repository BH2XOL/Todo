package com.bh2xol.todo.feature.calendar

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.bh2xol.todo.core.db.SaveItemResult
import com.bh2xol.todo.core.db.TodoRepository
import com.bh2xol.todo.core.i18n.tr
import com.bh2xol.todo.core.model.TaskStatus
import com.bh2xol.todo.core.model.TimeValidationResult
import com.bh2xol.todo.core.model.TodoFolder
import com.bh2xol.todo.core.model.TodoItem
import com.bh2xol.todo.core.theme.accessibleAccentColor
import com.bh2xol.todo.core.ui.AppAlertDialog
import com.bh2xol.todo.core.ui.AppDropdownMenu
import com.bh2xol.todo.core.ui.AppSpacing
import com.bh2xol.todo.core.ui.LocalAppSnackbarHostState
import com.bh2xol.todo.core.ui.LocalIsCompactPhone
import com.bh2xol.todo.core.ui.cardSurfaceColor
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.roundToInt

private const val PAGER_PAGE_COUNT = 20_000
private const val PAGER_ANCHOR = PAGER_PAGE_COUNT / 2
private const val MINUTES_PER_STEP = 15
private const val MIN_TIMED_DURATION_MINUTES = 30

private val HOLIDAY_REST_COLOR = Color(0xFFDC2626)
private val HOLIDAY_WORK_COLOR = Color(0xFF64748B)

/**
 * Three-granularity Calendar View: YEAR / MONTH / WEEK[SCHEDULE | TASKS].
 * Day view has been removed; tapping a task opens [CalendarInspectorPopover].
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CalendarScreen(
    allItems: List<TodoItem>,
    folders: List<TodoFolder>,
    repository: TodoRepository,
    firstDayOfWeek: DayOfWeek = DayOfWeek.MONDAY,
    use24Hour: Boolean = true,
    isCompactPhone: Boolean = false,
    onItemsChanged: () -> Unit,
    onOpenItem: (TodoItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val compact = isCompactPhone || LocalIsCompactPhone.current
    val zone = remember { ZoneId.systemDefault() }
    val today = remember { LocalDate.now() }
    val scope = rememberCoroutineScope()
    val snackbarHostState = LocalAppSnackbarHostState.current

    var mode by remember { mutableStateOf(CalendarMode.MONTH) }
    var weekSubMode by remember { mutableStateOf(WeekSubMode.SCHEDULE) }

    val anchorYear = remember { today.year }
    val anchorMonth = remember { YearMonth.from(today) }
    var anchorWeekStart by remember {
        mutableStateOf(CalendarProjection.startOfWeek(today, firstDayOfWeek))
    }

    val yearPagerState = rememberPagerState(initialPage = PAGER_ANCHOR, pageCount = { PAGER_PAGE_COUNT })
    val monthPagerState = rememberPagerState(initialPage = PAGER_ANCHOR, pageCount = { PAGER_PAGE_COUNT })
    val weekPagerState = rememberPagerState(initialPage = PAGER_ANCHOR, pageCount = { PAGER_PAGE_COUNT })

    var currentYear by remember { mutableIntStateOf(anchorYear) }
    var currentMonth by remember { mutableStateOf(anchorMonth) }
    var currentWeekStart by remember { mutableStateOf(anchorWeekStart) }
    var selectedMonthDay by remember { mutableStateOf<LocalDate?>(null) }

    var isDraggingTask by remember { mutableStateOf(false) }
    var showPeriodPicker by remember { mutableStateOf(false) }
    var showQuickAdd by remember { mutableStateOf(false) }
    var inspectedItemId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(firstDayOfWeek) {
        val alignedAnchor = CalendarProjection.startOfWeek(today, firstDayOfWeek)
        val alignedCurrent = CalendarProjection.startOfWeek(currentWeekStart, firstDayOfWeek)
        anchorWeekStart = alignedAnchor
        currentWeekStart = alignedCurrent
        val targetPage = (PAGER_ANCHOR + ChronoUnit.WEEKS.between(alignedAnchor, alignedCurrent).toInt())
            .coerceIn(0, PAGER_PAGE_COUNT - 1)
        weekPagerState.scrollToPage(targetPage)
    }

    LaunchedEffect(yearPagerState.settledPage) {
        currentYear = anchorYear + (yearPagerState.settledPage - PAGER_ANCHOR)
    }

    LaunchedEffect(monthPagerState.settledPage) {
        currentMonth = anchorMonth.plusMonths((monthPagerState.settledPage - PAGER_ANCHOR).toLong())
        selectedMonthDay = null
    }

    LaunchedEffect(weekPagerState.settledPage) {
        currentWeekStart = anchorWeekStart.plusWeeks((weekPagerState.settledPage - PAGER_ANCHOR).toLong())
    }

    fun jumpToYear(target: Int) {
        val targetPage = (PAGER_ANCHOR + (target - anchorYear)).coerceIn(0, PAGER_PAGE_COUNT - 1)
        val delta = abs(targetPage - yearPagerState.currentPage)
        currentYear = target
        scope.launch {
            if (delta <= 2) yearPagerState.animateScrollToPage(targetPage)
            else yearPagerState.scrollToPage(targetPage)
        }
    }

    fun jumpToMonth(target: YearMonth) {
        val monthsDiff = ChronoUnit.MONTHS.between(anchorMonth, target).toInt()
        val targetPage = (PAGER_ANCHOR + monthsDiff).coerceIn(0, PAGER_PAGE_COUNT - 1)
        val delta = abs(targetPage - monthPagerState.currentPage)
        selectedMonthDay = null
        currentMonth = target
        scope.launch {
            if (delta <= 2) monthPagerState.animateScrollToPage(targetPage)
            else monthPagerState.scrollToPage(targetPage)
        }
    }

    fun jumpToWeek(targetDate: LocalDate) {
        val targetStart = CalendarProjection.startOfWeek(targetDate, firstDayOfWeek)
        val weeksDiff = ChronoUnit.WEEKS.between(anchorWeekStart, targetStart).toInt()
        val targetPage = (PAGER_ANCHOR + weeksDiff).coerceIn(0, PAGER_PAGE_COUNT - 1)
        val delta = abs(targetPage - weekPagerState.currentPage)
        currentWeekStart = targetStart
        scope.launch {
            if (delta <= 2) weekPagerState.animateScrollToPage(targetPage)
            else weekPagerState.scrollToPage(targetPage)
        }
    }

    fun saveItemWithConflictToast(updated: TodoItem): Boolean {
        return when (val res = repository.saveItem(updated)) {
            is SaveItemResult.Success -> {
                onItemsChanged()
                true
            }
            is SaveItemResult.InvalidTime -> {
                val msg = timeValidationMessage(res.reason)
                if (snackbarHostState != null && msg.isNotEmpty()) {
                    scope.launch {
                        snackbarHostState.showSnackbar(msg)
                    }
                }
                false
            }
        }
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

    val quickAddInitialDate = remember(mode, currentYear, currentMonth, currentWeekStart, selectedMonthDay, today) {
        when (mode) {
            CalendarMode.YEAR -> if (today.year == currentYear) today else LocalDate.of(currentYear, 1, 1)
            CalendarMode.MONTH -> selectedMonthDay
                ?: if (YearMonth.from(today) == currentMonth) today else currentMonth.atDay(1)
            CalendarMode.WEEK -> {
                val weekEnd = currentWeekStart.plusDays(6)
                if (!today.isBefore(currentWeekStart) && !today.isAfter(weekEnd)) today else currentWeekStart
            }
        }
    }

    val topLevelCount = remember(allItems) { allItems.count { it.parentId == null } }
    val inspectedItem = remember(inspectedItemId, allItems) {
        inspectedItemId?.let { id -> allItems.firstOrNull { it.id == id } }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(pagePadding),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.md),
        ) {
            CalendarTopBar(
                title = title,
                mode = mode,
                weekSubMode = weekSubMode,
                isCompactPhone = compact,
                onPrev = {
                    when (mode) {
                        CalendarMode.YEAR -> jumpToYear(currentYear - 1)
                        CalendarMode.MONTH -> jumpToMonth(currentMonth.minusMonths(1))
                        CalendarMode.WEEK -> jumpToWeek(currentWeekStart.minusWeeks(1))
                    }
                },
                onNext = {
                    when (mode) {
                        CalendarMode.YEAR -> jumpToYear(currentYear + 1)
                        CalendarMode.MONTH -> jumpToMonth(currentMonth.plusMonths(1))
                        CalendarMode.WEEK -> jumpToWeek(currentWeekStart.plusWeeks(1))
                    }
                },
                onToday = {
                    val nowDate = LocalDate.now()
                    when (mode) {
                        CalendarMode.YEAR -> jumpToYear(nowDate.year)
                        CalendarMode.MONTH -> {
                            jumpToMonth(YearMonth.from(nowDate))
                            selectedMonthDay = nowDate
                        }
                        CalendarMode.WEEK -> jumpToWeek(nowDate)
                    }
                },
                onTitleClick = { showPeriodPicker = true },
                onSelectMode = {
                    selectedMonthDay = null
                    mode = it
                },
                onSelectWeekSubMode = { weekSubMode = it },
                onQuickAddClick = { showQuickAdd = true },
            )

            when (mode) {
                CalendarMode.YEAR -> {
                    HorizontalPager(
                        state = yearPagerState,
                        userScrollEnabled = !isDraggingTask,
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        key = { it },
                    ) { page ->
                        val pageYear = anchorYear + (page - PAGER_ANCHOR)
                        YearBusyView(
                            year = pageYear,
                            allItems = allItems,
                            firstDayOfWeek = firstDayOfWeek,
                            isCompactPhone = compact,
                            onSelectMonth = { ym ->
                                mode = CalendarMode.MONTH
                                jumpToMonth(ym)
                            },
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }

                CalendarMode.MONTH -> {
                    HorizontalPager(
                        state = monthPagerState,
                        userScrollEnabled = !isDraggingTask,
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        key = { it },
                    ) { page ->
                        val pageMonth = anchorMonth.plusMonths((page - PAGER_ANCHOR).toLong())
                        MonthParentBarsView(
                            month = pageMonth,
                            allItems = allItems,
                            firstDayOfWeek = firstDayOfWeek,
                            selectedMonthDay = selectedMonthDay,
                            zone = zone,
                            onSelectDay = { day ->
                                selectedMonthDay = if (selectedMonthDay == day) null else day
                            },
                            onInspectItem = { item -> inspectedItemId = item.id },
                            onDraggingChanged = { dragging -> isDraggingTask = dragging },
                            onSaveItem = ::saveItemWithConflictToast,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }

                CalendarMode.WEEK -> {
                    HorizontalPager(
                        state = weekPagerState,
                        userScrollEnabled = !isDraggingTask && !compact,
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        key = { it },
                    ) { page ->
                        val pageWeekStart = anchorWeekStart.plusWeeks((page - PAGER_ANCHOR).toLong())
                        when (weekSubMode) {
                            WeekSubMode.SCHEDULE -> WeekScheduleView(
                                weekStart = pageWeekStart,
                                allItems = allItems,
                                isCompactPhone = compact,
                                use24Hour = use24Hour,
                                zone = zone,
                                onInspectItem = { item -> inspectedItemId = item.id },
                                onDraggingChanged = { dragging -> isDraggingTask = dragging },
                                onSaveItem = ::saveItemWithConflictToast,
                                modifier = Modifier.fillMaxSize(),
                            )

                            WeekSubMode.TASKS -> WeekTasksSwimlaneView(
                                weekStart = pageWeekStart,
                                allItems = allItems,
                                isCompactPhone = compact,
                                zone = zone,
                                onInspectItem = { item -> inspectedItemId = item.id },
                                onDraggingChanged = { dragging -> isDraggingTask = dragging },
                                onSaveItem = ::saveItemWithConflictToast,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                }
            }
        }

        // Right-side floating inspector popover (Pad) or bottom sheet (Phone)
        CalendarInspectorPopover(
            item = inspectedItem,
            allItems = allItems,
            folders = folders,
            repository = repository,
            firstDayOfWeek = firstDayOfWeek,
            use24Hour = use24Hour,
            onSelectItem = { newId -> inspectedItemId = newId },
            onOpenFullDetail = { item ->
                inspectedItemId = null
                onOpenItem(item)
            },
            onItemsChanged = onItemsChanged,
            onDismiss = { inspectedItemId = null },
        )
    }

    if (showPeriodPicker) {
        PeriodJumpPickerDialog(
            mode = mode,
            currentYear = currentYear,
            currentMonth = currentMonth,
            currentWeekStart = currentWeekStart,
            firstDayOfWeek = firstDayOfWeek,
            onDismiss = { showPeriodPicker = false },
            onPickYear = { y ->
                showPeriodPicker = false
                jumpToYear(y)
            },
            onPickMonth = { ym ->
                showPeriodPicker = false
                jumpToMonth(ym)
            },
            onPickWeek = { date ->
                showPeriodPicker = false
                jumpToWeek(date)
            },
        )
    }

    if (showQuickAdd) {
        CalendarQuickAddDialog(
            initialDate = quickAddInitialDate,
            folders = folders,
            existingTopLevelCount = topLevelCount,
            firstDayOfWeek = firstDayOfWeek,
            use24Hour = use24Hour,
            repository = repository,
            onDismiss = { showQuickAdd = false },
            onCreated = {
                onItemsChanged()
            },
        )
    }
}

@Composable
private fun CalendarTopBar(
    title: String,
    mode: CalendarMode,
    weekSubMode: WeekSubMode,
    isCompactPhone: Boolean,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onToday: () -> Unit,
    onTitleClick: () -> Unit,
    onSelectMode: (CalendarMode) -> Unit,
    onSelectWeekSubMode: (WeekSubMode) -> Unit,
    onQuickAddClick: () -> Unit,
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
                    IconButton(onClick = onPrev, modifier = Modifier.size(34.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.ChevronLeft,
                            contentDescription = "Previous",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    ClickablePeriodTitle(
                        title = title,
                        isCompactPhone = true,
                        onClick = onTitleClick,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    IconButton(onClick = onNext, modifier = Modifier.size(34.dp)) {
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

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                ) {
                    CalendarModeSelector(
                        mode = mode,
                        modes = modes,
                        onSelectMode = onSelectMode,
                    )
                    if (mode == CalendarMode.WEEK) {
                        WeekSubModeToggle(
                            subMode = weekSubMode,
                            onSelectSubMode = onSelectWeekSubMode,
                        )
                    }
                }
                QuickAddCircleButton(onClick = onQuickAddClick)
            }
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
                ClickablePeriodTitle(
                    title = title,
                    isCompactPhone = false,
                    onClick = onTitleClick,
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

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
            ) {
                if (mode == CalendarMode.WEEK) {
                    WeekSubModeToggle(
                        subMode = weekSubMode,
                        onSelectSubMode = onSelectWeekSubMode,
                    )
                }
                CalendarModeSelector(
                    mode = mode,
                    modes = modes,
                    onSelectMode = onSelectMode,
                )
                QuickAddCircleButton(onClick = onQuickAddClick)
            }
        }
    }
}

@Composable
private fun ClickablePeriodTitle(
    title: String,
    isCompactPhone: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = title,
            style = if (isCompactPhone) MaterialTheme.typography.titleMedium else MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Icon(
            imageVector = Icons.Rounded.KeyboardArrowDown,
            contentDescription = tr("calendar.jump_period", "选择日期范围"),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(if (isCompactPhone) 18.dp else 20.dp),
        )
    }
}

@Composable
private fun WeekSubModeToggle(
    subMode: WeekSubMode,
    onSelectSubMode: (WeekSubMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = cardSurfaceColor(),
        border = BorderStroke(
            0.8.dp,
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
        ),
    ) {
        Row(
            modifier = Modifier.padding(2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            listOf(
                WeekSubMode.SCHEDULE to tr("calendar.week_schedule", "日程"),
                WeekSubMode.TASKS to tr("calendar.week_tasks", "任务"),
            ).forEach { (option, label) ->
                val selected = subMode == option
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(
                            if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                            else Color.Transparent
                        )
                        .clickable { onSelectSubMode(option) }
                        .padding(horizontal = 12.dp, vertical = 5.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (selected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickAddCircleButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.size(34.dp),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
        border = BorderStroke(
            0.6.dp,
            MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
        ),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = tr("action.add", "新建任务"),
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(19.dp),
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
            border = BorderStroke(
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
private fun PeriodJumpPickerDialog(
    mode: CalendarMode,
    currentYear: Int,
    currentMonth: YearMonth,
    currentWeekStart: LocalDate,
    firstDayOfWeek: DayOfWeek,
    onDismiss: () -> Unit,
    onPickYear: (Int) -> Unit,
    onPickMonth: (YearMonth) -> Unit,
    onPickWeek: (LocalDate) -> Unit,
) {
    val today = remember { LocalDate.now() }
    var decadeStart by remember(currentYear) { mutableIntStateOf((currentYear / 12) * 12) }
    var pickerYear by remember(currentMonth) { mutableIntStateOf(currentMonth.year) }
    var pickerMonth by remember(currentWeekStart) { mutableStateOf(YearMonth.from(currentWeekStart)) }

    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = when (mode) {
                    CalendarMode.YEAR -> tr("calendar.pick_year", "选择年份")
                    CalendarMode.MONTH -> tr("calendar.pick_month", "选择年月")
                    CalendarMode.WEEK -> tr("calendar.pick_week", "选择周")
                },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
        },
        text = {
            when (mode) {
                CalendarMode.YEAR -> {
                    Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconButton(onClick = { decadeStart -= 12 }, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Rounded.ChevronLeft, contentDescription = null)
                            }
                            Text(
                                text = "$decadeStart – ${decadeStart + 11}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            IconButton(onClick = { decadeStart += 12 }, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Rounded.ChevronRight, contentDescription = null)
                            }
                        }
                        for (r in 0 until 4) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                for (c in 0 until 3) {
                                    val y = decadeStart + r * 3 + c
                                    val isSelected = y == currentYear
                                    val isThisYear = y == today.year
                                    Surface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable { onPickYear(y) },
                                        shape = RoundedCornerShape(10.dp),
                                        color = when {
                                            isSelected -> MaterialTheme.colorScheme.primary
                                            isThisYear -> MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                                            else -> MaterialTheme.colorScheme.surfaceContainer
                                        },
                                    ) {
                                        Text(
                                            text = "$y",
                                            textAlign = TextAlign.Center,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = if (isSelected || isThisYear) FontWeight.SemiBold else FontWeight.Normal,
                                            color = when {
                                                isSelected -> MaterialTheme.colorScheme.onPrimary
                                                isThisYear -> MaterialTheme.colorScheme.primary
                                                else -> MaterialTheme.colorScheme.onSurface
                                            },
                                            modifier = Modifier.padding(vertical = 10.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                CalendarMode.MONTH -> {
                    Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconButton(onClick = { pickerYear -= 1 }, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Rounded.ChevronLeft, contentDescription = null)
                            }
                            Text(
                                text = "$pickerYear 年",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            IconButton(onClick = { pickerYear += 1 }, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Rounded.ChevronRight, contentDescription = null)
                            }
                        }
                        for (r in 0 until 4) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                for (c in 0 until 3) {
                                    val m = r * 3 + c + 1
                                    val ym = YearMonth.of(pickerYear, m)
                                    val isSelected = ym == currentMonth
                                    val isThisMonth = ym == YearMonth.from(today)
                                    Surface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable { onPickMonth(ym) },
                                        shape = RoundedCornerShape(10.dp),
                                        color = when {
                                            isSelected -> MaterialTheme.colorScheme.primary
                                            isThisMonth -> MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                                            else -> MaterialTheme.colorScheme.surfaceContainer
                                        },
                                    ) {
                                        Text(
                                            text = "$m 月",
                                            textAlign = TextAlign.Center,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = if (isSelected || isThisMonth) FontWeight.SemiBold else FontWeight.Normal,
                                            color = when {
                                                isSelected -> MaterialTheme.colorScheme.onPrimary
                                                isThisMonth -> MaterialTheme.colorScheme.primary
                                                else -> MaterialTheme.colorScheme.onSurface
                                            },
                                            modifier = Modifier.padding(vertical = 10.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                CalendarMode.WEEK -> {
                    val firstOfMonth = pickerMonth.atDay(1)
                    val gridStart = CalendarProjection.startOfWeek(firstOfMonth, firstDayOfWeek)
                    val currentWeekEnd = currentWeekStart.plusDays(6)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconButton(
                                onClick = { pickerMonth = pickerMonth.minusMonths(1) },
                                modifier = Modifier.size(32.dp),
                            ) {
                                Icon(Icons.Rounded.ChevronLeft, contentDescription = null)
                            }
                            Text(
                                text = "${pickerMonth.year} 年 ${pickerMonth.monthValue} 月",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            IconButton(
                                onClick = { pickerMonth = pickerMonth.plusMonths(1) },
                                modifier = Modifier.size(32.dp),
                            ) {
                                Icon(Icons.Rounded.ChevronRight, contentDescription = null)
                            }
                        }

                        Row(modifier = Modifier.fillMaxWidth()) {
                            for (i in 0 until 7) {
                                val dow = DayOfWeek.of(((firstDayOfWeek.value - 1 + i) % 7) + 1)
                                Text(
                                    text = shortDayLabel(dow),
                                    modifier = Modifier.weight(1f),
                                    textAlign = TextAlign.Center,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        for (r in 0 until 6) {
                            val rowStart = gridStart.plusDays((r * 7).toLong())
                            val rowEnd = rowStart.plusDays(6)
                            val isSelectedWeek = rowStart == currentWeekStart
                            val containsToday = !today.isBefore(rowStart) && !today.isAfter(rowEnd)
                            val touchesMonth = YearMonth.from(rowStart) == pickerMonth || YearMonth.from(rowEnd) == pickerMonth
                            if (!touchesMonth && r >= 4) continue

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        when {
                                            isSelectedWeek -> MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                            containsToday -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                                            else -> Color.Transparent
                                        }
                                    )
                                    .border(
                                        width = if (isSelectedWeek) 1.dp else 0.dp,
                                        color = if (isSelectedWeek) {
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                                        } else {
                                            Color.Transparent
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                    )
                                    .clickable { onPickWeek(rowStart) }
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                for (c in 0 until 7) {
                                    val date = rowStart.plusDays(c.toLong())
                                    val inMonth = YearMonth.from(date) == pickerMonth
                                    val isToday = date == today
                                    val inActiveWeek = !date.isBefore(currentWeekStart) && !date.isAfter(currentWeekEnd)
                                    Box(
                                        modifier = Modifier.weight(1f),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(26.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (isToday) MaterialTheme.colorScheme.primary else Color.Transparent
                                                ),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                text = date.dayOfMonth.toString(),
                                                fontSize = 11.sp,
                                                fontWeight = if (isToday || inActiveWeek) FontWeight.SemiBold else FontWeight.Normal,
                                                color = when {
                                                    isToday -> MaterialTheme.colorScheme.onPrimary
                                                    inActiveWeek -> MaterialTheme.colorScheme.primary
                                                    inMonth -> MaterialTheme.colorScheme.onSurface
                                                    else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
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
        },
        dismissButton = {
            TextButton(
                onClick = {
                    when (mode) {
                        CalendarMode.YEAR -> onPickYear(today.year)
                        CalendarMode.MONTH -> onPickMonth(YearMonth.from(today))
                        CalendarMode.WEEK -> onPickWeek(today)
                    }
                },
            ) {
                Text(
                    text = when (mode) {
                        CalendarMode.YEAR -> tr("calendar.this_year", "今年")
                        CalendarMode.MONTH -> tr("calendar.this_month", "本月")
                        CalendarMode.WEEK -> tr("calendar.this_week", "回到本周")
                    },
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(tr("action.close", "关闭"))
            }
        },
    )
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
                            val badge = remember(date) { ChineseCalendarHelper.getDayInfo(date).holidayBadge }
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
                            if (badge != HolidayBadge.NONE) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(top = 1.dp, end = 2.dp)
                                        .size(3.5.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (badge == HolidayBadge.REST) HOLIDAY_REST_COLOR else HOLIDAY_WORK_COLOR
                                        ),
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
    zone: ZoneId,
    onSelectDay: (LocalDate) -> Unit,
    onInspectItem: (TodoItem) -> Unit,
    onDraggingChanged: (Boolean) -> Unit,
    onSaveItem: (TodoItem) -> Boolean,
    modifier: Modifier = Modifier,
) {
    val spans = remember(month, allItems) { CalendarProjection.parentSpansForMonth(month, allItems, zone) }
    val today = remember { LocalDate.now() }
    val first = month.atDay(1)
    val shift = (first.dayOfWeek.value - firstDayOfWeek.value + 7) % 7
    val days = month.lengthOfMonth()
    val weekCount = (shift + days + 6) / 7
    val dividerColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    val surfaceColor = cardSurfaceColor()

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
            color = surfaceColor,
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                var activeWeekRow by remember { mutableIntStateOf(-1) }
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

                    BoxWithConstraints(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .zIndex(if (activeWeekRow == w) 20f else 0f),
                    ) {
                        val density = LocalDensity.current
                        val dayColWidthPx = with(density) { (maxWidth / 7f).toPx() }.coerceAtLeast(1f)
                        val weekRowHeightPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)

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
                            // Day header row with fixed non-clipping 休/班 badge anchored to outer cell Box
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Top,
                            ) {
                                weekCells.forEach { d ->
                                    val isToday = d == today
                                    val isSelected = d != null && d == selectedMonthDay
                                    val chineseInfo = remember(d) { d?.let { ChineseCalendarHelper.getDayInfo(it) } }
                                    Box(
                                        modifier = Modifier.weight(1f),
                                        contentAlignment = Alignment.TopCenter,
                                    ) {
                                        if (d != null && chineseInfo != null) {
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(1.dp),
                                            ) {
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
                                                            lineHeight = 11.sp,
                                                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                                                        ),
                                                        color = when {
                                                            isToday -> MaterialTheme.colorScheme.onPrimary
                                                            isSelected -> MaterialTheme.colorScheme.onPrimaryContainer
                                                            else -> MaterialTheme.colorScheme.onSurface
                                                        },
                                                    )
                                                }
                                                Text(
                                                    text = chineseInfo.shortLabel,
                                                    fontSize = 9.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Clip,
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        lineHeight = 10.sp,
                                                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                                                    ),
                                                    color = when {
                                                        chineseInfo.isSpecialLabel -> MaterialTheme.colorScheme.primary
                                                        chineseInfo.lunarDay == 1 -> MaterialTheme.colorScheme.onSurface
                                                        else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f)
                                                    },
                                                )
                                            }

                                            if (chineseInfo.holidayBadge != HolidayBadge.NONE) {
                                                val isRest = chineseInfo.holidayBadge == HolidayBadge.REST
                                                val badgeBg = if (isRest) HOLIDAY_REST_COLOR else HOLIDAY_WORK_COLOR
                                                Box(
                                                    modifier = Modifier
                                                        .align(Alignment.TopEnd)
                                                        .padding(top = 0.dp, end = 4.dp)
                                                        .size(14.dp)
                                                        .clip(CircleShape)
                                                        .background(badgeBg)
                                                        .border(1.dp, surfaceColor, CircleShape),
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    Text(
                                                        text = if (isRest) "休" else "班",
                                                        fontSize = 8.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        style = MaterialTheme.typography.labelSmall.copy(
                                                            lineHeight = 9.sp,
                                                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                                                        ),
                                                        color = Color.White,
                                                    )
                                                }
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

                                                DraggableHorizontalTaskBar(
                                                    item = span.item,
                                                    accent = accent,
                                                    leftConnected = leftConnected,
                                                    rightConnected = rightConnected,
                                                    dayColWidthPx = dayColWidthPx,
                                                    rowHeightPx = weekRowHeightPx,
                                                    zone = zone,
                                                    height = 20.dp,
                                                    isDashed = false,
                                                    onInspect = { onInspectItem(span.item) },
                                                    onDraggingChanged = { dragging ->
                                                        activeWeekRow = if (dragging) w else -1
                                                        onDraggingChanged(dragging)
                                                    },
                                                    onSaveItem = onSaveItem,
                                                    modifier = Modifier.weight(spanCols.toFloat()),
                                                ) {
                                                    Text(
                                                        text = span.item.title,
                                                        color = MaterialTheme.colorScheme.onSurface,
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.Medium,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        textDecoration = if (span.item.status == TaskStatus.COMPLETED) {
                                                            TextDecoration.LineThrough
                                                        } else {
                                                            TextDecoration.None
                                                        },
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
                                                        text = "+$dayHiddenCount",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontSize = 10.sp,
                                                        color = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier
                                                            .clip(RoundedCornerShape(4.dp))
                                                            .clickable { onSelectDay(cellDate) }
                                                            .padding(horizontal = 3.dp, vertical = 1.dp),
                                                        maxLines = 1,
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

/**
 * Shared horizontal connected task bar with seamless per-edge border drawing,
 * long-press drag to shift days, and left/right edge handles to resize dates.
 */
@Composable
private fun DraggableHorizontalTaskBar(
    item: TodoItem,
    accent: Color,
    leftConnected: Boolean,
    rightConnected: Boolean,
    dayColWidthPx: Float,
    zone: ZoneId,
    height: Dp,
    isDashed: Boolean,
    onInspect: () -> Unit,
    onDraggingChanged: (Boolean) -> Unit,
    onSaveItem: (TodoItem) -> Boolean,
    modifier: Modifier = Modifier,
    rowHeightPx: Float = 0f,
    allowResize: Boolean = true,
    allowDrag: Boolean = true,
    content: @Composable () -> Unit,
) {
    val latestItem by rememberUpdatedState(item)
    val latestSave by rememberUpdatedState(onSaveItem)
    val latestDragChanged by rememberUpdatedState(onDraggingChanged)
    var dragOffsetX by remember { mutableFloatStateOf(0f) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    var resizeStartX by remember { mutableFloatStateOf(0f) }
    var resizeEndX by remember { mutableFloatStateOf(0f) }
    var barWidthPx by remember { mutableFloatStateOf(dayColWidthPx) }
    var isActive by remember { mutableStateOf(false) }

    val shape = RoundedCornerShape(
        topStart = if (leftConnected) 0.dp else 6.dp,
        bottomStart = if (leftConnected) 0.dp else 6.dp,
        topEnd = if (rightConnected) 0.dp else 6.dp,
        bottomEnd = if (rightConnected) 0.dp else 6.dp,
    )
    val fillColor = accent.copy(alpha = if (isDashed) 0.08f else if (isActive) 0.26f else 0.17f)
    val strokeColor = accent.copy(alpha = if (isDashed) 0.55f else if (isActive) 0.80f else 0.50f)

    val minWidthPx = (dayColWidthPx * 0.55f).coerceAtLeast(24f)
    val maxLeftDelta = (barWidthPx - minWidthPx).coerceAtLeast(0f)
    val clampedLeftDelta = resizeStartX.coerceAtMost(maxLeftDelta)
    val minRightDelta = -(barWidthPx - minWidthPx).coerceAtLeast(0f)
    val clampedRightDelta = resizeEndX.coerceAtLeast(minRightDelta)

    // Outer container stays stationary during edge resize to prevent pointer-frame feedback loops.
    Box(
        modifier = modifier
            .height(height)
            .zIndex(if (isActive) 10f else 0f)
            .onSizeChanged { size ->
                if (size.width > 0) {
                    barWidthPx = size.width.toFloat()
                }
            }
            .padding(
                start = if (leftConnected) 0.dp else 2.dp,
                end = if (rightConnected) 0.dp else 2.dp,
            ),
        contentAlignment = Alignment.CenterStart,
    ) {
        // Visually resized & translated pill (actual width adjusts cleanly from pinned opposite edge)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .layout { measurable, constraints ->
                    val baseW = constraints.maxWidth.coerceAtLeast(1)
                    val deltaW = (-clampedLeftDelta + clampedRightDelta).roundToInt()
                    val targetW = (baseW + deltaW).coerceAtLeast(minWidthPx.roundToInt().coerceAtMost(baseW))
                    val placeable = measurable.measure(
                        constraints.copy(minWidth = targetW, maxWidth = targetW)
                    )
                    layout(constraints.maxWidth, constraints.maxHeight) {
                        placeable.place(
                            x = (dragOffsetX + clampedLeftDelta).roundToInt(),
                            y = dragOffsetY.roundToInt(),
                        )
                    }
                }
                .clip(shape)
                .background(fillColor)
                .drawConnectedBorders(
                    color = strokeColor,
                    strokeWidth = if (isActive) 1.2.dp else 0.9.dp,
                    cornerRadius = 6.dp,
                    drawLeft = !leftConnected,
                    drawRight = !rightConnected,
                    dashed = isDashed,
                )
                .clickable(onClick = onInspect)
                .then(
                    if (allowDrag && item.startAtMillis != null) {
                        Modifier.pointerInput(item.id, dayColWidthPx, rowHeightPx) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = {
                                    isActive = true
                                    latestDragChanged(true)
                                },
                                onDragEnd = {
                                    val deltaCols = (dragOffsetX / dayColWidthPx).roundToInt()
                                    val deltaRows = if (rowHeightPx > 0f) {
                                        (dragOffsetY / rowHeightPx).roundToInt()
                                    } else {
                                        0
                                    }
                                    val deltaDays = deltaCols + deltaRows * 7
                                    dragOffsetX = 0f
                                    dragOffsetY = 0f
                                    isActive = false
                                    latestDragChanged(false)
                                    if (deltaDays != 0) {
                                        latestSave(shiftItemByDays(latestItem, deltaDays, zone))
                                    }
                                },
                                onDragCancel = {
                                    dragOffsetX = 0f
                                    dragOffsetY = 0f
                                    isActive = false
                                    latestDragChanged(false)
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    dragOffsetX += dragAmount.x
                                    if (rowHeightPx > 0f) {
                                        dragOffsetY += dragAmount.y
                                    }
                                },
                            )
                        }
                    } else {
                        Modifier
                    }
                ),
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 8.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                content()
            }

            if (allowResize && !leftConnected && item.startAtMillis != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = 2.dp)
                        .width(2.5.dp)
                        .height(10.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = if (isActive) 0.9f else 0.45f)),
                )
            }
            if (allowResize && !rightConnected && item.startAtMillis != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 2.dp)
                        .width(2.5.dp)
                        .height(10.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = if (isActive) 0.9f else 0.45f)),
                )
            }
        }

        // Left edge resize handle (stationary coordinate frame, widened 18dp touch target)
        if (allowResize && !leftConnected && item.startAtMillis != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .width(18.dp)
                    .fillMaxHeight()
                    .pointerInput(item.id, dayColWidthPx) {
                        detectHorizontalDragGestures(
                            onDragStart = {
                                isActive = true
                                latestDragChanged(true)
                            },
                            onDragEnd = {
                                val deltaDays = (clampedLeftDelta / dayColWidthPx).roundToInt()
                                resizeStartX = 0f
                                isActive = false
                                latestDragChanged(false)
                                if (deltaDays != 0) {
                                    latestSave(resizeItemStartByDays(latestItem, deltaDays, zone))
                                }
                            },
                            onDragCancel = {
                                resizeStartX = 0f
                                isActive = false
                                latestDragChanged(false)
                            },
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                resizeStartX += dragAmount
                            },
                        )
                    },
            )
        }

        // Right edge resize handle (stationary coordinate frame, widened 18dp touch target)
        if (allowResize && !rightConnected && item.startAtMillis != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .width(18.dp)
                    .fillMaxHeight()
                    .pointerInput(item.id, dayColWidthPx) {
                        detectHorizontalDragGestures(
                            onDragStart = {
                                isActive = true
                                latestDragChanged(true)
                            },
                            onDragEnd = {
                                val deltaDays = (clampedRightDelta / dayColWidthPx).roundToInt()
                                resizeEndX = 0f
                                isActive = false
                                latestDragChanged(false)
                                if (deltaDays != 0) {
                                    latestSave(resizeItemEndByDays(latestItem, deltaDays, zone))
                                }
                            },
                            onDragCancel = {
                                resizeEndX = 0f
                                isActive = false
                                latestDragChanged(false)
                            },
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                resizeEndX += dragAmount
                            },
                        )
                    },
            )
        }
    }
}

/**
 * Shared 7-day week header showing weekday label, date circle, and Chinese holiday badge (休/班).
 */
@Composable
private fun WeekDaysHeaderRow(
    days: List<LocalDate>,
    today: LocalDate,
    leftAxisWidth: Dp,
    isCompactPhone: Boolean,
    dayColumnWidth: Dp,
    horizontalScrollState: androidx.compose.foundation.ScrollState,
    surfaceColor: Color,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = AppSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Spacer(modifier = Modifier.width(leftAxisWidth))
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
                val chineseInfo = remember(d) { ChineseCalendarHelper.getDayInfo(d) }
                Box(
                    modifier = if (isCompactPhone) {
                        Modifier.width(dayColumnWidth)
                    } else {
                        Modifier.weight(1f)
                    },
                    contentAlignment = Alignment.TopCenter,
                ) {
                    Column(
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
                                style = MaterialTheme.typography.labelSmall.copy(
                                    lineHeight = 12.sp,
                                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                                ),
                                color = if (isToday) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                            )
                        }
                    }

                    if (chineseInfo.holidayBadge != HolidayBadge.NONE) {
                        val isRest = chineseInfo.holidayBadge == HolidayBadge.REST
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 0.dp, end = 6.dp)
                                .size(14.dp)
                                .clip(CircleShape)
                                .background(if (isRest) HOLIDAY_REST_COLOR else HOLIDAY_WORK_COLOR)
                                .border(1.dp, surfaceColor, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = if (isRest) "休" else "班",
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    lineHeight = 9.sp,
                                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                                ),
                                color = Color.White,
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Week Schedule (Plan A):
 * - Top continuous strip: ALL cross-day tasks (unsplit) + untimed subtasks aligned to parent range.
 * - Bottom 24h grid: ONLY single-day timed tasks with drag & vertical edge resize.
 */
@Composable
private fun WeekScheduleView(
    weekStart: LocalDate,
    allItems: List<TodoItem>,
    isCompactPhone: Boolean,
    use24Hour: Boolean,
    zone: ZoneId,
    onInspectItem: (TodoItem) -> Unit,
    onDraggingChanged: (Boolean) -> Unit,
    onSaveItem: (TodoItem) -> Boolean,
    modifier: Modifier = Modifier,
) {
    val schedule = remember(weekStart, allItems, zone) {
        CalendarProjection.buildWeekSchedule(weekStart, allItems, zone)
    }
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
    val surfaceColor = cardSurfaceColor()

    LaunchedEffect(Unit) {
        val targetPx = with(density) { (hourHeight * 8).roundToPx() }
        scrollState.scrollTo(targetPx)
    }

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

    val stripLaneCount = schedule.stripEntries.maxOfOrNull { it.laneCount } ?: 0
    val stripLaneHeight = 22.dp
    val stripLaneGap = 3.dp

    Surface(
        modifier = modifier
            .fillMaxSize()
            .border(0.5.dp, dividerColor, MaterialTheme.shapes.medium),
        shape = MaterialTheme.shapes.medium,
        color = surfaceColor,
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            WeekDaysHeaderRow(
                days = days,
                today = today,
                leftAxisWidth = timeAxisWidth,
                isCompactPhone = isCompactPhone,
                dayColumnWidth = dayColumnWidth,
                horizontalScrollState = horizontalScrollState,
                surfaceColor = surfaceColor,
            )

            // Top continuous strip for cross-day spans & untimed subtasks aligned to parent
            if (schedule.stripEntries.isNotEmpty()) {
                HorizontalDivider(thickness = 0.5.dp, color = dividerColor)
                val stripHeight = stripLaneHeight * stripLaneCount + stripLaneGap * (stripLaneCount - 1).coerceAtLeast(0)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.5f))
                        .padding(vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .width(timeAxisWidth)
                            .padding(end = 6.dp),
                        contentAlignment = Alignment.CenterEnd,
                    ) {
                        Text(
                            text = tr("calendar.all_day", "跨天"),
                            fontSize = 9.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                            maxLines = 1,
                        )
                    }

                    BoxWithConstraints(
                        modifier = if (isCompactPhone) {
                            Modifier
                                .weight(1f)
                                .horizontalScroll(horizontalScrollState)
                                .width(dayColumnWidth * 7)
                                .height(stripHeight)
                        } else {
                            Modifier
                                .weight(1f)
                                .height(stripHeight)
                        },
                    ) {
                        val stripColWidth = if (isCompactPhone) dayColumnWidth else maxWidth / 7f
                        val stripColWidthPx = with(density) { stripColWidth.toPx() }.coerceAtLeast(1f)

                        schedule.stripEntries.forEach { entry ->
                            val startCol = ChronoUnit.DAYS.between(weekStart, entry.startDate).toInt().coerceIn(0, 6)
                            val endCol = ChronoUnit.DAYS.between(weekStart, entry.endDate).toInt().coerceIn(startCol, 6)
                            val spanCols = endCol - startCol + 1
                            val xOffset = stripColWidth * startCol
                            val yOffset = (stripLaneHeight + stripLaneGap) * entry.laneIndex
                            val accent = accessibleAccentColor(entry.rootColorHex)

                            DraggableHorizontalTaskBar(
                                item = entry.item,
                                accent = accent,
                                leftConnected = entry.continuesFromPrevWeek,
                                rightConnected = entry.continuesToNextWeek,
                                dayColWidthPx = stripColWidthPx,
                                zone = zone,
                                height = stripLaneHeight,
                                isDashed = entry.isUntimed,
                                allowDrag = !entry.isUntimed,
                                allowResize = !entry.isUntimed,
                                onInspect = { onInspectItem(entry.item) },
                                onDraggingChanged = onDraggingChanged,
                                onSaveItem = onSaveItem,
                                modifier = Modifier
                                    .offset(x = xOffset, y = yOffset)
                                    .width(stripColWidth * spanCols),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    if (!entry.parentTitle.isNullOrBlank()) {
                                        Text(
                                            text = entry.parentTitle,
                                            fontSize = 9.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(0.45f, fill = false),
                                        )
                                        Text(
                                            text = "·",
                                            fontSize = 9.sp,
                                            color = accent.copy(alpha = 0.8f),
                                        )
                                    }
                                    Text(
                                        text = entry.item.title,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        textDecoration = if (entry.item.status == TaskStatus.COMPLETED) {
                                            TextDecoration.LineThrough
                                        } else {
                                            TextDecoration.None
                                        },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(thickness = 0.5.dp, color = dividerColor)

            // Bottom 24h vertical grid for single-day timed tasks
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(scrollState),
            ) {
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

                BoxWithConstraints(
                    modifier = if (isCompactPhone) {
                        Modifier
                            .weight(1f)
                            .horizontalScroll(horizontalScrollState)
                            .width(dayColumnWidth * 7)
                            .height(hourHeight * 24)
                    } else {
                        Modifier
                            .weight(1f)
                            .height(hourHeight * 24)
                    },
                ) {
                    val colWidth = if (isCompactPhone) dayColumnWidth else maxWidth / 7f
                    val colWidthPx = with(density) { colWidth.toPx() }.coerceAtLeast(1f)
                    val hourHeightPx = with(density) { hourHeight.toPx() }.coerceAtLeast(1f)

                    // Day columns + subtle hour grid lines + today tint
                    Row(modifier = Modifier.fillMaxSize()) {
                        days.forEachIndexed { idx, day ->
                            val isToday = day == today
                            if (idx > 0) {
                                VerticalDivider(
                                    modifier = Modifier.fillMaxHeight(),
                                    thickness = 0.5.dp,
                                    color = dividerColor.copy(alpha = 0.6f),
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .background(
                                        if (isToday) MaterialTheme.colorScheme.primary.copy(alpha = 0.03f)
                                        else Color.Transparent
                                    ),
                            ) {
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

                    // Single-day timed task blocks
                    schedule.timedBlocks.forEach { block ->
                        val dayIdx = ChronoUnit.DAYS.between(weekStart, block.date).toInt().coerceIn(0, 6)
                        val laneCount = block.columnCount.coerceAtLeast(1)
                        val laneIndex = block.columnIndex.coerceIn(0, laneCount - 1)
                        val laneWidth = colWidth / laneCount
                        val xOffset = colWidth * dayIdx + laneWidth * laneIndex
                        val topDp = hourHeight * (block.startMinuteOfDay / 60f)
                        val heightDp = (hourHeight * ((block.endMinuteOfDay - block.startMinuteOfDay) / 60f))
                            .coerceAtLeast(24.dp)

                        DraggableTimedBlock(
                            block = block,
                            xOffset = xOffset,
                            topDp = topDp,
                            widthDp = laneWidth,
                            heightDp = heightDp,
                            dayColWidthPx = colWidthPx,
                            hourHeightPx = hourHeightPx,
                            use24Hour = use24Hour,
                            zone = zone,
                            onInspect = { onInspectItem(block.childItem) },
                            onDraggingChanged = onDraggingChanged,
                            onSaveItem = onSaveItem,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DraggableTimedBlock(
    block: WeekChildBlock,
    xOffset: Dp,
    topDp: Dp,
    widthDp: Dp,
    heightDp: Dp,
    dayColWidthPx: Float,
    hourHeightPx: Float,
    use24Hour: Boolean,
    zone: ZoneId,
    onInspect: () -> Unit,
    onDraggingChanged: (Boolean) -> Unit,
    onSaveItem: (TodoItem) -> Boolean,
) {
    val latestBlock by rememberUpdatedState(block)
    val latestSave by rememberUpdatedState(onSaveItem)
    val latestDragChanged by rememberUpdatedState(onDraggingChanged)
    val accent = accessibleAccentColor(block.colorHex)
    val shape = RoundedCornerShape(6.dp)

    var dragX by remember { mutableFloatStateOf(0f) }
    var dragY by remember { mutableFloatStateOf(0f) }
    var resizeTopY by remember { mutableFloatStateOf(0f) }
    var resizeBottomY by remember { mutableFloatStateOf(0f) }
    var isActive by remember { mutableStateOf(false) }

    val density = LocalDensity.current
    val previewHeight = (heightDp + with(density) { (resizeBottomY - resizeTopY).toDp() }).coerceAtLeast(22.dp)
    val showTwoLines = heightDp >= 36.dp && widthDp >= 52.dp && !block.parentTitle.isNullOrBlank()

    Box(
        modifier = Modifier
            .offset(x = xOffset, y = topDp)
            .width(widthDp)
            .height(previewHeight)
            .zIndex(if (isActive) 12f else 1f)
            .offset {
                IntOffset(dragX.roundToInt(), (dragY + resizeTopY).roundToInt())
            }
            .padding(horizontal = 1.5.dp, vertical = 1.dp)
            .clip(shape)
            .background(accent.copy(alpha = if (isActive) 0.25f else 0.16f))
            .border(0.9.dp, accent.copy(alpha = 0.52f), shape)
            .clickable(onClick = onInspect)
            .pointerInput(block.childItem.id, dayColWidthPx, hourHeightPx) {
                detectDragGesturesAfterLongPress(
                    onDragStart = {
                        isActive = true
                        latestDragChanged(true)
                    },
                    onDragEnd = {
                        val deltaDays = (dragX / dayColWidthPx).roundToInt()
                        val deltaMinutes = snapMinutes((dragY / hourHeightPx) * 60f)
                        dragX = 0f
                        dragY = 0f
                        isActive = false
                        latestDragChanged(false)
                        if (deltaDays != 0 || deltaMinutes != 0) {
                            latestSave(shiftItemByDaysAndMinutes(latestBlock.childItem, deltaDays, deltaMinutes, zone))
                        }
                    },
                    onDragCancel = {
                        dragX = 0f
                        dragY = 0f
                        isActive = false
                        latestDragChanged(false)
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        dragX += dragAmount.x
                        dragY += dragAmount.y
                    },
                )
            },
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 4.dp, vertical = 3.dp),
            verticalArrangement = Arrangement.spacedBy(1.dp),
        ) {
            if (showTwoLines) {
                Text(
                    text = block.parentTitle.orEmpty(),
                    fontSize = 9.sp,
                    lineHeight = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = block.childItem.title,
                    fontSize = 10.5.sp,
                    lineHeight = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textDecoration = if (block.childItem.status == TaskStatus.COMPLETED) {
                        TextDecoration.LineThrough
                    } else {
                        TextDecoration.None
                    },
                )
            } else {
                Text(
                    text = block.childItem.title,
                    fontSize = 10.sp,
                    lineHeight = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textDecoration = if (block.childItem.status == TaskStatus.COMPLETED) {
                        TextDecoration.LineThrough
                    } else {
                        TextDecoration.None
                    },
                )
            }
        }

        // Top edge resize handle
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(8.dp)
                .pointerInput(block.childItem.id, hourHeightPx) {
                    detectVerticalDragGestures(
                        onDragStart = {
                            isActive = true
                            latestDragChanged(true)
                        },
                        onDragEnd = {
                            val deltaMinutes = snapMinutes((resizeTopY / hourHeightPx) * 60f)
                            resizeTopY = 0f
                            isActive = false
                            latestDragChanged(false)
                            if (deltaMinutes != 0) {
                                latestSave(resizeTimedStartByMinutes(latestBlock.childItem, deltaMinutes))
                            }
                        },
                        onDragCancel = {
                            resizeTopY = 0f
                            isActive = false
                            latestDragChanged(false)
                        },
                        onVerticalDrag = { change, dragAmount ->
                            change.consume()
                            resizeTopY += dragAmount
                        },
                    )
                },
        )

        // Bottom edge resize handle
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(8.dp)
                .pointerInput(block.childItem.id, hourHeightPx) {
                    detectVerticalDragGestures(
                        onDragStart = {
                            isActive = true
                            latestDragChanged(true)
                        },
                        onDragEnd = {
                            val deltaMinutes = snapMinutes((resizeBottomY / hourHeightPx) * 60f)
                            resizeBottomY = 0f
                            isActive = false
                            latestDragChanged(false)
                            if (deltaMinutes != 0) {
                                latestSave(resizeTimedEndByMinutes(latestBlock.childItem, deltaMinutes))
                            }
                        },
                        onDragCancel = {
                            resizeBottomY = 0f
                            isActive = false
                            latestDragChanged(false)
                        },
                        onVerticalDrag = { change, dragAmount ->
                            change.consume()
                            resizeBottomY += dragAmount
                        },
                    )
                },
        )
    }
}

/**
 * Week Tasks (weekly swimlane / Gantt):
 * - X axis: 7 days of week
 * - Y axis: parent task rows (sticky left column)
 * - Overlapping subtasks stack vertically inside the SAME parent row.
 */
@Composable
private fun WeekTasksSwimlaneView(
    weekStart: LocalDate,
    allItems: List<TodoItem>,
    isCompactPhone: Boolean,
    zone: ZoneId,
    onInspectItem: (TodoItem) -> Unit,
    onDraggingChanged: (Boolean) -> Unit,
    onSaveItem: (TodoItem) -> Boolean,
    modifier: Modifier = Modifier,
) {
    val swimlanes = remember(weekStart, allItems, zone) {
        CalendarProjection.buildWeekTaskSwimlanes(weekStart, allItems, zone)
    }
    val days = remember(weekStart) { (0 until 7).map { weekStart.plusDays(it.toLong()) } }
    val today = remember { LocalDate.now() }
    val parentAxisWidth = if (isCompactPhone) 108.dp else 148.dp
    val dayColumnWidth = 96.dp
    val laneHeight = 26.dp
    val laneGap = 4.dp
    val rowVerticalPad = 8.dp
    val horizontalScrollState = rememberScrollState()
    val verticalScrollState = rememberScrollState()
    val density = LocalDensity.current
    val dividerColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    val surfaceColor = cardSurfaceColor()

    Surface(
        modifier = modifier
            .fillMaxSize()
            .border(0.5.dp, dividerColor, MaterialTheme.shapes.medium),
        shape = MaterialTheme.shapes.medium,
        color = surfaceColor,
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            WeekDaysHeaderRow(
                days = days,
                today = today,
                leftAxisWidth = parentAxisWidth,
                isCompactPhone = isCompactPhone,
                dayColumnWidth = dayColumnWidth,
                horizontalScrollState = horizontalScrollState,
                surfaceColor = surfaceColor,
            )

            HorizontalDivider(thickness = 0.5.dp, color = dividerColor)

            if (swimlanes.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = tr("calendar.week_tasks_empty", "本周暂无父子任务安排"),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(verticalScrollState),
                ) {
                    swimlanes.forEachIndexed { rowIdx, lane ->
                        val lanes = lane.laneCount.coerceAtLeast(1)
                        val barsHeight = laneHeight * lanes + laneGap * (lanes - 1).coerceAtLeast(0)
                        val rowHeight = (barsHeight + rowVerticalPad * 2).coerceAtLeast(48.dp)
                        val parentAccent = accessibleAccentColor(lane.rootColorHex)

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(rowHeight),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            // Sticky left parent task column
                            Row(
                                modifier = Modifier
                                    .width(parentAxisWidth)
                                    .fillMaxHeight()
                                    .clickable { onInspectItem(lane.parentItem) }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(3.5.dp)
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(parentAccent),
                                )
                                Text(
                                    text = lane.parentTitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    textDecoration = if (lane.parentItem.status == TaskStatus.COMPLETED) {
                                        TextDecoration.LineThrough
                                    } else {
                                        TextDecoration.None
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                            }

                            VerticalDivider(
                                modifier = Modifier.fillMaxHeight(),
                                thickness = 0.5.dp,
                                color = dividerColor.copy(alpha = 0.65f),
                            )

                            // 7-day subtask swimlane bars area
                            BoxWithConstraints(
                                modifier = if (isCompactPhone) {
                                    Modifier
                                        .weight(1f)
                                        .horizontalScroll(horizontalScrollState)
                                        .width(dayColumnWidth * 7)
                                        .fillMaxHeight()
                                } else {
                                    Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                },
                            ) {
                                val colWidth = if (isCompactPhone) dayColumnWidth else maxWidth / 7f
                                val colWidthPx = with(density) { colWidth.toPx() }.coerceAtLeast(1f)

                                // Background day columns + today tint
                                Row(modifier = Modifier.fillMaxSize()) {
                                    days.forEachIndexed { cIdx, day ->
                                        if (cIdx > 0) {
                                            VerticalDivider(
                                                modifier = Modifier.fillMaxHeight(),
                                                thickness = 0.5.dp,
                                                color = dividerColor.copy(alpha = 0.35f),
                                            )
                                        }
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxHeight()
                                                .background(
                                                    if (day == today) {
                                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.03f)
                                                    } else {
                                                        Color.Transparent
                                                    }
                                                ),
                                        )
                                    }
                                }

                                // Subtle parent span track behind child bars
                                if (lane.parentStartDate != null && lane.parentEndDate != null) {
                                    val pStartCol = ChronoUnit.DAYS.between(weekStart, lane.parentStartDate)
                                        .toInt().coerceIn(0, 6)
                                    val pEndCol = ChronoUnit.DAYS.between(weekStart, lane.parentEndDate)
                                        .toInt().coerceIn(pStartCol, 6)
                                    val pSpanCols = pEndCol - pStartCol + 1
                                    Box(
                                        modifier = Modifier
                                            .offset(x = colWidth * pStartCol)
                                            .width(colWidth * pSpanCols)
                                            .fillMaxHeight()
                                            .background(parentAccent.copy(alpha = 0.055f)),
                                    )
                                }

                                // Subtask bars stacked vertically by laneIndex inside the same parent row
                                lane.bars.forEach { bar ->
                                    val startCol = ChronoUnit.DAYS.between(weekStart, bar.startDate)
                                        .toInt().coerceIn(0, 6)
                                    val endCol = ChronoUnit.DAYS.between(weekStart, bar.endDate)
                                        .toInt().coerceIn(startCol, 6)
                                    val spanCols = endCol - startCol + 1
                                    val xOffset = colWidth * startCol
                                    val yOffset = rowVerticalPad + (laneHeight + laneGap) * bar.laneIndex
                                    val accent = accessibleAccentColor(bar.rootColorHex)

                                    DraggableHorizontalTaskBar(
                                        item = bar.childItem,
                                        accent = accent,
                                        leftConnected = bar.continuesFromPrevWeek,
                                        rightConnected = bar.continuesToNextWeek,
                                        dayColWidthPx = colWidthPx,
                                        zone = zone,
                                        height = laneHeight,
                                        isDashed = bar.isUntimed,
                                        allowDrag = !bar.isUntimed,
                                        allowResize = !bar.isUntimed,
                                        onInspect = { onInspectItem(bar.childItem) },
                                        onDraggingChanged = onDraggingChanged,
                                        onSaveItem = onSaveItem,
                                        modifier = Modifier
                                            .offset(x = xOffset, y = yOffset)
                                            .width(colWidth * spanCols),
                                    ) {
                                        Text(
                                            text = bar.childItem.title,
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            textDecoration = if (bar.childItem.status == TaskStatus.COMPLETED) {
                                                TextDecoration.LineThrough
                                            } else {
                                                TextDecoration.None
                                            },
                                        )
                                    }
                                }
                            }
                        }

                        if (rowIdx < swimlanes.lastIndex) {
                            HorizontalDivider(thickness = 0.5.dp, color = dividerColor)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Draws connected task bar borders per-edge so adjacent multi-day segments stay seamless.
 */
private fun Modifier.drawConnectedBorders(
    color: Color,
    strokeWidth: Dp,
    cornerRadius: Dp,
    drawLeft: Boolean,
    drawRight: Boolean,
    dashed: Boolean,
): Modifier = drawWithContent {
    drawContent()
    val strokePx = strokeWidth.toPx()
    val half = strokePx / 2f
    val pathEffect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(10f, 7f), 0f) else null

    if (drawLeft && drawRight) {
        drawRoundRect(
            color = color,
            topLeft = Offset(half, half),
            size = Size(size.width - strokePx, size.height - strokePx),
            cornerRadius = CornerRadius(cornerRadius.toPx(), cornerRadius.toPx()),
            style = Stroke(width = strokePx, pathEffect = pathEffect),
        )
    } else {
        drawLine(color = color, start = Offset(0f, half), end = Offset(size.width, half), strokeWidth = strokePx, pathEffect = pathEffect)
        drawLine(
            color = color,
            start = Offset(0f, size.height - half),
            end = Offset(size.width, size.height - half),
            strokeWidth = strokePx,
            pathEffect = pathEffect,
        )
        if (drawLeft) {
            drawLine(color = color, start = Offset(half, 0f), end = Offset(half, size.height), strokeWidth = strokePx, pathEffect = pathEffect)
        }
        if (drawRight) {
            drawLine(
                color = color,
                start = Offset(size.width - half, 0f),
                end = Offset(size.width - half, size.height),
                strokeWidth = strokePx,
                pathEffect = pathEffect,
            )
        }
    }
}

private fun snapMinutes(rawMinutes: Float): Int =
    (rawMinutes / MINUTES_PER_STEP).roundToInt() * MINUTES_PER_STEP

private fun shiftItemByDays(item: TodoItem, deltaDays: Int, zone: ZoneId): TodoItem {
    val startMs = item.startAtMillis ?: return item
    val newStart = Instant.ofEpochMilli(startMs).atZone(zone).plusDays(deltaDays.toLong()).toInstant().toEpochMilli()
    val newEnd = item.endAtMillis?.let {
        Instant.ofEpochMilli(it).atZone(zone).plusDays(deltaDays.toLong()).toInstant().toEpochMilli()
    }
    return item.copy(
        startAtMillis = newStart,
        endAtMillis = newEnd,
        updatedAtMillis = System.currentTimeMillis(),
    )
}

private fun shiftItemByDaysAndMinutes(
    item: TodoItem,
    deltaDays: Int,
    deltaMinutes: Int,
    zone: ZoneId,
): TodoItem {
    val startMs = item.startAtMillis ?: return item
    val newStartZdt = Instant.ofEpochMilli(startMs).atZone(zone)
        .plusDays(deltaDays.toLong())
        .plusMinutes(deltaMinutes.toLong())
    val newEndMs = item.endAtMillis?.let {
        Instant.ofEpochMilli(it).atZone(zone)
            .plusDays(deltaDays.toLong())
            .plusMinutes(deltaMinutes.toLong())
            .toInstant()
            .toEpochMilli()
    }
    return item.copy(
        startAtMillis = newStartZdt.toInstant().toEpochMilli(),
        endAtMillis = newEndMs,
        updatedAtMillis = System.currentTimeMillis(),
    )
}

private fun resizeItemStartByDays(item: TodoItem, deltaDays: Int, zone: ZoneId): TodoItem {
    val startMs = item.startAtMillis ?: return item
    val endMs = item.endAtMillis ?: startMs
    val newStart = Instant.ofEpochMilli(startMs).atZone(zone).plusDays(deltaDays.toLong()).toInstant().toEpochMilli()
    val clampedStart = newStart.coerceAtMost(endMs)
    return item.copy(
        startAtMillis = clampedStart,
        endAtMillis = endMs,
        isRangeMode = endMs > clampedStart,
        updatedAtMillis = System.currentTimeMillis(),
    )
}

private fun resizeItemEndByDays(item: TodoItem, deltaDays: Int, zone: ZoneId): TodoItem {
    val startMs = item.startAtMillis ?: return item
    val endMs = item.endAtMillis ?: startMs
    val newEnd = Instant.ofEpochMilli(endMs).atZone(zone).plusDays(deltaDays.toLong()).toInstant().toEpochMilli()
    val clampedEnd = newEnd.coerceAtLeast(startMs)
    return item.copy(
        startAtMillis = startMs,
        endAtMillis = clampedEnd,
        isRangeMode = clampedEnd > startMs,
        updatedAtMillis = System.currentTimeMillis(),
    )
}

private fun resizeTimedStartByMinutes(item: TodoItem, deltaMinutes: Int): TodoItem {
    val startMs = item.startAtMillis ?: return item
    val minDurMs = MIN_TIMED_DURATION_MINUTES * 60_000L
    val endMs = (item.endAtMillis ?: (startMs + minDurMs)).coerceAtLeast(startMs + minDurMs)
    val newStart = (startMs + deltaMinutes * 60_000L).coerceAtMost(endMs - minDurMs)
    return item.copy(
        startAtMillis = newStart,
        endAtMillis = endMs,
        isRangeMode = true,
        updatedAtMillis = System.currentTimeMillis(),
    )
}

private fun resizeTimedEndByMinutes(item: TodoItem, deltaMinutes: Int): TodoItem {
    val startMs = item.startAtMillis ?: return item
    val minDurMs = MIN_TIMED_DURATION_MINUTES * 60_000L
    val endMs = (item.endAtMillis ?: (startMs + minDurMs)).coerceAtLeast(startMs + minDurMs)
    val newEnd = (endMs + deltaMinutes * 60_000L).coerceAtLeast(startMs + minDurMs)
    return item.copy(
        startAtMillis = startMs,
        endAtMillis = newEnd,
        isRangeMode = true,
        updatedAtMillis = System.currentTimeMillis(),
    )
}

private fun timeValidationMessage(reason: TimeValidationResult): String = when (reason) {
    is TimeValidationResult.InvalidOrder -> "开始时间不能晚于结束时间"
    is TimeValidationResult.StartsBeforeParent -> "子任务开始时间不能早于父任务时间"
    is TimeValidationResult.EndsAfterParent -> "子任务结束时间不能晚于父任务时间"
    is TimeValidationResult.ParentShrinkConflict -> "缩短时间后与现有子任务时间冲突"
    TimeValidationResult.Valid -> ""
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
