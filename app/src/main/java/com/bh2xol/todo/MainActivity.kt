package com.bh2xol.todo

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.bh2xol.todo.core.db.TodoDatabaseHelper
import com.bh2xol.todo.core.db.TodoRepository
import com.bh2xol.todo.core.i18n.I18nManager
import com.bh2xol.todo.core.model.DefaultParentPalette
import com.bh2xol.todo.core.model.FolderKind
import com.bh2xol.todo.core.model.NavModule
import com.bh2xol.todo.core.model.TodoFolder
import com.bh2xol.todo.core.notify.ReminderScheduler
import com.bh2xol.todo.core.plugin.PluginManager
import com.bh2xol.todo.core.settings.AppSettingsStore
import com.bh2xol.todo.core.settings.TimeZoneRolloverPreference
import com.bh2xol.todo.core.theme.ThemeStore
import com.bh2xol.todo.core.theme.TodoAppTheme
import com.bh2xol.todo.feature.assistant.AssistantConfigStore
import com.bh2xol.todo.feature.assistant.AssistantScreen
import com.bh2xol.todo.feature.calendar.CalendarScreen
import com.bh2xol.todo.feature.countdown.CountdownScreen
import com.bh2xol.todo.feature.habit.HabitScreen
import com.bh2xol.todo.feature.pomodoro.PomodoroScreen
import com.bh2xol.todo.feature.quadrant.QuadrantScreen
import com.bh2xol.todo.feature.rail.LeftNavigationRail
import com.bh2xol.todo.feature.rail.NavModuleIcon
import com.bh2xol.todo.feature.rail.RailLayoutFilter
import com.bh2xol.todo.feature.search.SearchScreen
import com.bh2xol.todo.feature.settings.ImportKind
import com.bh2xol.todo.feature.settings.SettingsScreen
import com.bh2xol.todo.feature.todo.TodoDirectoryPane
import com.bh2xol.todo.feature.todo.TodoWorkspaceContent
import kotlinx.coroutines.launch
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
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val repository = remember { TodoRepository(TodoDatabaseHelper(ctx)) }
    val settingsStore = remember { AppSettingsStore(ctx) }
    val i18n = remember { I18nManager(ctx) }
    val themeStore = remember { ThemeStore(ctx) }
    val pluginManager = remember { PluginManager(ctx) }
    val assistantStore = remember { AssistantConfigStore(ctx) }

    var settings by remember { mutableStateOf(settingsStore.load()) }
    var activePack by remember { mutableStateOf(i18n.currentPack()) }
    var themePack by remember { mutableStateOf(themeStore.loadActiveTheme()) }
    var darkMode by remember { mutableStateOf(themeStore.darkMode) }
    var dynamicColor by remember { mutableStateOf(themeStore.useDynamicColor) }
    var plugins by remember { mutableStateOf(pluginManager.listPlugins()) }

    var dataVersion by remember { mutableIntStateOf(0) }
    var folders by remember(dataVersion) { mutableStateOf(repository.listFolders()) }
    var allItems by remember(dataVersion) { mutableStateOf(repository.listAllItems()) }
    var pomodoroSessions by remember(dataVersion) { mutableStateOf(repository.listPomodoroSessions()) }
    var habits by remember(dataVersion) { mutableStateOf(repository.listHabits()) }
    var habitLogs by remember(dataVersion) { mutableStateOf(repository.listHabitLogs()) }
    var countdowns by remember(dataVersion) { mutableStateOf(repository.listCountdowns()) }

    var selectedModule by remember { mutableStateOf(NavModule.TODO) }
    var selectedFolderId by remember { mutableStateOf(TodoFolder.ID_INBOX) }
    var pomodoroTaskId by remember { mutableStateOf<String?>(null) }
    var activeImportKind by remember { mutableStateOf<ImportKind?>(null) }

    // Roll over daily repeating tasks on launch
    LaunchedEffect(Unit) {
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
        val dayStart = effectiveDate.atStartOfDay(zone).toInstant().toEpochMilli()
        if (repository.rolloverDailyTasks(dayStart) > 0) {
            dataVersion++
        }
    }

    // Export JSON backup launcher
    val exportBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            runCatching {
                ctx.contentResolver.openOutputStream(uri)?.use { os ->
                    os.write(repository.exportBackupJson().toByteArray(Charsets.UTF_8))
                }
            }.onSuccess {
                scope.launch { snackbarHostState.showSnackbar("本地 JSON 备份导出成功") }
            }.onFailure { err ->
                scope.launch { snackbarHostState.showSnackbar("导出失败: ${err.message}") }
            }
        }
    }

    // Export i18n JSON template launcher
    val exportLangLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            runCatching {
                ctx.contentResolver.openOutputStream(uri)?.use { os ->
                    os.write(i18n.exportDefaultTemplate().toByteArray(Charsets.UTF_8))
                }
            }.onSuccess {
                scope.launch { snackbarHostState.showSnackbar("语言模板已导出") }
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

        when (kind) {
            ImportKind.THEME_ZIP -> {
                ctx.contentResolver.openInputStream(uri)?.use { stream ->
                    themeStore.importThemeZip(stream)
                        .onSuccess { imported ->
                            themePack = imported
                            scope.launch { snackbarHostState.showSnackbar("主题「${imported.name}」已应用") }
                        }
                        .onFailure { e ->
                            scope.launch { snackbarHostState.showSnackbar("主题导入失败: ${e.message}") }
                        }
                }
            }
            ImportKind.PLUGIN_ZIP -> {
                ctx.contentResolver.openInputStream(uri)?.use { stream ->
                    pluginManager.importPluginZip(stream)
                        .onSuccess { m ->
                            plugins = pluginManager.listPlugins()
                            scope.launch { snackbarHostState.showSnackbar("插件「${m.name}」已安装") }
                        }
                        .onFailure { e ->
                            scope.launch { snackbarHostState.showSnackbar("插件导入失败: ${e.message}") }
                        }
                }
            }
            ImportKind.LANGUAGE_JSON -> {
                ctx.contentResolver.openInputStream(uri)?.use { stream ->
                    val raw = stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                    i18n.importCustomPack(raw)
                        .onSuccess { p ->
                            activePack = p
                            scope.launch { snackbarHostState.showSnackbar("语言包「${p.displayName}」已生效") }
                        }
                        .onFailure { e ->
                            scope.launch { snackbarHostState.showSnackbar("语言包解析失败: ${e.message}") }
                        }
                }
            }
        }
    }

    fun showToast(msg: String) {
        scope.launch { snackbarHostState.showSnackbar(msg) }
    }

    fun refreshDataAndScheduleReminders() {
        dataVersion++
        if (settings.enableLocalReminders) {
            repository.listAllItems()
                .filter { !it.status.isDoneOrAbandoned && it.reminderAtMillis != null }
                .forEach { item ->
                    ReminderScheduler.scheduleReminder(ctx, item.id, item.title, item.reminderAtMillis!!)
                }
        }
    }

    val dayOfMonth = LocalDate.now().dayOfMonth
    val firstDayOfWeek = settings.weekStart.resolveDayOfWeek()

    TodoAppTheme(themePack = themePack, darkMode = darkMode, useDynamicColor = dynamicColor) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWidePad = maxWidth >= 600.dp

            val moduleBody: @Composable (Modifier) -> Unit = { bodyMod ->
                when (selectedModule) {
                    NavModule.TODO -> {
                        TodoWorkspaceContent(
                            repository = repository,
                            selectedFolderId = selectedFolderId,
                            folders = folders,
                            allItems = allItems,
                            defaultDetailFraction = settings.defaultDetailPaneFraction,
                            onItemsChanged = { refreshDataAndScheduleReminders() },
                            onStartPomodoro = { task ->
                                pomodoroTaskId = task.id
                                selectedModule = NavModule.POMODORO
                            },
                            onShareText = { text ->
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    putExtra(Intent.EXTRA_TEXT, text)
                                    type = "text/plain"
                                }
                                ctx.startActivity(Intent.createChooser(sendIntent, "分享任务"))
                            },
                            modifier = bodyMod,
                        )
                    }
                    NavModule.CALENDAR -> CalendarScreen(
                        allItems = allItems,
                        firstDayOfWeek = firstDayOfWeek,
                        onOpenItem = { item ->
                            selectedFolderId = item.folderId
                            selectedModule = NavModule.TODO
                        },
                        modifier = bodyMod,
                    )
                    NavModule.SEARCH -> SearchScreen(
                        allItems = allItems,
                        folders = folders,
                        countdowns = countdowns,
                        onOpenItem = { item ->
                            selectedFolderId = item.folderId
                            selectedModule = NavModule.TODO
                        },
                        modifier = bodyMod,
                    )
                    NavModule.QUADRANT -> QuadrantScreen(
                        allItems = allItems,
                        isCompactPhone = !isWidePad,
                        onToggleComplete = { item ->
                            repository.saveItem(item.toggleComplete())
                            refreshDataAndScheduleReminders()
                        },
                        onChangePriority = { item, p ->
                            repository.saveItem(item.copy(priority = p, updatedAtMillis = System.currentTimeMillis()))
                            refreshDataAndScheduleReminders()
                        },
                        onOpenItem = { item ->
                            selectedFolderId = item.folderId
                            selectedModule = NavModule.TODO
                        },
                        modifier = bodyMod,
                    )
                    NavModule.POMODORO -> PomodoroScreen(
                        allItems = allItems,
                        sessions = pomodoroSessions,
                        preselectedTaskId = pomodoroTaskId,
                        onRecordSession = { session ->
                            repository.recordPomodoro(session)
                            dataVersion++
                            showToast("已完成 ${session.durationMinutes} 分钟专注")
                        },
                        modifier = bodyMod,
                    )
                    NavModule.HABIT -> HabitScreen(
                        habits = habits,
                        logs = habitLogs,
                        onAddHabit = { h ->
                            repository.upsertHabit(h)
                            dataVersion++
                        },
                        onToggleDay = { hid, epochDay ->
                            repository.toggleHabitLog(hid, epochDay)
                            dataVersion++
                        },
                        modifier = bodyMod,
                    )
                    NavModule.COUNTDOWN -> CountdownScreen(
                        countdowns = countdowns,
                        onAddCountdown = { cd ->
                            repository.upsertCountdown(cd)
                            dataVersion++
                        },
                        modifier = bodyMod,
                    )
                    NavModule.ASSISTANT -> AssistantScreen(
                        configStore = assistantStore,
                        repository = repository,
                        onDataChanged = { refreshDataAndScheduleReminders() },
                        modifier = bodyMod,
                    )
                    NavModule.SETTINGS -> SettingsScreen(
                        settings = settings,
                        i18n = i18n,
                        activePack = activePack,
                        themePack = themePack,
                        darkMode = darkMode,
                        useDynamicColor = dynamicColor,
                        plugins = plugins,
                        folders = folders,
                        onUpdateSettings = { updated ->
                            settings = updated
                            settingsStore.save(updated)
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
                            showToast("已开启安全模式：禁用全部第三方插件")
                        },
                        onUninstallPlugin = { id ->
                            pluginManager.uninstallPlugin(id)
                            plugins = pluginManager.listPlugins()
                        },
                        onToggleFolderPin = { folder ->
                            repository.upsertFolder(folder.copy(isPinned = !folder.isPinned))
                            dataVersion++
                        },
                        onExportBackupJson = {
                            exportBackupLauncher.launch("todo-backup-${LocalDate.now()}.json")
                        },
                        onExportLanguageTemplate = {
                            exportLangLauncher.launch("todo-lang-template.json")
                        },
                        onStatusMessage = { msg -> showToast(msg) },
                        modifier = bodyMod,
                    )
                }
            }

            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
            ) { innerPadding ->
                if (isWidePad) {
                    // Pad layout: In Todo module, [Rail + Todo Directory] = 1/4 width and [Todo Workspace] = 3/4 width
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                    ) {
                        if (selectedModule == NavModule.TODO) {
                            Row(modifier = Modifier.weight(0.25f).fillMaxHeight()) {
                                LeftNavigationRail(
                                    selectedModule = selectedModule,
                                    hiddenModules = settings.hiddenModules,
                                    showAvatar = settings.showAvatar,
                                    avatarLabel = settings.avatarLabel,
                                    onSelectModule = { selectedModule = it },
                                    onAvatarClick = { selectedModule = NavModule.SETTINGS },
                                )
                                TodoDirectoryPane(
                                    folders = folders,
                                    selectedFolderId = selectedFolderId,
                                    dayOfMonth = dayOfMonth,
                                    onSelectFolder = { selectedFolderId = it },
                                    onCreateFolder = { name ->
                                        val created = TodoFolder(
                                            id = UUID.randomUUID().toString(),
                                            name = name,
                                            kind = FolderKind.CUSTOM,
                                            isPinned = false,
                                            sortOrder = folders.size,
                                            colorHex = DefaultParentPalette.nextForCount(folders.size),
                                        )
                                        repository.upsertFolder(created)
                                        dataVersion++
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
                                onSelectModule = { selectedModule = it },
                                onAvatarClick = { selectedModule = NavModule.SETTINGS },
                            )
                            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                moduleBody(Modifier.fillMaxSize())
                            }
                        }
                    }
                } else {
                    // Phone compact layout: drawer navigation + single-column workspace (Habit/Countdown deferred on phone)
                    val drawerState = rememberDrawerState(DrawerValue.Closed)
                    val phoneModules = RailLayoutFilter.visibleModules(settings.hiddenModules, isPhoneCompact = true)

                    ModalNavigationDrawer(
                        drawerState = drawerState,
                        modifier = Modifier.padding(innerPadding),
                        drawerContent = {
                            ModalDrawerSheet(modifier = Modifier.width(280.dp)) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text("导航", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(8.dp))
                                    phoneModules.forEach { mod ->
                                        NavigationDrawerItem(
                                            icon = { NavModuleIcon(module = mod, size = 20.dp) },
                                            label = { Text(i18n.tr("nav.${mod.key}", activePack)) },
                                            selected = mod == selectedModule,
                                            onClick = {
                                                selectedModule = mod
                                                scope.launch { drawerState.close() }
                                            },
                                        )
                                    }
                                    if (selectedModule == NavModule.TODO) {
                                        TodoDirectoryPane(
                                            folders = folders,
                                            selectedFolderId = selectedFolderId,
                                            dayOfMonth = dayOfMonth,
                                            onSelectFolder = {
                                                selectedFolderId = it
                                                scope.launch { drawerState.close() }
                                            },
                                            onCreateFolder = { name ->
                                                repository.upsertFolder(
                                                    TodoFolder(
                                                        id = UUID.randomUUID().toString(),
                                                        name = name,
                                                        kind = FolderKind.CUSTOM,
                                                        isPinned = false,
                                                        sortOrder = folders.size,
                                                    )
                                                )
                                                dataVersion++
                                            },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                            }
                        },
                    ) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            TopAppBar(
                                title = { Text(i18n.tr("nav.${selectedModule.key}", activePack)) },
                                navigationIcon = {
                                    IconButton(onClick = { scope.launch { drawerState.open() } }) {
                                        Icon(Icons.Default.Menu, contentDescription = "菜单")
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
        }
    }
}
