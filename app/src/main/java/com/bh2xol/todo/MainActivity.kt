package com.bh2xol.todo

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.bh2xol.todo.core.db.TodoDatabaseHelper
import com.bh2xol.todo.core.db.TodoRepository
import com.bh2xol.todo.core.i18n.I18nManager
import com.bh2xol.todo.core.i18n.I18nState
import com.bh2xol.todo.core.i18n.LocalI18n
import com.bh2xol.todo.core.model.CountdownItem
import com.bh2xol.todo.core.model.DefaultParentPalette
import com.bh2xol.todo.core.model.FolderKind
import com.bh2xol.todo.core.model.HabitItem
import com.bh2xol.todo.core.model.HabitLog
import com.bh2xol.todo.core.model.NavModule
import com.bh2xol.todo.core.model.PomodoroSession
import com.bh2xol.todo.core.model.TaskStatus
import com.bh2xol.todo.core.model.TimeConstraintValidator
import com.bh2xol.todo.core.model.TodoFolder
import com.bh2xol.todo.core.model.TodoItem
import com.bh2xol.todo.core.model.TrashedTaskEntry
import com.bh2xol.todo.core.notify.ReminderScheduler
import com.bh2xol.todo.core.plugin.PluginManager
import com.bh2xol.todo.core.plugin.PluginRuntime
import com.bh2xol.todo.core.settings.AppSettingsStore
import com.bh2xol.todo.core.settings.TimeZoneRolloverPreference
import com.bh2xol.todo.core.theme.ThemeBackgroundContainer
import com.bh2xol.todo.core.theme.ThemeStore
import com.bh2xol.todo.core.theme.TodoAppTheme
import com.bh2xol.todo.core.ui.AppTimeFormatter
import com.bh2xol.todo.core.ui.LocalAppSnackbarHostState
import com.bh2xol.todo.core.ui.LocalIsCompactPhone
import com.bh2xol.todo.feature.assistant.AssistantConfigStore
import com.bh2xol.todo.feature.assistant.AssistantScreen
import com.bh2xol.todo.feature.assistant.AssistantSession
import com.bh2xol.todo.feature.assistant.AssistantSessionStore
import com.bh2xol.todo.feature.assistant.ChatMessage
import com.bh2xol.todo.feature.calendar.CalendarScreen
import com.bh2xol.todo.feature.calendar.HolidayBadge
import com.bh2xol.todo.feature.calendar.SystemHolidayProvider
import com.bh2xol.todo.feature.countdown.CountdownScreen
import com.bh2xol.todo.feature.habit.HabitScreen
import com.bh2xol.todo.feature.pomodoro.PomodoroScreen
import com.bh2xol.todo.feature.pomodoro.PomodoroTimerController
import com.bh2xol.todo.feature.quadrant.QuadrantScreen
import com.bh2xol.todo.feature.rail.LeftNavigationRail
import com.bh2xol.todo.feature.rail.NavModuleIcon
import com.bh2xol.todo.feature.rail.RailLayoutFilter
import com.bh2xol.todo.feature.search.SearchScreen
import com.bh2xol.todo.feature.settings.ImportKind
import com.bh2xol.todo.feature.settings.SettingsScreen
import com.bh2xol.todo.feature.todo.TodoDirectoryPane
import com.bh2xol.todo.feature.todo.TodoWorkspaceContent
import com.bh2xol.todo.feature.todo.TrashScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.UUID

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TodoRootApp()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodoRootApp() {
    val ctx = LocalContext.current
    val appCtx = ctx.applicationContext
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val repository = remember { TodoRepository(TodoDatabaseHelper(appCtx)) }
    val settingsStore = remember { AppSettingsStore(appCtx) }
    val i18n = remember { I18nManager(appCtx) }
    val themeStore = remember { ThemeStore(appCtx) }
    val pluginManager = remember { PluginManager(appCtx) }
    val assistantStore = remember { AssistantConfigStore(appCtx) }
    val assistantSessionStore = remember { AssistantSessionStore(appCtx) }

    var settings by remember { mutableStateOf(settingsStore.load()) }
    var activePack by remember { mutableStateOf(i18n.currentPack()) }
    var savedThemes by remember { mutableStateOf(themeStore.listThemes()) }
    var themePack by remember { mutableStateOf(themeStore.loadActiveTheme()) }
    var darkMode by remember { mutableStateOf(themeStore.darkMode) }
    var dynamicColor by remember { mutableStateOf(themeStore.useDynamicColor) }
    var plugins by remember { mutableStateOf(pluginManager.listPlugins()) }

    var dataVersion by remember { mutableIntStateOf(0) }
    var folders by remember { mutableStateOf<List<TodoFolder>>(emptyList()) }
    var allItems by remember { mutableStateOf<List<TodoItem>>(emptyList()) }
    var pomodoroSessions by remember { mutableStateOf<List<PomodoroSession>>(emptyList()) }
    var habits by remember { mutableStateOf<List<HabitItem>>(emptyList()) }
    var habitLogs by remember { mutableStateOf<List<HabitLog>>(emptyList()) }
    var countdowns by remember { mutableStateOf<List<CountdownItem>>(emptyList()) }
    var trashedEntries by remember { mutableStateOf<List<TrashedTaskEntry>>(emptyList()) }

    // Configuration-change-safe navigation state
    var selectedModuleName by rememberSaveable { mutableStateOf(NavModule.TODO.name) }
    val selectedModule = runCatching { NavModule.valueOf(selectedModuleName) }.getOrDefault(NavModule.TODO)
    fun setSelectedModule(module: NavModule) {
        selectedModuleName = module.name
    }

    var selectedFolderId by rememberSaveable { mutableStateOf(TodoFolder.ID_INBOX) }
    var selectedTodoRootId by rememberSaveable { mutableStateOf<String?>(null) }

    // Lifted long-lived state (survives tab switching & persisted across restarts)
    val pomodoroController = remember { PomodoroTimerController() }
    var assistantSessions by remember { mutableStateOf(assistantSessionStore.loadSessions()) }
    var activeAssistantSessionId by remember {
        val loaded = assistantSessions
        val savedId = assistantSessionStore.activeSessionId
        val initialId = loaded.firstOrNull { it.id == savedId }?.id ?: loaded.first().id
        mutableStateOf(initialId)
    }
    var assistantDraftInput by remember { mutableStateOf("") }
    val assistantMessages = remember {
        mutableStateListOf<ChatMessage>().apply {
            val initial = assistantSessions.firstOrNull { it.id == activeAssistantSessionId }
            if (initial != null) addAll(initial.messages)
        }
    }

    fun persistAssistantSessions(updated: List<AssistantSession>, activeId: String) {
        assistantSessions = updated
        activeAssistantSessionId = activeId
        assistantSessionStore.saveSessions(updated, activeId)
    }

    fun switchAssistantSession(targetId: String) {
        val target = assistantSessions.firstOrNull { it.id == targetId } ?: return
        activeAssistantSessionId = target.id
        assistantSessionStore.activeSessionId = target.id
        assistantMessages.clear()
        assistantMessages.addAll(target.messages)
    }

    fun createNewAssistantSession() {
        val current = assistantSessions.firstOrNull { it.id == activeAssistantSessionId }
        if (current != null && current.messages.isEmpty() && assistantMessages.isEmpty()) return
        val newSession = AssistantSession()
        val updated = listOf(newSession) + assistantSessions
        assistantMessages.clear()
        persistAssistantSessions(updated, newSession.id)
    }

    fun syncActiveSessionMessages(latest: List<ChatMessage>) {
        val now = System.currentTimeMillis()
        val autoTitle = latest.firstOrNull { it.role == "user" }?.content?.trim()?.take(18)
        val exists = assistantSessions.any { it.id == activeAssistantSessionId }
        val updated = if (exists) {
            assistantSessions.map { s ->
                if (s.id != activeAssistantSessionId) s
                else s.copy(
                    title = if (s.title == "新对话" && !autoTitle.isNullOrBlank()) autoTitle else s.title,
                    messages = latest,
                    updatedAtMillis = now,
                )
            }
        } else {
            listOf(
                AssistantSession(
                    id = activeAssistantSessionId,
                    title = autoTitle?.ifBlank { "新对话" } ?: "新对话",
                    messages = latest,
                    updatedAtMillis = now,
                )
            ) + assistantSessions
        }
        persistAssistantSessions(updated, activeAssistantSessionId)
    }

    var activeImportKind by remember { mutableStateOf<ImportKind?>(null) }
    var pendingAttachmentTarget by remember { mutableStateOf<TodoItem?>(null) }
    var hasCalendarPermission by remember {
        mutableStateOf(SystemHolidayProvider.hasCalendarPermission(appCtx))
    }
    var holidayYearRange by remember {
        val y = LocalDate.now().year
        mutableStateOf((y - 1)..(y + 1))
    }
    var holidayBadges by remember {
        mutableStateOf(
            SystemHolidayProvider.loadCachedPublicHolidays(
                context = appCtx,
                startYear = holidayYearRange.first,
                endYear = holidayYearRange.last,
            )
        )
    }

    fun showToast(msg: String) {
        scope.launch { snackbarHostState.showSnackbar(msg) }
    }

    fun refreshSystemHolidays(
        targetYear: Int? = null,
        forceNetworkRefresh: Boolean = false,
        showFeedback: Boolean = false,
    ) {
        val expanded = if (targetYear != null) {
            minOf(holidayYearRange.first, targetYear - 1)..maxOf(holidayYearRange.last, targetYear + 1)
        } else {
            holidayYearRange
        }
        holidayYearRange = expanded
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                SystemHolidayProvider.loadCombinedHolidays(
                    context = appCtx,
                    startYear = expanded.first,
                    endYear = expanded.last,
                    forceNetworkRefresh = forceNetworkRefresh,
                )
            }
            hasCalendarPermission = res.hasCalendarPermission
            holidayBadges = res.badges
            if (showFeedback) {
                showToast(
                    when {
                        res.badges.isNotEmpty() && res.fromSystemCalendarCount > 0 ->
                            "已同步系统日历与法定节假日（共 ${res.badges.size} 天休/班）"
                        res.badges.isNotEmpty() ->
                            "已抓取法定节假日与调休（共 ${res.badges.size} 天休/班）"
                        else ->
                            "暂未获取到法定节假日数据，请检查网络连接或系统日历"
                    }
                )
            }
        }
    }

    LaunchedEffect(settings.showHolidayBadges, hasCalendarPermission) {
        if (settings.showHolidayBadges) {
            refreshSystemHolidays()
        }
    }

    // Async database snapshot loading on IO dispatcher
    LaunchedEffect(dataVersion) {
        val snapshot = withContext(Dispatchers.IO) {
            DbSnapshot(
                folders = repository.listFolders(),
                items = repository.listAllItems(),
                sessions = repository.listPomodoroSessions(),
                habits = repository.listHabits(),
                habitLogs = repository.listHabitLogs(),
                countdowns = repository.listCountdowns(),
                trashed = repository.listTrashedEntries(),
            )
        }
        folders = snapshot.folders
        allItems = snapshot.items
        pomodoroSessions = snapshot.sessions
        habits = snapshot.habits
        habitLogs = snapshot.habitLogs
        countdowns = snapshot.countdowns
        trashedEntries = snapshot.trashed
    }

    fun runRepeatingRollover() {
        scope.launch(Dispatchers.IO) {
            val zone = if (settings.timeZoneMode == TimeZoneRolloverPreference.CUSTOM) {
                runCatching { ZoneId.of(settings.customZoneId) }.getOrDefault(ZoneId.systemDefault())
            } else {
                ZoneId.systemDefault()
            }
            val now = LocalDateTime.now(zone)
            val effectiveDate = if (settings.timeZoneMode == TimeZoneRolloverPreference.CUSTOM && now.hour < settings.customRolloverHour) {
                now.toLocalDate().minusDays(1)
            } else {
                now.toLocalDate()
            }
            if (repository.rolloverRepeatingTasks(effectiveDate, zone) > 0) {
                withContext(Dispatchers.Main) { dataVersion++ }
            }
        }
    }

    // Check repeating task rollover on launch and every resume
    DisposableEffect(lifecycleOwner, settings.timeZoneMode, settings.customZoneId, settings.customRolloverHour) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                runRepeatingRollover()
                val permNow = SystemHolidayProvider.hasCalendarPermission(appCtx)
                if (permNow != hasCalendarPermission) {
                    hasCalendarPermission = permNow
                }
                if (permNow && settings.showHolidayBadges) {
                    refreshSystemHolidays()
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Android 13+ notification runtime permission
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) {
            showToast("未授予通知权限，定时提醒可能无法弹出")
        }
    }

    val calendarPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCalendarPermission = granted
        if (granted) {
            refreshSystemHolidays(showFeedback = true)
        } else {
            showToast("未授予日历读取权限，可在系统设置或日历显示选项中开启")
        }
    }

    fun ensureNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && settings.enableLocalReminders) {
            val granted = ContextCompat.checkSelfPermission(
                ctx,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    fun refreshDataAndScheduleReminders(dispatchPluginEvent: String? = null, eventPayload: JSONObject? = null) {
        dataVersion++
        scope.launch(Dispatchers.IO) {
            val latestItems = repository.listAllItems()
            ReminderScheduler.rescheduleAll(appCtx, latestItems, settings.enableLocalReminders)
            if (dispatchPluginEvent != null && eventPayload != null) {
                PluginRuntime.dispatchEvent(plugins, dispatchPluginEvent, eventPayload)
            }
        }
        if (settings.enableLocalReminders) {
            ensureNotificationPermissionIfNeeded()
        }
    }

    // Export JSON backup launcher
    val exportBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    runCatching {
                        val json = repository.exportBackupJson()
                        ctx.contentResolver.openOutputStream(uri)?.use { os ->
                            os.write(json.toByteArray(Charsets.UTF_8))
                        } ?: error("无法写入目标文件")
                    }
                }
                res.onSuccess { showToast("本地备份已导出") }
                    .onFailure { err -> showToast("导出失败：${err.message}") }
            }
        }
    }

    // Import JSON backup launcher
    val importBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    runCatching {
                        val raw = ctx.contentResolver.openInputStream(uri)
                            ?.bufferedReader(Charsets.UTF_8)
                            ?.use { it.readText() }
                            ?: error("无法读取备份文件")
                        repository.importBackupJson(raw).getOrThrow()
                    }
                }
                res.onSuccess { summary ->
                    selectedTodoRootId = null
                    refreshDataAndScheduleReminders()
                    showToast("已恢复 ${summary.items} 条任务、${summary.habits} 个习惯、${summary.countdowns} 个纪念日")
                }.onFailure { err ->
                    showToast("备份恢复失败：${err.message}")
                }
            }
        }
    }

    // Export i18n JSON template launcher
    val exportLangLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    runCatching {
                        ctx.contentResolver.openOutputStream(uri)?.use { os ->
                            os.write(i18n.exportDefaultTemplate().toByteArray(Charsets.UTF_8))
                        } ?: error("无法写入文件")
                    }
                }
                res.onSuccess { showToast("语言示例已导出") }
                    .onFailure { err -> showToast("导出失败：${err.message}") }
            }
        }
    }

    // Import launcher for Theme (.zip), Plugin (.zip), Language (.json)
    val importFileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        val kind = activeImportKind ?: return@rememberLauncherForActivityResult
        activeImportKind = null
        if (uri == null) return@rememberLauncherForActivityResult

        scope.launch {
            when (kind) {
                ImportKind.THEME_ZIP -> {
                    val res = withContext(Dispatchers.IO) {
                        ctx.contentResolver.openInputStream(uri)?.use { stream ->
                            themeStore.importThemeZip(stream)
                        } ?: Result.failure(IllegalStateException("无法读取主题包"))
                    }
                    res.onSuccess { imported ->
                        savedThemes = themeStore.listThemes()
                        themePack = imported
                        showToast("已应用主题「${imported.name}」")
                    }.onFailure { e ->
                        showToast("主题导入失败：${e.message}")
                    }
                }
                ImportKind.PLUGIN_ZIP -> {
                    val res = withContext(Dispatchers.IO) {
                        ctx.contentResolver.openInputStream(uri)?.use { stream ->
                            pluginManager.importPluginZip(stream)
                        } ?: Result.failure(IllegalStateException("无法读取扩展包"))
                    }
                    res.onSuccess { m ->
                        plugins = pluginManager.listPlugins()
                        showToast("已安装扩展「${m.name}」")
                    }.onFailure { e ->
                        showToast("扩展导入失败：${e.message}")
                    }
                }
                ImportKind.LANGUAGE_JSON -> {
                    val res = withContext(Dispatchers.IO) {
                        ctx.contentResolver.openInputStream(uri)?.use { stream ->
                            val raw = stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                            i18n.importCustomPack(raw)
                        } ?: Result.failure(IllegalStateException("无法读取语言包"))
                    }
                    res.onSuccess { p ->
                        activePack = p
                        showToast("已切换语言「${p.displayName}」")
                    }.onFailure { e ->
                        showToast("语言包解析失败：${e.message}")
                    }
                }
            }
        }
    }

    // SAF real attachment picker
    val attachmentPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        val target = pendingAttachmentTarget
        pendingAttachmentTarget = null
        if (uri == null || target == null) return@rememberLauncherForActivityResult

        runCatching {
            ctx.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        }
        val displayName = resolveDocumentDisplayName(ctx, uri)
        val entry = "$displayName|$uri"
        if (entry !in target.attachments) {
            scope.launch {
                withContext(Dispatchers.IO) {
                    repository.saveItem(
                        target.copy(
                            attachments = target.attachments + entry,
                            updatedAtMillis = System.currentTimeMillis(),
                        )
                    )
                }
                refreshDataAndScheduleReminders()
                showToast("已添加附件「$displayName」")
            }
        }
    }

    fun openAttachment(entry: String) {
        val uriStr = entry.substringAfter("|", entry)
        runCatching {
            val viewIntent = Intent(Intent.ACTION_VIEW, Uri.parse(uriStr)).apply {
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            ctx.startActivity(Intent.createChooser(viewIntent, "打开附件"))
        }.onFailure {
            showToast("无法打开此附件，文件可能已移动")
        }
    }

    fun shareImageFile(file: File) {
        runCatching {
            val contentUri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", file)
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, contentUri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            ctx.startActivity(Intent.createChooser(shareIntent, "分享卡片图片"))
        }.onFailure { err ->
            showToast("分享图片失败：${err.message}")
        }
    }

    fun openItemInTodo(item: TodoItem) {
        val byId = allItems.associateBy { it.id }
        val rootId = TimeConstraintValidator.findRootId(item.id, byId)
        val rootItem = byId[rootId] ?: item
        selectedFolderId = rootItem.folderId
        selectedTodoRootId = rootId
        setSelectedModule(NavModule.TODO)
    }

    val dayOfMonth = LocalDate.now().dayOfMonth
    val firstDayOfWeek = settings.weekStart.resolveDayOfWeek()
    val use24Hour = AppTimeFormatter.is24Hour(ctx, settings.timeFormat)

    CompositionLocalProvider(LocalI18n provides I18nState(i18n, activePack)) {
        TodoAppTheme(themePack = themePack, darkMode = darkMode, useDynamicColor = dynamicColor) {
            ThemeBackgroundContainer {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val isWidePad = maxWidth >= 600.dp

                    CompositionLocalProvider(
                        LocalIsCompactPhone provides !isWidePad,
                        LocalAppSnackbarHostState provides snackbarHostState,
                    ) {
                        val moduleBody: @Composable (Modifier) -> Unit = { bodyMod ->
                        when (selectedModule) {
                            NavModule.TODO -> {
                                if (selectedFolderId == TodoFolder.ID_TRASH) {
                                    TrashScreen(
                                        entries = trashedEntries,
                                        use24Hour = use24Hour,
                                        isCompactPhone = !isWidePad,
                                        onRestore = { entry ->
                                            scope.launch {
                                                val ok = withContext(Dispatchers.IO) {
                                                    repository.restoreFromTrash(entry.rootDeletedId)
                                                }
                                                if (ok) {
                                                    dataVersion++
                                                    snackbarHostState.showSnackbar("已恢复「${entry.item.title}」")
                                                }
                                            }
                                        },
                                        onRestoreMany = { targets ->
                                            scope.launch {
                                                val restored = withContext(Dispatchers.IO) {
                                                    targets.count { repository.restoreFromTrash(it.rootDeletedId) }
                                                }
                                                if (restored > 0) {
                                                    dataVersion++
                                                    snackbarHostState.showSnackbar("已恢复 $restored 项任务")
                                                }
                                            }
                                        },
                                        onPermanentDelete = { entry ->
                                            scope.launch {
                                                withContext(Dispatchers.IO) {
                                                    repository.permanentlyDeleteFromTrash(entry.rootDeletedId)
                                                }
                                                dataVersion++
                                                snackbarHostState.showSnackbar("已彻底删除「${entry.item.title}」")
                                            }
                                        },
                                        onPermanentDeleteMany = { targets ->
                                            scope.launch {
                                                withContext(Dispatchers.IO) {
                                                    targets.forEach { repository.permanentlyDeleteFromTrash(it.rootDeletedId) }
                                                }
                                                dataVersion++
                                                snackbarHostState.showSnackbar("已彻底删除 ${targets.size} 项任务")
                                            }
                                        },
                                        onEmptyTrash = {
                                            scope.launch {
                                                withContext(Dispatchers.IO) {
                                                    repository.emptyTrash()
                                                }
                                                dataVersion++
                                                snackbarHostState.showSnackbar("已清空最近删除")
                                            }
                                        },
                                        modifier = bodyMod,
                                    )
                                } else {
                                    TodoWorkspaceContent(
                                    repository = repository,
                                    selectedFolderId = selectedFolderId,
                                    selectedRootId = selectedTodoRootId,
                                    onSelectRootId = { selectedTodoRootId = it },
                                    folders = folders,
                                    allItems = allItems,
                                    defaultDetailFraction = settings.defaultDetailPaneFraction,
                                    isCompactPhone = !isWidePad,
                                    firstDayOfWeek = firstDayOfWeek,
                                    use24Hour = use24Hour,
                                    onItemsChanged = {
                                        refreshDataAndScheduleReminders(
                                            dispatchPluginEvent = "task.updated",
                                            eventPayload = JSONObject().put("folderId", selectedFolderId),
                                        )
                                    },
                                    onStartPomodoro = { task ->
                                        pomodoroController.selectTask(task.id)
                                        setSelectedModule(NavModule.POMODORO)
                                    },
                                    onShareText = { text ->
                                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                            putExtra(Intent.EXTRA_TEXT, text)
                                            type = "text/plain"
                                        }
                                        ctx.startActivity(Intent.createChooser(sendIntent, "分享任务"))
                                    },
                                    onShareImageFile = { file -> shareImageFile(file) },
                                    onPickAttachment = { item ->
                                        pendingAttachmentTarget = item
                                        attachmentPickerLauncher.launch(arrayOf("*/*"))
                                    },
                                    onOpenAttachment = { entry -> openAttachment(entry) },
                                    modifier = bodyMod,
                                )
                                }
                            }
                            NavModule.CALENDAR -> CalendarScreen(
                                allItems = allItems,
                                folders = folders,
                                repository = repository,
                                firstDayOfWeek = firstDayOfWeek,
                                use24Hour = use24Hour,
                                isCompactPhone = !isWidePad,
                                showLunarCalendar = settings.showLunarCalendar,
                                showHolidayBadges = settings.showHolidayBadges,
                                holidayBadges = holidayBadges,
                                hasCalendarPermission = hasCalendarPermission,
                                onToggleLunarCalendar = { enabled ->
                                    val updated = settings.copy(showLunarCalendar = enabled)
                                    settings = updated
                                    settingsStore.save(updated)
                                },
                                onToggleHolidayBadges = { enabled ->
                                    val updated = settings.copy(showHolidayBadges = enabled)
                                    settings = updated
                                    settingsStore.save(updated)
                                    if (enabled) {
                                        refreshSystemHolidays()
                                    }
                                },
                                onRequestCalendarPermission = {
                                    calendarPermissionLauncher.launch(Manifest.permission.READ_CALENDAR)
                                },
                                onSyncSystemHolidays = {
                                    refreshSystemHolidays(forceNetworkRefresh = true, showFeedback = true)
                                },
                                onEnsureHolidayYear = { year ->
                                    if (settings.showHolidayBadges && year !in holidayYearRange) {
                                        refreshSystemHolidays(targetYear = year)
                                    }
                                },
                                onItemsChanged = {
                                    refreshDataAndScheduleReminders(
                                        dispatchPluginEvent = "task.updated",
                                        eventPayload = JSONObject().put("source", "calendar"),
                                    )
                                },
                                onOpenItem = { item -> openItemInTodo(item) },
                                modifier = bodyMod,
                            )
                            NavModule.SEARCH -> SearchScreen(
                                allItems = allItems,
                                folders = folders,
                                countdowns = countdowns,
                                onOpenItem = { item -> openItemInTodo(item) },
                                onOpenCountdown = {
                                    if (isWidePad) {
                                        setSelectedModule(NavModule.COUNTDOWN)
                                    } else {
                                        showToast("纪念日可在横屏或大屏下查看")
                                    }
                                },
                                modifier = bodyMod,
                            )
                            NavModule.QUADRANT -> QuadrantScreen(
                                allItems = allItems,
                                isCompactPhone = !isWidePad,
                                onToggleComplete = { item ->
                                    val updated = item.toggleComplete()
                                    scope.launch {
                                        withContext(Dispatchers.IO) { repository.saveItem(updated) }
                                        val ev = if (updated.status == TaskStatus.COMPLETED) "task.completed" else "task.updated"
                                        refreshDataAndScheduleReminders(
                                            dispatchPluginEvent = ev,
                                            eventPayload = JSONObject().put("id", updated.id).put("title", updated.title),
                                        )
                                    }
                                },
                                onChangePriority = { item, p ->
                                    scope.launch {
                                        withContext(Dispatchers.IO) {
                                            repository.saveItem(item.copy(priority = p, updatedAtMillis = System.currentTimeMillis()))
                                        }
                                        refreshDataAndScheduleReminders()
                                    }
                                },
                                onOpenItem = { item -> openItemInTodo(item) },
                                modifier = bodyMod,
                            )
                            NavModule.POMODORO -> PomodoroScreen(
                                controller = pomodoroController,
                                allItems = allItems,
                                folders = folders,
                                sessions = pomodoroSessions,
                                onSessionCompleted = { session ->
                                    scope.launch {
                                        withContext(Dispatchers.IO) { repository.recordPomodoro(session) }
                                        dataVersion++
                                        showToast("已完成 ${session.durationMinutes} 分钟专注")
                                    }
                                },
                                modifier = bodyMod,
                            )
                            NavModule.HABIT -> HabitScreen(
                                habits = habits,
                                logs = habitLogs,
                                onUpsertHabit = { h ->
                                    scope.launch {
                                        withContext(Dispatchers.IO) { repository.upsertHabit(h) }
                                        dataVersion++
                                    }
                                },
                                onDeleteHabit = { hid ->
                                    scope.launch {
                                        withContext(Dispatchers.IO) { repository.deleteHabit(hid) }
                                        dataVersion++
                                    }
                                },
                                onToggleDay = { hid, epochDay ->
                                    scope.launch {
                                        withContext(Dispatchers.IO) { repository.toggleHabitLog(hid, epochDay) }
                                        dataVersion++
                                    }
                                },
                                modifier = bodyMod,
                            )
                            NavModule.COUNTDOWN -> CountdownScreen(
                                countdowns = countdowns,
                                onUpsertCountdown = { cd ->
                                    scope.launch {
                                        withContext(Dispatchers.IO) { repository.upsertCountdown(cd) }
                                        dataVersion++
                                    }
                                },
                                onDeleteCountdown = { cid ->
                                    scope.launch {
                                        withContext(Dispatchers.IO) { repository.deleteCountdown(cid) }
                                        dataVersion++
                                    }
                                },
                                modifier = bodyMod,
                            )
                            NavModule.ASSISTANT -> AssistantScreen(
                                configStore = assistantStore,
                                repository = repository,
                                messages = assistantMessages,
                                onClearMessages = { createNewAssistantSession() },
                                onDataChanged = { refreshDataAndScheduleReminders() },
                                draftInput = assistantDraftInput,
                                onDraftInputChange = { assistantDraftInput = it },
                                sessions = assistantSessions,
                                activeSessionId = activeAssistantSessionId,
                                onSelectSession = { switchAssistantSession(it) },
                                onNewSession = { createNewAssistantSession() },
                                onRenameSession = { id, newTitle ->
                                    val updated = assistantSessions.map { s ->
                                        if (s.id == id) s.copy(title = newTitle, updatedAtMillis = System.currentTimeMillis()) else s
                                    }
                                    persistAssistantSessions(updated, activeAssistantSessionId)
                                },
                                onDeleteSession = { id ->
                                    val deletingActive = activeAssistantSessionId == id
                                    val remaining = assistantSessions.filterNot { it.id == id }
                                    if (remaining.isEmpty()) {
                                        val fresh = AssistantSession()
                                        assistantMessages.clear()
                                        persistAssistantSessions(listOf(fresh), fresh.id)
                                    } else {
                                        val nextActive = if (deletingActive) remaining.first().id else activeAssistantSessionId
                                        persistAssistantSessions(remaining, nextActive)
                                        if (deletingActive) {
                                            assistantMessages.clear()
                                            remaining.firstOrNull { it.id == nextActive }?.let { assistantMessages.addAll(it.messages) }
                                        }
                                    }
                                },
                                onMessagesUpdated = { syncActiveSessionMessages(it) },
                                modifier = bodyMod,
                            )
                            NavModule.SETTINGS -> SettingsScreen(
                                settings = settings,
                                i18n = i18n,
                                activePack = activePack,
                                themePack = themePack,
                                savedThemes = savedThemes,
                                darkMode = darkMode,
                                useDynamicColor = dynamicColor,
                                plugins = plugins,
                                folders = folders,
                                allItems = allItems,
                                pomodoroSessions = pomodoroSessions,
                                isCompactPhone = !isWidePad,
                                onUpdateSettings = { updated ->
                                    val reminderChanged = updated.enableLocalReminders != settings.enableLocalReminders
                                    settings = updated
                                    settingsStore.save(updated)
                                    if (reminderChanged) {
                                        refreshDataAndScheduleReminders()
                                    }
                                },
                                onSelectLocale = { locale ->
                                    i18n.setLocale(locale)
                                    activePack = i18n.currentPack()
                                },
                                onDarkModeChange = { mode ->
                                    darkMode = mode
                                    themeStore.darkMode = mode
                                },
                                onDynamicColorChange = { on ->
                                    dynamicColor = on
                                    themeStore.useDynamicColor = on
                                },
                                onRequestImportWithBackupWarning = { kind ->
                                    activeImportKind = kind
                                    val mime = if (kind == ImportKind.LANGUAGE_JSON) "application/json" else "application/zip"
                                    importFileLauncher.launch(arrayOf(mime, "*/*"))
                                },
                                onSelectTheme = { id ->
                                    themePack = themeStore.selectTheme(id)
                                    savedThemes = themeStore.listThemes()
                                    showToast("已切换主题「${themePack.name}」")
                                },
                                onDeleteTheme = { id ->
                                    val next = themeStore.deleteTheme(id)
                                    savedThemes = themeStore.listThemes()
                                    themePack = next
                                    showToast("已删除主题")
                                },
                                onResetTheme = {
                                    themeStore.resetToDefault()
                                    themePack = themeStore.loadActiveTheme()
                                    showToast("已恢复默认主题")
                                },
                                onTogglePlugin = { id, enabled ->
                                    pluginManager.setPluginEnabled(id, enabled)
                                    plugins = pluginManager.listPlugins()
                                },
                                onDisableAllPlugins = {
                                    pluginManager.disableAllPlugins()
                                    plugins = pluginManager.listPlugins()
                                    showToast("已停用全部扩展")
                                },
                                onUninstallPlugin = { id ->
                                    pluginManager.uninstallPlugin(id)
                                    plugins = pluginManager.listPlugins()
                                },
                                onToggleFolderPin = { folder ->
                                    scope.launch {
                                        withContext(Dispatchers.IO) {
                                            repository.upsertFolder(folder.copy(isPinned = !folder.isPinned))
                                        }
                                        dataVersion++
                                    }
                                },
                                onExportBackupJson = {
                                    exportBackupLauncher.launch("todo-backup-${LocalDate.now()}.json")
                                },
                                onImportBackupJson = {
                                    importBackupLauncher.launch(arrayOf("application/json", "*/*"))
                                },
                                onExportLanguageTemplate = {
                                    exportLangLauncher.launch("todo-lang-template.json")
                                },
                                onStatusMessage = { msg -> showToast(msg) },
                                hasCalendarPermission = hasCalendarPermission,
                                holidayBadgeCount = holidayBadges.size,
                                onRequestCalendarPermission = {
                                    calendarPermissionLauncher.launch(Manifest.permission.READ_CALENDAR)
                                },
                                onSyncSystemHolidays = {
                                    refreshSystemHolidays(forceNetworkRefresh = true, showFeedback = true)
                                },
                                modifier = bodyMod,
                            )
                        }
                    }

                    Box(modifier = Modifier.fillMaxSize()) {
                    Scaffold(
                        containerColor = Color.Transparent,
                        contentWindowInsets = WindowInsets.navigationBars.union(WindowInsets.displayCutout),
                    ) { innerPadding ->
                        if (isWidePad) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(innerPadding)
                                    .imePadding(),
                            ) {
                                if (selectedModule == NavModule.TODO) {
                                    Row(modifier = Modifier.weight(0.25f).fillMaxHeight()) {
                                        LeftNavigationRail(
                                            selectedModule = selectedModule,
                                            hiddenModules = settings.hiddenModules,
                                            showAvatar = settings.showAvatar,
                                            avatarLabel = settings.avatarLabel,
                                            avatarImagePath = settings.avatarImagePath,
                                            onSelectModule = { setSelectedModule(it) },
                                            onAvatarClick = { setSelectedModule(NavModule.SETTINGS) },
                                        )
                                        TodoDirectoryPane(
                                            folders = folders,
                                            allItems = allItems,
                                            selectedFolderId = selectedFolderId,
                                            dayOfMonth = dayOfMonth,
                                            trashedCount = trashedEntries.size,
                                            onOpenTrash = {
                                                selectedFolderId = TodoFolder.ID_TRASH
                                                selectedTodoRootId = null
                                            },
                                            onSelectFolder = {
                                                selectedFolderId = it
                                                selectedTodoRootId = null
                                            },
                                            onCreateFolder = { name ->
                                                scope.launch {
                                                    withContext(Dispatchers.IO) {
                                                        repository.upsertFolder(
                                                            TodoFolder(
                                                                id = UUID.randomUUID().toString(),
                                                                name = name,
                                                                kind = FolderKind.CUSTOM,
                                                                isPinned = false,
                                                                sortOrder = folders.size,
                                                                colorHex = DefaultParentPalette.nextForCount(folders.size),
                                                            )
                                                        )
                                                    }
                                                    dataVersion++
                                                }
                                            },
                                            onRenameFolder = { folderId, newName ->
                                                scope.launch {
                                                    withContext(Dispatchers.IO) {
                                                        repository.renameFolder(folderId, newName)
                                                    }
                                                    dataVersion++
                                                }
                                            },
                                            onDeleteFolder = { folderId ->
                                                scope.launch {
                                                    withContext(Dispatchers.IO) {
                                                        repository.deleteFolder(folderId)
                                                    }
                                                    if (selectedFolderId == folderId) {
                                                        selectedFolderId = TodoFolder.ID_INBOX
                                                        selectedTodoRootId = null
                                                    }
                                                    dataVersion++
                                                }
                                            },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                    Box(modifier = Modifier.weight(0.75f).fillMaxHeight()) {
                                        moduleBody(Modifier.fillMaxSize())
                                    }
                                } else {
                                    LeftNavigationRail(
                                        selectedModule = selectedModule,
                                        hiddenModules = settings.hiddenModules,
                                        showAvatar = settings.showAvatar,
                                        avatarLabel = settings.avatarLabel,
                                        avatarImagePath = settings.avatarImagePath,
                                        onSelectModule = { setSelectedModule(it) },
                                        onAvatarClick = { setSelectedModule(NavModule.SETTINGS) },
                                    )
                                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                        moduleBody(Modifier.fillMaxSize())
                                    }
                                }
                            }
                        } else {
                            // Phone compact layout: drawer navigation + full-width single-pane workspace
                            val drawerState = rememberDrawerState(DrawerValue.Closed)
                            val phoneModules = RailLayoutFilter.visibleModules(settings.hiddenModules, isPhoneCompact = true)

                            ModalNavigationDrawer(
                                drawerState = drawerState,
                                modifier = Modifier
                                    .padding(innerPadding)
                                    .imePadding(),
                                drawerContent = {
                                    ModalDrawerSheet(
                                        modifier = Modifier.width(284.dp),
                                        drawerContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                        drawerTonalElevation = 0.dp,
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxHeight()
                                                .verticalScroll(rememberScrollState())
                                                .padding(12.dp),
                                        ) {
                                            Text(
                                                text = i18n.tr("nav.todo", activePack),
                                                style = MaterialTheme.typography.titleMedium,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                            )
                                            phoneModules.forEach { mod ->
                                                NavigationDrawerItem(
                                                    icon = { NavModuleIcon(module = mod, size = 20.dp) },
                                                    label = { Text(i18n.tr("nav.${mod.key}", activePack)) },
                                                    selected = mod == selectedModule,
                                                    onClick = {
                                                        setSelectedModule(mod)
                                                        scope.launch { drawerState.close() }
                                                    },
                                                    colors = NavigationDrawerItemDefaults.colors(
                                                        selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                                                        unselectedContainerColor = Color.Transparent,
                                                        selectedIconColor = MaterialTheme.colorScheme.primary,
                                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        unselectedTextColor = MaterialTheme.colorScheme.onSurface,
                                                    ),
                                                    modifier = Modifier.height(46.dp),
                                                )
                                            }
                                            if (selectedModule == NavModule.TODO) {
                                                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                                                TodoDirectoryPane(
                                                    folders = folders,
                                                    allItems = allItems,
                                                    selectedFolderId = selectedFolderId,
                                                    dayOfMonth = dayOfMonth,
                                                    trashedCount = trashedEntries.size,
                                                    onOpenTrash = {
                                                        selectedFolderId = TodoFolder.ID_TRASH
                                                        selectedTodoRootId = null
                                                        scope.launch { drawerState.close() }
                                                    },
                                                    onSelectFolder = {
                                                        selectedFolderId = it
                                                        selectedTodoRootId = null
                                                        scope.launch { drawerState.close() }
                                                    },
                                                    onCreateFolder = { name ->
                                                        scope.launch {
                                                            withContext(Dispatchers.IO) {
                                                                repository.upsertFolder(
                                                                    TodoFolder(
                                                                        id = UUID.randomUUID().toString(),
                                                                        name = name,
                                                                        kind = FolderKind.CUSTOM,
                                                                        isPinned = false,
                                                                        sortOrder = folders.size,
                                                                        colorHex = DefaultParentPalette.nextForCount(folders.size),
                                                                    )
                                                                )
                                                            }
                                                            dataVersion++
                                                        }
                                                    },
                                                    onRenameFolder = { folderId, newName ->
                                                        scope.launch {
                                                            withContext(Dispatchers.IO) {
                                                                repository.renameFolder(folderId, newName)
                                                            }
                                                            dataVersion++
                                                        }
                                                    },
                                                    onDeleteFolder = { folderId ->
                                                        scope.launch {
                                                            withContext(Dispatchers.IO) {
                                                                repository.deleteFolder(folderId)
                                                            }
                                                            if (selectedFolderId == folderId) {
                                                                selectedFolderId = TodoFolder.ID_INBOX
                                                                selectedTodoRootId = null
                                                            }
                                                            dataVersion++
                                                        }
                                                    },
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(280.dp),
                                                )
                                            }
                                        }
                                    }
                                },
                            ) {
                                Column(modifier = Modifier.fillMaxSize()) {
                                    TopAppBar(
                                        colors = TopAppBarDefaults.topAppBarColors(
                                            containerColor = Color.Transparent,
                                        ),
                                        title = { Text(i18n.tr("nav.${selectedModule.key}", activePack)) },
                                        navigationIcon = {
                                            IconButton(onClick = { scope.launch { drawerState.open() } }) {
                                                Icon(Icons.Default.Menu, contentDescription = i18n.tr("action.menu", activePack))
                                            }
                                        },
                                    )
                                    Box(modifier = Modifier.weight(1f)) {
                                        moduleBody(Modifier.fillMaxSize())
                                    }
                                }
                            }
                        }
                    }

                    // Global top-floating snackbar for all action/undo/conflict notifications
                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .statusBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                            .widthIn(max = 520.dp),
                    ) { data ->
                        Snackbar(
                            snackbarData = data,
                            shape = RoundedCornerShape(14.dp),
                            containerColor = MaterialTheme.colorScheme.inverseSurface,
                            contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                            actionColor = MaterialTheme.colorScheme.inversePrimary,
                        )
                    }
                    }
                    }
                }
            }
        }
    }
}

private data class DbSnapshot(
    val folders: List<TodoFolder>,
    val items: List<TodoItem>,
    val sessions: List<PomodoroSession>,
    val habits: List<HabitItem>,
    val habitLogs: List<HabitLog>,
    val countdowns: List<CountdownItem>,
    val trashed: List<TrashedTaskEntry>,
)

private fun resolveDocumentDisplayName(context: android.content.Context, uri: Uri): String {
    runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) {
                    val name = c.getString(idx)
                    if (!name.isNullOrBlank()) return name
                }
            }
        }
    }
    return uri.lastPathSegment?.substringAfterLast('/')?.ifBlank { "附件" } ?: "附件"
}
