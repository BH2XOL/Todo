package com.bh2xol.todo.feature.pomodoro

import android.content.Context
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material.icons.outlined.VolumeOff
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.Button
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bh2xol.todo.core.i18n.LocalI18n
import com.bh2xol.todo.core.i18n.tr
import com.bh2xol.todo.core.model.FolderKind
import com.bh2xol.todo.core.model.PomodoroSession
import com.bh2xol.todo.core.model.TimeConstraintValidator
import com.bh2xol.todo.core.model.TodoFolder
import com.bh2xol.todo.core.model.TodoItem
import com.bh2xol.todo.core.theme.accessibleAccentColor
import com.bh2xol.todo.core.ui.AppAlertDialog
import com.bh2xol.todo.core.ui.AppPageHeader
import com.bh2xol.todo.core.ui.AppSoftBadge
import com.bh2xol.todo.core.ui.AppSpacing
import com.bh2xol.todo.core.ui.LocalIsCompactPhone
import com.bh2xol.todo.core.ui.cardSurfaceColor
import com.bh2xol.todo.feature.rail.PriorityFlagIcon
import kotlinx.coroutines.delay
import java.time.LocalDate

private const val POMODORO_PREFS_NAME = "todo_pomodoro_prefs"
private const val KEY_ENABLE_SOUND = "enable_sound"
private const val KEY_ENABLE_VIBRATION = "enable_vibration"
private const val KEY_FOCUS_MINUTES = "focus_minutes"
private const val KEY_SHORT_BREAK_MINUTES = "short_break_minutes"
private const val KEY_LONG_BREAK_MINUTES = "long_break_minutes"
private const val KEY_CYCLES_LONG_BREAK = "cycles_long_break"

/**
 * Serene, minimalist Pomodoro Focus Mode screen backed by an app-level [PomodoroTimerController]
 * so switching tabs never interrupts a running focus session.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PomodoroScreen(
    controller: PomodoroTimerController,
    allItems: List<TodoItem>,
    sessions: List<PomodoroSession>,
    onSessionCompleted: (PomodoroSession) -> Unit,
    modifier: Modifier = Modifier,
    folders: List<TodoFolder> = emptyList(),
) {
    val context = LocalContext.current
    val prefs = remember(context) {
        context.getSharedPreferences(POMODORO_PREFS_NAME, Context.MODE_PRIVATE)
    }

    LaunchedEffect(prefs) {
        if (prefs.contains(KEY_FOCUS_MINUTES) || prefs.contains(KEY_SHORT_BREAK_MINUTES) || prefs.contains(KEY_LONG_BREAK_MINUTES)) {
            controller.updateDurations(
                focus = prefs.getInt(KEY_FOCUS_MINUTES, controller.focusMinutes),
                shortBreak = prefs.getInt(KEY_SHORT_BREAK_MINUTES, controller.shortBreakMinutes),
                longBreak = prefs.getInt(KEY_LONG_BREAK_MINUTES, controller.longBreakMinutes),
                cycles = prefs.getInt(KEY_CYCLES_LONG_BREAK, controller.cyclesBeforeLongBreak),
            )
        }
    }

    var showTaskPicker by remember { mutableStateOf(false) }
    var showDurationSettings by remember { mutableStateOf(false) }
    var showStats by remember { mutableStateOf(false) }
    var enableSound by remember(prefs) { mutableStateOf(prefs.getBoolean(KEY_ENABLE_SOUND, true)) }
    var enableVibration by remember(prefs) { mutableStateOf(prefs.getBoolean(KEY_ENABLE_VIBRATION, true)) }

    val activeTasks = remember(allItems) { allItems.filter { !it.status.isDoneOrAbandoned } }
    val linkedTask = remember(activeTasks, allItems, controller.linkedTaskId) {
        activeTasks.firstOrNull { it.id == controller.linkedTaskId }
            ?: allItems.firstOrNull { it.id == controller.linkedTaskId }
    }

    LaunchedEffect(controller.isRunning) {
        while (controller.isRunning) {
            delay(500L)
            controller.tick(System.currentTimeMillis())?.let(onSessionCompleted)
        }
    }

    var handledEventId by remember { mutableLongStateOf(controller.completionEventId) }
    LaunchedEffect(controller.completionEventId) {
        val eventId = controller.completionEventId
        if (eventId > 0L && eventId != handledEventId) {
            handledEventId = eventId
            PomodoroAlertPlayer.playCompletionAlert(
                context = context,
                enableSound = enableSound,
                enableVibration = enableVibration,
            )
        }
    }

    val totalSeconds = controller.phaseDurationSeconds().coerceAtLeast(1)
    val targetFraction = (controller.remainingSeconds.toFloat() / totalSeconds.toFloat()).coerceIn(0f, 1f)
    val sweepFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = tween(durationMillis = 320),
        label = "pomodoro_ring_sweep",
    )

    val phaseAccent = when (controller.currentPhase) {
        PomodoroPhase.FOCUS -> MaterialTheme.colorScheme.primary
        PomodoroPhase.SHORT_BREAK -> accessibleAccentColor(0xFF006A6A)
        PomodoroPhase.LONG_BREAK -> accessibleAccentColor(0xFF1E8E3E)
    }

    val focusLabel = tr("pomodoro.phase_focus", "专注")
    val shortBreakLabel = tr("pomodoro.phase_short_break", "短休息")
    val longBreakLabel = tr("pomodoro.phase_long_break", "长休息")
    val currentPhaseLabel = when (controller.currentPhase) {
        PomodoroPhase.FOCUS -> focusLabel
        PomodoroPhase.SHORT_BREAK -> shortBreakLabel
        PomodoroPhase.LONG_BREAK -> longBreakLabel
    }

    val isEnglish = LocalI18n.current.pack?.locale?.startsWith("en", ignoreCase = true) == true
    val soundLabel = tr("pomodoro.sound", if (isEnglish) "Sound" else "提示音")
    val vibrationLabel = tr("pomodoro.vibration", if (isEnglish) "Vibration" else "震动")

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isCompactPhone = LocalIsCompactPhone.current || maxWidth < 600.dp
        val isShortScreen = maxHeight < 640.dp
        val pagePad = if (isCompactPhone) AppSpacing.pagePadPhone else AppSpacing.pagePadPad
        val ringSize = if (isCompactPhone || isShortScreen) 216.dp else 260.dp
        val timerFontSize = if (isCompactPhone || isShortScreen) 44.sp else 52.sp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = pagePad, vertical = if (isShortScreen) AppSpacing.md else pagePad),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            AppPageHeader(
                title = tr("pomodoro.title", "专注"),
                hideTitleOnCompactPhone = true,
                actions = {
                    IconButton(
                        onClick = { showDurationSettings = true },
                        enabled = !controller.isRunning,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Tune,
                            contentDescription = "自定义时长",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = { showStats = true }) {
                        Icon(
                            imageVector = Icons.Outlined.BarChart,
                            contentDescription = tr("pomodoro.stats", "专注统计"),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
            )

            Spacer(Modifier.height(AppSpacing.xs))

            // Subtle task selector pill
            Box {
                Surface(
                    onClick = { showTaskPicker = true },
                    shape = CircleShape,
                    color = cardSurfaceColor(),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                ) {
                    Row(
                        modifier = Modifier
                            .widthIn(max = 280.dp)
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.TaskAlt,
                            contentDescription = null,
                            tint = if (linkedTask != null) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = linkedTask?.title ?: tr("pomodoro.free_focus", "自由专注"),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Icon(
                            imageVector = Icons.Outlined.KeyboardArrowDown,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }

            Spacer(Modifier.height(if (isShortScreen) 12.dp else 16.dp))

            // Goodtime-style phase switcher & badge
            Row(
                modifier = Modifier.alpha(if (controller.isRunning) 0.6f else 1f),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                listOf(
                    PomodoroPhase.FOCUS to focusLabel,
                    PomodoroPhase.SHORT_BREAK to shortBreakLabel,
                    PomodoroPhase.LONG_BREAK to longBreakLabel,
                ).forEach { (phase, label) ->
                    val selected = controller.currentPhase == phase
                    val pillAccent = when (phase) {
                        PomodoroPhase.FOCUS -> MaterialTheme.colorScheme.primary
                        PomodoroPhase.SHORT_BREAK -> accessibleAccentColor(0xFF006A6A)
                        PomodoroPhase.LONG_BREAK -> accessibleAccentColor(0xFF1E8E3E)
                    }
                    Surface(
                        shape = CircleShape,
                        color = if (selected) pillAccent.copy(alpha = 0.14f) else cardSurfaceColor(),
                        border = BorderStroke(
                            1.dp,
                            if (selected) pillAccent.copy(alpha = 0.45f)
                            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                        ),
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable(enabled = !controller.isRunning) {
                                controller.selectPhase(phase)
                            },
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (selected) pillAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // 4-dot cycle progress indicator
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                for (index in 0 until controller.cyclesBeforeLongBreak) {
                    val completed = index < controller.completedFocusInCycle
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(
                                if (completed) phaseAccent
                                else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                            ),
                    )
                }
            }

            Spacer(Modifier.height(if (isShortScreen) 14.dp else 22.dp))

            // Slim circular progress ring with crisp timer display
            Box(
                modifier = Modifier.size(ringSize),
                contentAlignment = Alignment.Center,
            ) {
                val trackColor = phaseAccent.copy(alpha = 0.12f)
                Canvas(modifier = Modifier.fillMaxSize().padding(8.dp)) {
                    val stroke = 10.dp.toPx()
                    drawArc(
                        color = trackColor,
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = Stroke(width = stroke, cap = StrokeCap.Round),
                    )
                    if (sweepFraction > 0f) {
                        drawArc(
                            color = phaseAccent,
                            startAngle = -90f,
                            sweepAngle = 360f * sweepFraction,
                            useCenter = false,
                            style = Stroke(width = stroke, cap = StrokeCap.Round),
                        )
                    }
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    val mins = controller.remainingSeconds / 60
                    val secs = controller.remainingSeconds % 60
                    Text(
                        text = "%02d:%02d".format(mins, secs),
                        fontSize = timerFontSize,
                        fontWeight = FontWeight.Light,
                        letterSpacing = 1.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.displayMedium.copy(
                            fontFeatureSettings = "tnum",
                        ),
                    )
                    Text(
                        text = when {
                            controller.currentPhase == PomodoroPhase.FOCUS && controller.isRunning ->
                                tr("pomodoro.focusing", "专注中")
                            controller.currentPhase == PomodoroPhase.FOCUS ->
                                tr("pomodoro.ready", "准备开始")
                            else -> currentPhaseLabel
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (controller.isRunning || controller.currentPhase != PomodoroPhase.FOCUS) {
                            phaseAccent
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
            }

            Spacer(Modifier.height(if (isShortScreen) 16.dp else 24.dp))

            // Clean focus duration preset pills (active in focus phase)
            if (controller.currentPhase == PomodoroPhase.FOCUS) {
                Row(
                    modifier = Modifier.alpha(if (controller.isRunning) 0.45f else 1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    listOf(15, 25, 45, 60).forEach { mins ->
                        val selected = controller.focusMinutes == mins
                        Surface(
                            shape = CircleShape,
                            color = if (selected) {
                                phaseAccent.copy(alpha = 0.14f)
                            } else {
                                cardSurfaceColor()
                            },
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable(enabled = !controller.isRunning) {
                                    controller.selectDuration(mins)
                                },
                        ) {
                            Text(
                                text = "${mins}m",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (selected) {
                                    phaseAccent
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            )
                        }
                    }
                }

                Spacer(Modifier.height(if (isShortScreen) 16.dp else 22.dp))
            }

            // Primary Start/Pause pill button + Reset + Skip Break during breaks
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = { controller.toggleStartPause() },
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 28.dp, vertical = 12.dp),
                    modifier = Modifier.height(48.dp),
                ) {
                    Icon(
                        imageVector = if (controller.isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = when {
                            controller.isRunning -> tr("pomodoro.pause", "暂停")
                            controller.currentPhase == PomodoroPhase.FOCUS -> tr("pomodoro.start", "开始专注")
                            else -> currentPhaseLabel
                        },
                        style = MaterialTheme.typography.labelLarge,
                    )
                }

                Surface(
                    onClick = { controller.reset() },
                    shape = CircleShape,
                    color = cardSurfaceColor(),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                    modifier = Modifier.size(48.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = tr("pomodoro.reset", "重置"),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                if (controller.currentPhase != PomodoroPhase.FOCUS) {
                    Surface(
                        onClick = { controller.skipPhase() },
                        shape = CircleShape,
                        color = cardSurfaceColor(),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                        modifier = Modifier.height(48.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SkipNext,
                                contentDescription = null,
                                tint = phaseAccent,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = tr("pomodoro.skip_break", "跳过休息"),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(if (isShortScreen) 14.dp else 20.dp))

            // Sound & Vibration completion alert toggles
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PomodoroAlertToggleChip(
                    label = soundLabel,
                    icon = if (enableSound) Icons.Outlined.VolumeUp else Icons.Outlined.VolumeOff,
                    enabled = enableSound,
                    accentColor = phaseAccent,
                    onClick = {
                        val next = !enableSound
                        enableSound = next
                        prefs.edit().putBoolean(KEY_ENABLE_SOUND, next).apply()
                    },
                )
                PomodoroAlertToggleChip(
                    label = vibrationLabel,
                    icon = Icons.Outlined.Vibration,
                    enabled = enableVibration,
                    accentColor = phaseAccent,
                    onClick = {
                        val next = !enableVibration
                        enableVibration = next
                        prefs.edit().putBoolean(KEY_ENABLE_VIBRATION, next).apply()
                    },
                )
            }

            Spacer(Modifier.height(AppSpacing.md))
        }
    }

    if (showTaskPicker) {
        PomodoroTaskPickerDialog(
            folders = folders,
            allItems = activeTasks,
            selectedTaskId = controller.linkedTaskId,
            onSelectTask = { taskId ->
                controller.selectTask(taskId)
                showTaskPicker = false
            },
            onDismiss = { showTaskPicker = false },
        )
    }

    if (showDurationSettings) {
        PomodoroDurationDialog(
            initialFocus = controller.focusMinutes,
            initialShortBreak = controller.shortBreakMinutes,
            initialLongBreak = controller.longBreakMinutes,
            initialCycles = controller.cyclesBeforeLongBreak,
            onSave = { focus, shortBreak, longBreak, cycles ->
                controller.updateDurations(focus, shortBreak, longBreak, cycles)
                prefs.edit()
                    .putInt(KEY_FOCUS_MINUTES, focus)
                    .putInt(KEY_SHORT_BREAK_MINUTES, shortBreak)
                    .putInt(KEY_LONG_BREAK_MINUTES, longBreak)
                    .putInt(KEY_CYCLES_LONG_BREAK, cycles)
                    .apply()
                showDurationSettings = false
            },
            onDismiss = { showDurationSettings = false },
        )
    }

    if (showStats) {
        PomodoroStatsDialog(
            sessions = sessions,
            allItems = allItems,
            onDismiss = { showStats = false },
        )
    }
}

@Composable
private fun PomodoroTaskPickerDialog(
    folders: List<TodoFolder>,
    allItems: List<TodoItem>,
    selectedTaskId: String?,
    onSelectTask: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    val expandedFolders = remember { mutableStateMapOf<String, Boolean>() }
    val expandedRoots = remember { mutableStateMapOf<String, Boolean>() }
    val groupedByFolder = remember(allItems, folders) {
        val folderIds = folders.map { it.id }.toSet()
        val roots = allItems.filter { it.parentId == null }
        val known = folders.map { f ->
            f to TimeConstraintValidator.sortByPriority(roots.filter { it.folderId == f.id })
        }
        val orphans = roots.filter { it.folderId !in folderIds }
        if (orphans.isNotEmpty()) {
            known + (TodoFolder(id = "_other", name = "其他", kind = FolderKind.CUSTOM) to TimeConstraintValidator.sortByPriority(orphans))
        } else {
            known
        }
    }

    val todayLabel = tr("todo.today", "今天")
    val inboxLabel = tr("todo.inbox", "收集箱")

    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("选择专注任务") },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(360.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                item(key = "free_focus") {
                    val isFree = selectedTaskId == null
                    Surface(
                        onClick = { onSelectTask(null) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (isFree) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f) else Color.Transparent,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.TaskAlt,
                                contentDescription = null,
                                tint = if (isFree) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = tr("pomodoro.free_focus", "自由专注"),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (isFree) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (isFree) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }

                groupedByFolder.forEach { (folder, roots) ->
                    if (roots.isEmpty()) return@forEach
                    val folderExpanded = expandedFolders[folder.id] ?: true
                    val folderLabel = when (folder.kind) {
                        FolderKind.TODAY -> todayLabel
                        FolderKind.INBOX -> inboxLabel
                        else -> folder.name
                    }
                    item(key = "folder_${folder.id}") {
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 4.dp),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { expandedFolders[folder.id] = !folderExpanded }
                                .padding(horizontal = 6.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = if (folderExpanded) Icons.Outlined.KeyboardArrowDown else Icons.Outlined.KeyboardArrowRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp),
                            )
                            Icon(
                                imageVector = Icons.Outlined.Folder,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = folderLabel,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                            )
                            AppSoftBadge(text = "${roots.size}")
                        }
                    }

                    if (folderExpanded) {
                        roots.forEach { root ->
                            val outline = TimeConstraintValidator.buildOutline(root.id, allItems)
                            val rootExpanded = expandedRoots[root.id] ?: false
                            val rootSelected = root.id == selectedTaskId
                            item(key = "root_${root.id}") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 10.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (rootSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f) else Color.Transparent)
                                        .clickable { onSelectTask(root.id) }
                                        .padding(horizontal = 8.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    if (outline.isNotEmpty()) {
                                        Box(
                                            modifier = Modifier
                                                .size(22.dp)
                                                .clip(CircleShape)
                                                .clickable { expandedRoots[root.id] = !rootExpanded },
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                imageVector = if (rootExpanded) Icons.Outlined.KeyboardArrowDown else Icons.Outlined.KeyboardArrowRight,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        }
                                    } else {
                                        Spacer(Modifier.width(22.dp))
                                    }
                                    PriorityFlagIcon(priority = root.priority, size = 14.dp)
                                    Text(
                                        text = root.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (rootSelected) FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (rootSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (outline.isNotEmpty()) {
                                        Text(
                                            text = "${outline.size}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }

                            if (rootExpanded) {
                                items(outline, key = { "sub_${it.item.id}" }) { node ->
                                    val isSelected = node.item.id == selectedTaskId
                                    val indent = (34 + node.depth.coerceAtMost(3) * 14).dp
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = indent)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f) else Color.Transparent)
                                            .clickable { onSelectTask(node.item.id) }
                                            .padding(horizontal = 8.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            text = node.numberLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                        PriorityFlagIcon(priority = node.item.priority, size = 13.dp)
                                        Text(
                                            text = node.item.title,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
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
private fun PomodoroDurationDialog(
    initialFocus: Int,
    initialShortBreak: Int,
    initialLongBreak: Int,
    initialCycles: Int,
    onSave: (focus: Int, shortBreak: Int, longBreak: Int, cycles: Int) -> Unit,
    onDismiss: () -> Unit,
) {
    var focus by remember { mutableIntStateOf(initialFocus) }
    var shortBreak by remember { mutableIntStateOf(initialShortBreak) }
    var longBreak by remember { mutableIntStateOf(initialLongBreak) }
    var cycles by remember { mutableIntStateOf(initialCycles) }

    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("自定义专注时长") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                DurationStepperRow(
                    label = "专注时长",
                    valueText = "$focus 分钟",
                    onDecrement = { if (focus > 5) focus -= 5 else if (focus > 1) focus -= 1 },
                    onIncrement = { if (focus < 180) focus = (focus + 5).coerceAtMost(180) },
                )
                DurationStepperRow(
                    label = "短休息",
                    valueText = "$shortBreak 分钟",
                    onDecrement = { if (shortBreak > 1) shortBreak -= 1 },
                    onIncrement = { if (shortBreak < 60) shortBreak += 1 },
                )
                DurationStepperRow(
                    label = "长休息",
                    valueText = "$longBreak 分钟",
                    onDecrement = { if (longBreak > 5) longBreak -= 5 else if (longBreak > 1) longBreak -= 1 },
                    onIncrement = { if (longBreak < 90) longBreak = (longBreak + 5).coerceAtMost(90) },
                )
                DurationStepperRow(
                    label = "长休息间隔",
                    valueText = "$cycles 轮专注",
                    onDecrement = { if (cycles > 1) cycles -= 1 },
                    onIncrement = { if (cycles < 10) cycles += 1 },
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(focus, shortBreak, longBreak, cycles) }) {
                Text(tr("action.save", "保存"))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(tr("action.cancel", "取消"))
            }
        },
    )
}

@Composable
private fun DurationStepperRow(
    label: String,
    valueText: String,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Surface(
                onClick = onDecrement,
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.size(30.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Remove, contentDescription = null, modifier = Modifier.size(16.dp))
                }
            }
            Text(
                text = valueText,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.widthIn(min = 66.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
            Surface(
                onClick = onIncrement,
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.size(30.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

@Composable
private fun PomodoroAlertToggleChip(
    label: String,
    icon: ImageVector,
    enabled: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (enabled) accentColor.copy(alpha = 0.12f) else cardSurfaceColor(),
        border = BorderStroke(
            1.dp,
            if (enabled) accentColor.copy(alpha = 0.35f)
            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
        ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (enabled) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (enabled) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
private fun PomodoroStatsDialog(
    sessions: List<PomodoroSession>,
    allItems: List<TodoItem>,
    onDismiss: () -> Unit,
) {
    val today = remember { LocalDate.now() }
    var granularity by remember { mutableStateOf(TrendGranularity.WEEK) }
    val heatmap = remember(sessions, today.year) { PomodoroStats.yearlyHeatmap(today.year, sessions) }
    val bars = remember(granularity, sessions) { PomodoroStats.trendBars(granularity, sessions, today) }
    val taskSummaries = remember(sessions, allItems) { PomodoroStats.summarizeByTask(sessions, allItems) }

    val todayMinutes = heatmap[today] ?: 0
    val monthMinutes = remember(heatmap, today) {
        heatmap.entries
            .filter { it.key.year == today.year && it.key.month == today.month }
            .sumOf { it.value }
    }
    val yearMinutes = remember(heatmap) { heatmap.values.sum() }

    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = tr("pomodoro.stats", "专注统计"),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )
        },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(430.dp),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.lg),
            ) {
                // 3-column summary cards
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                    ) {
                        StatMiniCard(
                            label = tr("date.today", "今天"),
                            value = "${todayMinutes}m",
                            modifier = Modifier.weight(1f),
                        )
                        StatMiniCard(
                            label = tr("calendar.month", "月"),
                            value = "${monthMinutes}m",
                            modifier = Modifier.weight(1f),
                        )
                        StatMiniCard(
                            label = tr("calendar.year", "年"),
                            value = "${yearMinutes}m",
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                // Crisp annual heatmap
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
                        Text(
                            text = "${today.year}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.small,
                            color = cardSurfaceColor(),
                        ) {
                            Box(modifier = Modifier.padding(AppSpacing.md)) {
                                AnnualHeatmapGrid(year = today.year, dayMinutes = heatmap)
                            }
                        }
                    }
                }

                // Trend bar chart
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = tr("pomodoro.stats", "专注统计"),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            SingleChoiceSegmentedButtonRow {
                                listOf(
                                    TrendGranularity.WEEK to tr("calendar.week", "周"),
                                    TrendGranularity.MONTH to tr("calendar.month", "月"),
                                    TrendGranularity.YEAR to tr("calendar.year", "年"),
                                ).forEachIndexed { i, (g, label) ->
                                    SegmentedButton(
                                        selected = granularity == g,
                                        onClick = { granularity = g },
                                        shape = SegmentedButtonDefaults.itemShape(i, 3),
                                    ) {
                                        Text(label, style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.small,
                            color = cardSurfaceColor(),
                        ) {
                            Box(modifier = Modifier.padding(AppSpacing.md)) {
                                TrendBarChart(bars = bars)
                            }
                        }
                    }
                }

                // Task focus breakdown
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                    ) {
                        Text(
                            text = tr("nav.todo", "待办"),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        AppSoftBadge(text = "${sessions.size}")
                    }
                }

                if (taskSummaries.isEmpty()) {
                    item {
                        Text(
                            text = tr("pomodoro.empty", "暂无专注记录"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                        )
                    }
                } else {
                    items(taskSummaries) { summary ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.small,
                            color = cardSurfaceColor(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = summary.title,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Spacer(Modifier.width(AppSpacing.sm))
                                Text(
                                    text = "${summary.totalMinutes}m · ${summary.sessionCount}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                }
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
private fun StatMiniCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.small,
        color = cardSurfaceColor(),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun AnnualHeatmapGrid(
    year: Int,
    dayMinutes: Map<LocalDate, Int>,
) {
    val start = LocalDate.of(year, 1, 1)
    val totalDays = start.lengthOfYear()
    val weeks = (totalDays + 6) / 7
    val primary = MaterialTheme.colorScheme.primary
    val emptyBg = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.7f)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        for (w in 0 until weeks) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                for (d in 0 until 7) {
                    val dayIdx = w * 7 + d
                    if (dayIdx < totalDays) {
                        val date = start.plusDays(dayIdx.toLong())
                        val mins = dayMinutes[date] ?: 0
                        val color = when {
                            mins == 0 -> emptyBg
                            mins < 30 -> primary.copy(alpha = 0.30f)
                            mins < 90 -> primary.copy(alpha = 0.62f)
                            else -> primary
                        }
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(color),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TrendBarChart(bars: List<TrendBarPoint>) {
    val maxVal = (bars.maxOfOrNull { it.minutes } ?: 0).coerceAtLeast(1)
    val primary = MaterialTheme.colorScheme.primary
    val emptyBar = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.7f)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(112.dp)
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        bars.forEach { bar ->
            val ratio = (bar.minutes.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Bottom,
                modifier = Modifier.width(24.dp),
            ) {
                if (bar.minutes > 0) {
                    Text(
                        text = "${bar.minutes}",
                        fontSize = 9.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(2.dp))
                }
                Box(
                    modifier = Modifier
                        .width(12.dp)
                        .height((68f * ratio).coerceAtLeast(4f).dp)
                        .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                        .background(if (bar.minutes > 0) primary else emptyBar),
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = bar.label,
                    fontSize = 9.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}
