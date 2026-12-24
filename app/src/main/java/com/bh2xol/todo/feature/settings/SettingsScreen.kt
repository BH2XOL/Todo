package com.bh2xol.todo.feature.settings

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.bh2xol.todo.core.auth.AuthResult
import com.bh2xol.todo.core.auth.AuthServiceClient
import com.bh2xol.todo.core.i18n.I18nManager
import com.bh2xol.todo.core.i18n.LanguagePack
import com.bh2xol.todo.core.i18n.tr
import com.bh2xol.todo.core.model.NavModule
import com.bh2xol.todo.core.model.PomodoroSession
import com.bh2xol.todo.core.model.TodoFolder
import com.bh2xol.todo.core.model.TodoItem
import com.bh2xol.todo.core.plugin.PluginManifest
import com.bh2xol.todo.core.plugin.PluginRuntime
import com.bh2xol.todo.core.plugin.PluginViewContribution
import com.bh2xol.todo.core.settings.AppSettings
import com.bh2xol.todo.core.settings.TimeFormatPreference
import com.bh2xol.todo.core.settings.TimeZoneRolloverPreference
import com.bh2xol.todo.core.settings.WeekStartPreference
import com.bh2xol.todo.core.theme.DarkModePreference
import com.bh2xol.todo.core.theme.ThemePack
import com.bh2xol.todo.core.ui.AppAlertDialog
import com.bh2xol.todo.core.ui.AppDialogDefaults
import com.bh2xol.todo.core.ui.AppEmptyState
import com.bh2xol.todo.core.ui.AppPageHeader
import com.bh2xol.todo.core.ui.AppSectionCard
import com.bh2xol.todo.core.ui.AppSettingRow
import com.bh2xol.todo.core.ui.AppSoftBadge
import com.bh2xol.todo.core.ui.AppSpacing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.time.Instant
import java.time.ZoneId
import kotlin.math.roundToInt

enum class ImportKind {
    THEME_ZIP,
    PLUGIN_ZIP,
    LANGUAGE_JSON,
}

private enum class SettingsCategory(
    val titleKey: String,
    val fallbackTitle: String,
    val subtitle: String,
    val icon: ImageVector,
) {
    GENERAL(
        titleKey = "settings.cat_general",
        fallbackTitle = "常规与外观",
        subtitle = "深浅色、语言、侧边栏与布局",
        icon = Icons.Outlined.Palette,
    ),
    DATETIME(
        titleKey = "settings.cat_datetime",
        fallbackTitle = "日期与提醒",
        subtitle = "时间格式、周起始日、跨天与通知",
        icon = Icons.Outlined.Schedule,
    ),
    EXTENSIONS(
        titleKey = "settings.cat_extensions",
        fallbackTitle = "主题与扩展",
        subtitle = "外观样式与更多扩展能力",
        icon = Icons.Outlined.Extension,
    ),
    BACKUP(
        titleKey = "settings.cat_backup",
        fallbackTitle = "数据与备份",
        subtitle = "导出与恢复本地备份",
        icon = Icons.Outlined.Backup,
    ),
    ACCOUNT(
        titleKey = "settings.cat_account",
        fallbackTitle = "账号与关于",
        subtitle = "头像、可选登录与版本信息",
        icon = Icons.Outlined.Person,
    ),
}

private data class ActivePluginView(
    val plugin: PluginManifest,
    val view: PluginViewContribution,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    i18n: I18nManager,
    activePack: LanguagePack,
    themePack: ThemePack,
    savedThemes: List<ThemePack> = emptyList(),
    darkMode: DarkModePreference,
    useDynamicColor: Boolean,
    plugins: List<PluginManifest>,
    folders: List<TodoFolder>,
    allItems: List<TodoItem>,
    pomodoroSessions: List<PomodoroSession>,
    isCompactPhone: Boolean,
    onUpdateSettings: (AppSettings) -> Unit,
    onSelectLocale: (String) -> Unit,
    onDarkModeChange: (DarkModePreference) -> Unit,
    onDynamicColorChange: (Boolean) -> Unit,
    onRequestImportWithBackupWarning: (ImportKind) -> Unit,
    onSelectTheme: (String) -> Unit = {},
    onDeleteTheme: (String) -> Unit = {},
    onResetTheme: () -> Unit,
    onTogglePlugin: (String, Boolean) -> Unit,
    onDisableAllPlugins: () -> Unit,
    onUninstallPlugin: (String) -> Unit,
    onToggleFolderPin: (TodoFolder) -> Unit,
    onExportBackupJson: () -> Unit,
    onImportBackupJson: () -> Unit,
    onExportLanguageTemplate: () -> Unit,
    onStatusMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
    hasCalendarPermission: Boolean = false,
    holidayBadgeCount: Int = 0,
    onRequestCalendarPermission: () -> Unit = {},
    onSyncSystemHolidays: () -> Unit = {},
) {
    var selectedCategory by rememberSaveable { mutableStateOf(SettingsCategory.GENERAL) }
    var phoneCategory by rememberSaveable { mutableStateOf<SettingsCategory?>(null) }

    var pendingImport by remember { mutableStateOf<ImportKind?>(null) }
    var showImportBackupConfirm by remember { mutableStateOf(false) }
    var activePluginView by remember { mutableStateOf<ActivePluginView?>(null) }

    val availableLangs = remember(activePack) { i18n.listAvailablePacks() }

    if (isCompactPhone) {
        val currentPhoneCat = phoneCategory
        if (currentPhoneCat == null) {
            PhoneCategoryList(
                onSelectCategory = { phoneCategory = it },
                modifier = modifier,
            )
        } else {
            Column(modifier = modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = AppSpacing.sm, vertical = AppSpacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(AppSpacing.xs),
                ) {
                    IconButton(onClick = { phoneCategory = null }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = tr("action.back", "返回"),
                        )
                    }
                    Text(
                        text = tr(currentPhoneCat.titleKey, currentPhoneCat.fallbackTitle),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                SettingsDetailPane(
                    category = currentPhoneCat,
                    settings = settings,
                    i18n = i18n,
                    activePack = activePack,
                    availableLangs = availableLangs,
                    themePack = themePack,
                    savedThemes = savedThemes,
                    darkMode = darkMode,
                    useDynamicColor = useDynamicColor,
                    plugins = plugins,
                    folders = folders,
                    isCompactPhone = true,
                    onUpdateSettings = onUpdateSettings,
                    onSelectLocale = onSelectLocale,
                    onDarkModeChange = onDarkModeChange,
                    onDynamicColorChange = onDynamicColorChange,
                    onRequestImport = { pendingImport = it },
                    onSelectTheme = onSelectTheme,
                    onDeleteTheme = onDeleteTheme,
                    onResetTheme = onResetTheme,
                    onTogglePlugin = onTogglePlugin,
                    onDisableAllPlugins = onDisableAllPlugins,
                    onUninstallPlugin = onUninstallPlugin,
                    onOpenPluginView = { plugin, view -> activePluginView = ActivePluginView(plugin, view) },
                    onToggleFolderPin = onToggleFolderPin,
                    onExportBackupJson = onExportBackupJson,
                    onRequestImportBackupJson = { showImportBackupConfirm = true },
                    onExportLanguageTemplate = onExportLanguageTemplate,
                    onStatusMessage = onStatusMessage,
                    hasCalendarPermission = hasCalendarPermission,
                    holidayBadgeCount = holidayBadgeCount,
                    onRequestCalendarPermission = onRequestCalendarPermission,
                    onSyncSystemHolidays = onSyncSystemHolidays,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    } else {
        Row(modifier = modifier.fillMaxSize()) {
            PadCategoryRail(
                selected = selectedCategory,
                onSelect = { selectedCategory = it },
            )
            VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                contentAlignment = Alignment.TopCenter,
            ) {
                SettingsDetailPane(
                    category = selectedCategory,
                    settings = settings,
                    i18n = i18n,
                    activePack = activePack,
                    availableLangs = availableLangs,
                    themePack = themePack,
                    savedThemes = savedThemes,
                    darkMode = darkMode,
                    useDynamicColor = useDynamicColor,
                    plugins = plugins,
                    folders = folders,
                    isCompactPhone = false,
                    onUpdateSettings = onUpdateSettings,
                    onSelectLocale = onSelectLocale,
                    onDarkModeChange = onDarkModeChange,
                    onDynamicColorChange = onDynamicColorChange,
                    onRequestImport = { pendingImport = it },
                    onSelectTheme = onSelectTheme,
                    onDeleteTheme = onDeleteTheme,
                    onResetTheme = onResetTheme,
                    onTogglePlugin = onTogglePlugin,
                    onDisableAllPlugins = onDisableAllPlugins,
                    onUninstallPlugin = onUninstallPlugin,
                    onOpenPluginView = { plugin, view -> activePluginView = ActivePluginView(plugin, view) },
                    onToggleFolderPin = onToggleFolderPin,
                    onExportBackupJson = onExportBackupJson,
                    onRequestImportBackupJson = { showImportBackupConfirm = true },
                    onExportLanguageTemplate = onExportLanguageTemplate,
                    onStatusMessage = onStatusMessage,
                    hasCalendarPermission = hasCalendarPermission,
                    holidayBadgeCount = holidayBadgeCount,
                    onRequestCalendarPermission = onRequestCalendarPermission,
                    onSyncSystemHolidays = onSyncSystemHolidays,
                    modifier = Modifier
                        .widthIn(max = 640.dp)
                        .fillMaxSize(),
                )
            }
        }
    }

    // Backup warning dialog before importing any third-party theme / plugin / language pack
    pendingImport?.let { kind ->
        AppAlertDialog(
            onDismissRequest = { pendingImport = null },
            title = { Text(tr("backup.import_warning_title", "导入前建议先备份")) },
            text = {
                Text(
                    tr(
                        "backup.import_warning_body",
                        "即将导入外部扩展文件，建议先导出一份本地备份以防异常。",
                    ),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingImport = null
                        onRequestImportWithBackupWarning(kind)
                    },
                ) {
                    Text(tr("backup.continue_import", "继续导入"))
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(AppSpacing.xs)) {
                    TextButton(onClick = { pendingImport = null }) {
                        Text(tr("action.cancel", "取消"))
                    }
                    OutlinedButton(
                        onClick = {
                            pendingImport = null
                            onExportBackupJson()
                        },
                    ) {
                        Text(tr("backup.go_backup", "先去备份"))
                    }
                }
            },
        )
    }

    // Secondary confirmation dialog before restoring local JSON backup
    if (showImportBackupConfirm) {
        AppAlertDialog(
            onDismissRequest = { showImportBackupConfirm = false },
            title = { Text(tr("settings.backup_import", "导入本地备份")) },
            text = {
                Text("导入备份文件将使用备份中的内容恢复并覆盖当前本地数据（包括任务、清单、习惯、纪念日与专注记录）。建议操作前先导出一份当前备份，确认继续吗？")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showImportBackupConfirm = false
                        onImportBackupJson()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                ) {
                    Text(tr("action.confirm", "确定"))
                }
            },
            dismissButton = {
                TextButton(onClick = { showImportBackupConfirm = false }) {
                    Text(tr("action.cancel", "取消"))
                }
            },
        )
    }

    // Sandboxed plugin WebView dialog
    activePluginView?.let { active ->
        PluginSandboxWebViewDialog(
            plugin = active.plugin,
            view = active.view,
            allItems = allItems,
            folders = folders,
            pomodoroSessions = pomodoroSessions,
            onDismiss = { activePluginView = null },
        )
    }
}

@Composable
private fun PadCategoryRail(
    selected: SettingsCategory,
    onSelect: (SettingsCategory) -> Unit,
) {
    Column(
        modifier = Modifier
            .width(220.dp)
            .fillMaxHeight()
            .padding(horizontal = AppSpacing.md, vertical = AppSpacing.pagePadPad),
        verticalArrangement = Arrangement.spacedBy(AppSpacing.xs),
    ) {
        Text(
            text = tr("settings.title", "设置"),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = AppSpacing.md, vertical = AppSpacing.sm),
        )
        Spacer(Modifier.height(AppSpacing.xs))
        SettingsCategory.entries.forEach { category ->
            val isSelected = category == selected
            val containerColor = if (isSelected) {
                MaterialTheme.colorScheme.secondaryContainer
            } else {
                Color.Transparent
            }
            val contentColor = if (isSelected) {
                MaterialTheme.colorScheme.onSecondaryContainer
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            }
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onSelect(category) },
                color = containerColor,
                shape = RoundedCornerShape(12.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = AppSpacing.md, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(AppSpacing.md),
                ) {
                    Icon(
                        imageVector = category.icon,
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = tr(category.titleKey, category.fallbackTitle),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun PhoneCategoryList(
    onSelectCategory: (SettingsCategory) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(AppSpacing.pagePadPhone),
        verticalArrangement = Arrangement.spacedBy(AppSpacing.md),
    ) {
        item {
            AppSectionCard {
                SettingsCategory.entries.forEachIndexed { index, category ->
                    AppSettingRow(
                        title = tr(category.titleKey, category.fallbackTitle),
                        subtitle = category.subtitle,
                        leading = {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = category.icon,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        },
                        trailing = {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                        },
                        showDivider = index < SettingsCategory.entries.lastIndex,
                        onClick = { onSelectCategory(category) },
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsDetailPane(
    category: SettingsCategory,
    settings: AppSettings,
    i18n: I18nManager,
    activePack: LanguagePack,
    availableLangs: List<LanguagePack>,
    themePack: ThemePack,
    savedThemes: List<ThemePack>,
    darkMode: DarkModePreference,
    useDynamicColor: Boolean,
    plugins: List<PluginManifest>,
    folders: List<TodoFolder>,
    isCompactPhone: Boolean,
    onUpdateSettings: (AppSettings) -> Unit,
    onSelectLocale: (String) -> Unit,
    onDarkModeChange: (DarkModePreference) -> Unit,
    onDynamicColorChange: (Boolean) -> Unit,
    onRequestImport: (ImportKind) -> Unit,
    onSelectTheme: (String) -> Unit,
    onDeleteTheme: (String) -> Unit,
    onResetTheme: () -> Unit,
    onTogglePlugin: (String, Boolean) -> Unit,
    onDisableAllPlugins: () -> Unit,
    onUninstallPlugin: (String) -> Unit,
    onOpenPluginView: (PluginManifest, PluginViewContribution) -> Unit,
    onToggleFolderPin: (TodoFolder) -> Unit,
    onExportBackupJson: () -> Unit,
    onRequestImportBackupJson: () -> Unit,
    onExportLanguageTemplate: () -> Unit,
    onStatusMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
    hasCalendarPermission: Boolean = false,
    holidayBadgeCount: Int = 0,
    onRequestCalendarPermission: () -> Unit = {},
    onSyncSystemHolidays: () -> Unit = {},
) {
    val pagePadding = if (isCompactPhone) AppSpacing.pagePadPhone else AppSpacing.pagePadPad

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(pagePadding),
        verticalArrangement = Arrangement.spacedBy(AppSpacing.lg),
    ) {
        if (!isCompactPhone) {
            item {
                AppPageHeader(
                    title = tr(category.titleKey, category.fallbackTitle),
                    subtitle = category.subtitle,
                )
            }
        }

        when (category) {
            SettingsCategory.GENERAL -> {
                item {
                    GeneralAppearanceSection(
                        darkMode = darkMode,
                        useDynamicColor = useDynamicColor,
                        onDarkModeChange = onDarkModeChange,
                        onDynamicColorChange = onDynamicColorChange,
                    )
                }
                item {
                    LanguageSection(
                        activePack = activePack,
                        availableLangs = availableLangs,
                        onSelectLocale = onSelectLocale,
                        onRequestImportLanguage = { onRequestImport(ImportKind.LANGUAGE_JSON) },
                        onExportLanguageTemplate = onExportLanguageTemplate,
                    )
                }
                item {
                    SidebarVisibilitySection(
                        settings = settings,
                        i18n = i18n,
                        activePack = activePack,
                        onUpdateSettings = onUpdateSettings,
                    )
                }
                item {
                    LayoutAndPinnedFoldersSection(
                        settings = settings,
                        folders = folders,
                        onUpdateSettings = onUpdateSettings,
                        onToggleFolderPin = onToggleFolderPin,
                    )
                }
            }

            SettingsCategory.DATETIME -> {
                item {
                    DateTimePreferencesSection(
                        settings = settings,
                        onUpdateSettings = onUpdateSettings,
                    )
                }
                item {
                    CalendarDisplayPreferencesSection(
                        settings = settings,
                        hasCalendarPermission = hasCalendarPermission,
                        holidayBadgeCount = holidayBadgeCount,
                        onUpdateSettings = onUpdateSettings,
                        onRequestCalendarPermission = onRequestCalendarPermission,
                        onSyncSystemHolidays = onSyncSystemHolidays,
                    )
                }
                item {
                    RemindersAndBatterySection(
                        settings = settings,
                        onUpdateSettings = onUpdateSettings,
                    )
                }
            }

            SettingsCategory.EXTENSIONS -> {
                item {
                    ThemePackSection(
                        themePack = themePack,
                        savedThemes = savedThemes,
                        onRequestImportTheme = { onRequestImport(ImportKind.THEME_ZIP) },
                        onSelectTheme = onSelectTheme,
                        onDeleteTheme = onDeleteTheme,
                        onResetTheme = onResetTheme,
                    )
                }
                item {
                    PluginsSection(
                        plugins = plugins,
                        onRequestImportPlugin = { onRequestImport(ImportKind.PLUGIN_ZIP) },
                        onTogglePlugin = onTogglePlugin,
                        onDisableAllPlugins = onDisableAllPlugins,
                        onUninstallPlugin = onUninstallPlugin,
                        onOpenPluginView = onOpenPluginView,
                    )
                }
            }

            SettingsCategory.BACKUP -> {
                item {
                    BackupSection(
                        onExportBackupJson = onExportBackupJson,
                        onRequestImportBackupJson = onRequestImportBackupJson,
                    )
                }
            }

            SettingsCategory.ACCOUNT -> {
                item {
                    AvatarSection(
                        settings = settings,
                        onUpdateSettings = onUpdateSettings,
                        onStatusMessage = onStatusMessage,
                    )
                }
                item {
                    OptionalAuthSection(
                        settings = settings,
                        onUpdateSettings = onUpdateSettings,
                        onStatusMessage = onStatusMessage,
                    )
                }
                item {
                    AboutSection()
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GeneralAppearanceSection(
    darkMode: DarkModePreference,
    useDynamicColor: Boolean,
    onDarkModeChange: (DarkModePreference) -> Unit,
    onDynamicColorChange: (Boolean) -> Unit,
) {
    val darkModeOptions = listOf(
        DarkModePreference.SYSTEM to tr("settings.option_auto", "自动"),
        DarkModePreference.LIGHT to tr("settings.option_light", "浅色"),
        DarkModePreference.DARK to tr("settings.option_dark", "深色"),
    )

    AppSectionCard(title = "显示模式") {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = AppSpacing.lg, vertical = AppSpacing.md),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.sm),
        ) {
            Text(
                text = "深浅色模式",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                darkModeOptions.forEachIndexed { index, (pref, label) ->
                    SegmentedButton(
                        selected = darkMode == pref,
                        onClick = { onDarkModeChange(pref) },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = darkModeOptions.size),
                        icon = {},
                        label = {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                    )
                }
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = AppSpacing.lg),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
            )
            AppSettingRow(
                title = "动态取色",
                subtitle = "跟随系统壁纸配色",
                trailing = {
                    Switch(
                        checked = useDynamicColor,
                        onCheckedChange = onDynamicColorChange,
                    )
                },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LanguageSection(
    activePack: LanguagePack,
    availableLangs: List<LanguagePack>,
    onSelectLocale: (String) -> Unit,
    onRequestImportLanguage: () -> Unit,
    onExportLanguageTemplate: () -> Unit,
) {
    AppSectionCard(title = tr("settings.language", "语言")) {
        availableLangs.forEachIndexed { index, pack ->
            val selected = pack.locale == activePack.locale
            AppSettingRow(
                title = pack.displayName,
                subtitle = pack.locale,
                trailing = {
                    RadioButton(
                        selected = selected,
                        onClick = { onSelectLocale(pack.locale) },
                    )
                },
                showDivider = true,
                onClick = { onSelectLocale(pack.locale) },
            )
        }

        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = AppSpacing.lg, vertical = AppSpacing.md),
            horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.sm),
        ) {
            FilledTonalButton(onClick = onRequestImportLanguage) {
                Text(tr("settings.import_language", "导入语言包"))
            }
            OutlinedButton(onClick = onExportLanguageTemplate) {
                Text(tr("settings.export_language", "导出语言示例"))
            }
        }
    }
}

@Composable
private fun SidebarVisibilitySection(
    settings: AppSettings,
    i18n: I18nManager,
    activePack: LanguagePack,
    onUpdateSettings: (AppSettings) -> Unit,
) {
    val hideableModules = remember { NavModule.entries.filter { it.hideable } }
    var expanded by rememberSaveable { mutableStateOf(false) }
    val visibleCount = hideableModules.count { it !in settings.hiddenModules }

    AppSectionCard(title = "侧边栏功能") {
        AppSettingRow(
            title = "显示的功能入口",
            subtitle = "已显示 $visibleCount / ${hideableModules.size} 项（设置始终保留）",
            trailing = {
                Icon(
                    imageVector = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            showDivider = expanded,
            onClick = { expanded = !expanded },
        )

        AnimatedVisibility(visible = expanded) {
            Column(modifier = Modifier.fillMaxWidth()) {
                hideableModules.forEachIndexed { index, module ->
                    val isVisible = module !in settings.hiddenModules
                    AppSettingRow(
                        title = i18n.tr("nav.${module.key}", activePack),
                        trailing = {
                            Switch(
                                checked = isVisible,
                                onCheckedChange = { checked ->
                                    val next = settings.hiddenModules.toMutableSet()
                                    if (checked) next.remove(module) else next.add(module)
                                    onUpdateSettings(settings.copy(hiddenModules = next))
                                },
                            )
                        },
                        showDivider = index < hideableModules.lastIndex || settings.hiddenModules.isNotEmpty(),
                    )
                }
                if (settings.hiddenModules.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = AppSpacing.lg, vertical = AppSpacing.sm),
                    ) {
                        TextButton(
                            onClick = { onUpdateSettings(settings.copy(hiddenModules = emptySet())) },
                        ) {
                            Text("恢复全部显示")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LayoutAndPinnedFoldersSection(
    settings: AppSettings,
    folders: List<TodoFolder>,
    onUpdateSettings: (AppSettings) -> Unit,
    onToggleFolderPin: (TodoFolder) -> Unit,
) {
    val pct = (settings.defaultDetailPaneFraction * 100).roundToInt()

    AppSectionCard(title = "布局与清单置顶") {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = AppSpacing.lg, vertical = AppSpacing.md),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.xs),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "详情栏默认宽度",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                AppSoftBadge(text = "$pct%")
            }
            Slider(
                value = settings.defaultDetailPaneFraction,
                onValueChange = { onUpdateSettings(settings.copy(defaultDetailPaneFraction = it)) },
                valueRange = 0.32f..0.72f,
            )
        }

        if (folders.isNotEmpty()) {
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = AppSpacing.lg),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
            )
            Text(
                text = "置顶清单",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = AppSpacing.lg, top = AppSpacing.md, bottom = AppSpacing.xs),
            )
            folders.forEachIndexed { index, folder ->
                AppSettingRow(
                    title = folder.name,
                    subtitle = if (folder.isPinned) "已置顶" else null,
                    leading = {
                        Icon(
                            imageVector = Icons.Outlined.PushPin,
                            contentDescription = null,
                            tint = if (folder.isPinned) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                            },
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    trailing = {
                        Switch(
                            checked = folder.isPinned,
                            onCheckedChange = { onToggleFolderPin(folder) },
                        )
                    },
                    showDivider = index < folders.lastIndex,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun DateTimePreferencesSection(
    settings: AppSettings,
    onUpdateSettings: (AppSettings) -> Unit,
) {
    var zoneIdDraft by remember(settings.customZoneId) { mutableStateOf(settings.customZoneId) }
    val zoneIdValid = remember(zoneIdDraft) {
        zoneIdDraft.isBlank() || runCatching { ZoneId.of(zoneIdDraft.trim()) }.isSuccess
    }

    val timeFormatOptions = listOf(
        TimeFormatPreference.SYSTEM to tr("settings.option_auto", "自动"),
        TimeFormatPreference.HOUR_24 to tr("settings.time_24h", "24小时"),
        TimeFormatPreference.HOUR_12 to tr("settings.time_12h", "12小时"),
    )
    val weekStartOptions = listOf(
        WeekStartPreference.SYSTEM to tr("settings.option_auto", "自动"),
        WeekStartPreference.MONDAY to tr("settings.week_mon", "周一"),
        WeekStartPreference.SUNDAY to tr("settings.week_sun", "周日"),
        WeekStartPreference.SATURDAY to tr("settings.week_sat", "周六"),
    )
    val rolloverOptions = listOf(
        TimeZoneRolloverPreference.SYSTEM to tr("settings.option_auto", "自动"),
        TimeZoneRolloverPreference.CUSTOM to tr("settings.option_custom", "自定义"),
    )

    AppSectionCard(title = "时间与日历") {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = AppSpacing.lg, vertical = AppSpacing.md),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.sm),
        ) {
            Text(
                text = "时间制式",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                timeFormatOptions.forEachIndexed { index, (pref, label) ->
                    SegmentedButton(
                        selected = settings.timeFormat == pref,
                        onClick = { onUpdateSettings(settings.copy(timeFormat = pref)) },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = timeFormatOptions.size),
                        icon = {},
                        label = {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                    )
                }
            }
        }

        HorizontalDivider(
            modifier = Modifier.padding(horizontal = AppSpacing.lg),
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = AppSpacing.lg, vertical = AppSpacing.md),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.sm),
        ) {
            Text(
                text = "每周起始日",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                weekStartOptions.forEachIndexed { index, (pref, label) ->
                    SegmentedButton(
                        selected = settings.weekStart == pref,
                        onClick = { onUpdateSettings(settings.copy(weekStart = pref)) },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = weekStartOptions.size),
                        icon = {},
                        label = {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                    )
                }
            }
        }

        HorizontalDivider(
            modifier = Modifier.padding(horizontal = AppSpacing.lg),
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = AppSpacing.lg, vertical = AppSpacing.md),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.sm),
        ) {
            Text(
                text = "跨天基准",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "决定「今天」在凌晨几点切换到新的一天",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                rolloverOptions.forEachIndexed { index, (pref, label) ->
                    SegmentedButton(
                        selected = settings.timeZoneMode == pref,
                        onClick = { onUpdateSettings(settings.copy(timeZoneMode = pref)) },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = rolloverOptions.size),
                        icon = {},
                        label = {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                    )
                }
            }

            AnimatedVisibility(visible = settings.timeZoneMode == TimeZoneRolloverPreference.CUSTOM) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = AppSpacing.sm),
                    verticalArrangement = Arrangement.spacedBy(AppSpacing.md),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.xs)) {
                        Text(
                            text = "跨天小时（0:00 ~ 6:00）",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                            verticalArrangement = Arrangement.spacedBy(AppSpacing.xs),
                        ) {
                            (0..6).forEach { hour ->
                                FilterChip(
                                    selected = settings.customRolloverHour == hour,
                                    onClick = { onUpdateSettings(settings.copy(customRolloverHour = hour)) },
                                    label = { Text("$hour:00") },
                                )
                            }
                        }
                    }

                    SearchableTimeZonePicker(
                        selectedZoneId = settings.customZoneId,
                        onSelectZoneId = { chosen ->
                            zoneIdDraft = chosen
                            onUpdateSettings(settings.copy(customZoneId = chosen))
                        },
                    )
                }
            }
        }
    }
}

private data class TimeZoneOption(
    val id: String,
    val offsetLabel: String,
    val offsetSeconds: Int,
    val alias: String,
)

private val COMMON_TIMEZONE_ALIASES: Map<String, String> = mapOf(
    "Asia/Shanghai" to "上海 北京 中国",
    "Asia/Hong_Kong" to "香港",
    "Asia/Taipei" to "台北 台湾",
    "Asia/Tokyo" to "东京 日本",
    "Asia/Seoul" to "首尔 韩国",
    "Asia/Singapore" to "新加坡",
    "Asia/Bangkok" to "曼谷 泰国",
    "Asia/Kolkata" to "新德里 印度",
    "Asia/Dubai" to "迪拜",
    "Europe/London" to "伦敦 英国",
    "Europe/Paris" to "巴黎 法国",
    "Europe/Berlin" to "柏林 德国",
    "Europe/Moscow" to "莫斯科 俄罗斯",
    "America/New_York" to "纽约 美东",
    "America/Chicago" to "芝加哥 美中",
    "America/Denver" to "丹佛 山地",
    "America/Los_Angeles" to "洛杉矶 美西",
    "America/Toronto" to "多伦多 加拿大",
    "America/Vancouver" to "温哥华 加拿大",
    "America/Sao_Paulo" to "圣保罗 巴西",
    "Australia/Sydney" to "悉尼 澳大利亚",
    "Pacific/Auckland" to "奥克兰 新西兰",
    "UTC" to "协调世界时 格林尼治 GMT",
)

@Composable
private fun SearchableTimeZonePicker(
    selectedZoneId: String,
    onSelectZoneId: (String) -> Unit,
) {
    var query by remember(selectedZoneId) { mutableStateOf(selectedZoneId) }
    var expanded by remember { mutableStateOf(false) }

    val allZones = remember {
        val now = Instant.now()
        ZoneId.getAvailableZoneIds()
            .asSequence()
            .filter { id -> id == "UTC" || (id.contains('/') && !id.startsWith("Etc/GMT")) }
            .mapNotNull { id ->
                runCatching {
                    val zone = ZoneId.of(id)
                    val offset = zone.rules.getOffset(now)
                    val offsetLabel = if (offset.totalSeconds == 0) "UTC+0" else "UTC${offset.id}"
                    TimeZoneOption(
                        id = id,
                        offsetLabel = offsetLabel,
                        offsetSeconds = offset.totalSeconds,
                        alias = COMMON_TIMEZONE_ALIASES[id].orEmpty(),
                    )
                }.getOrNull()
            }
            .sortedWith(
                compareByDescending<TimeZoneOption> { it.alias.isNotEmpty() }
                    .thenBy { it.offsetSeconds }
                    .thenBy { it.id },
            )
            .toList()
    }

    val filtered = remember(query, allZones, expanded) {
        val q = query.trim().lowercase()
        if (q.isEmpty() || q == selectedZoneId.lowercase()) {
            allZones.take(30)
        } else {
            allZones.filter { opt ->
                opt.id.lowercase().contains(q) ||
                    opt.offsetLabel.lowercase().contains(q) ||
                    opt.alias.lowercase().contains(q)
            }.take(40)
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(AppSpacing.xs),
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = { input ->
                query = input
                expanded = true
                val trimmed = input.trim()
                if (trimmed.isNotEmpty() && runCatching { ZoneId.of(trimmed) }.isSuccess) {
                    onSelectZoneId(trimmed)
                }
            },
            label = { Text("时区（点选或输入城市/偏移搜索）") },
            placeholder = { Text(ZoneId.systemDefault().id) },
            singleLine = true,
            trailingIcon = {
                IconButton(onClick = { expanded = !expanded }) {
                    Icon(
                        imageVector = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                        contentDescription = if (expanded) "收起时区列表" else "展开时区列表",
                    )
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .onFocusChanged { state ->
                    if (state.isFocused) expanded = true
                },
        )

        AnimatedVisibility(visible = expanded) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 220.dp),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
            ) {
                if (filtered.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(AppSpacing.md),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "未找到匹配的时区，试试输入 上海 / Tokyo / +08",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(vertical = 4.dp),
                    ) {
                        filtered.forEach { opt ->
                            val isSelected = opt.id == selectedZoneId
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        if (isSelected) {
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
                                        } else {
                                            Color.Transparent
                                        }
                                    )
                                    .clickable {
                                        query = opt.id
                                        expanded = false
                                        onSelectZoneId(opt.id)
                                    }
                                    .padding(horizontal = AppSpacing.md, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (opt.alias.isNotEmpty()) "${opt.id} · ${opt.alias.substringBefore(' ')}" else opt.id,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Text(
                                    text = opt.offsetLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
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
private fun CalendarDisplayPreferencesSection(
    settings: AppSettings,
    hasCalendarPermission: Boolean,
    holidayBadgeCount: Int,
    onUpdateSettings: (AppSettings) -> Unit,
    onRequestCalendarPermission: () -> Unit,
    onSyncSystemHolidays: () -> Unit,
) {
    AppSectionCard(title = tr("settings.calendar_display_title", "日历显示与法定节假日")) {
        AppSettingRow(
            title = tr("settings.show_lunar", "显示农历、节气与传统节日"),
            subtitle = tr("settings.show_lunar_desc", "关闭后月视图仅显示公历日期，适合外文使用习惯"),
            trailing = {
                Switch(
                    checked = settings.showLunarCalendar,
                    onCheckedChange = { onUpdateSettings(settings.copy(showLunarCalendar = it)) },
                )
            },
            showDivider = true,
        )
        AppSettingRow(
            title = tr("settings.show_holidays", "显示法定节假日（休/班）"),
            subtitle = tr("settings.show_holidays_desc", "从系统日历动态抓取节假日与调休安排，不再硬编码"),
            trailing = {
                Switch(
                    checked = settings.showHolidayBadges,
                    onCheckedChange = { onUpdateSettings(settings.copy(showHolidayBadges = it)) },
                )
            },
            showDivider = true,
        )
        AppSettingRow(
            title = tr("settings.system_holiday_source", "法定节假日数据源"),
            subtitle = when {
                holidayBadgeCount > 0 -> tr(
                    "settings.system_holiday_loaded",
                    "已动态加载 $holidayBadgeCount 天休/班标记（系统日历 + 公开调休库，点击重新抓取）",
                )
                !hasCalendarPermission -> tr(
                    "settings.system_holiday_need_perm",
                    "点击授权读取系统日历，或联网抓取公开法定节假日",
                )
                else -> tr(
                    "settings.system_holiday_empty",
                    "已授权 · 暂未检测到休/班标记，点击重新抓取",
                )
            },
            trailing = {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            },
            onClick = {
                if (hasCalendarPermission || holidayBadgeCount > 0) onSyncSystemHolidays() else onRequestCalendarPermission()
            },
        )
    }
}

@Composable
private fun RemindersAndBatterySection(
    settings: AppSettings,
    onUpdateSettings: (AppSettings) -> Unit,
) {
    val ctx = LocalContext.current

    AppSectionCard(title = "提醒与通知") {
        AppSettingRow(
            title = "本地定时提醒",
            subtitle = "到达任务设定时间时发送本地通知",
            trailing = {
                Switch(
                    checked = settings.enableLocalReminders,
                    onCheckedChange = { onUpdateSettings(settings.copy(enableLocalReminders = it)) },
                )
            },
            showDivider = true,
        )
        AppSettingRow(
            title = "后台运行权限",
            subtitle = "允许应用在后台保持定时提醒准时触发",
            leading = {
                Icon(
                    imageVector = Icons.Outlined.BatteryChargingFull,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            },
            trailing = {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            },
            onClick = {
                runCatching {
                    ctx.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ThemePackSection(
    themePack: ThemePack,
    savedThemes: List<ThemePack>,
    onRequestImportTheme: () -> Unit,
    onSelectTheme: (String) -> Unit,
    onDeleteTheme: (String) -> Unit,
    onResetTheme: () -> Unit,
) {
    AppSectionCard(title = tr("settings.theme_pack", "外观主题")) {
        val isDefaultActive = themePack.id == ThemePack.Default.id
        AppSettingRow(
            title = ThemePack.Default.name,
            subtitle = "内置默认柔雾主题",
            trailing = {
                if (isDefaultActive) {
                    AppSoftBadge(text = "已启用")
                } else {
                    TextButton(onClick = onResetTheme) { Text("启用") }
                }
            },
            showDivider = savedThemes.isNotEmpty(),
            onClick = { if (!isDefaultActive) onResetTheme() },
        )
        savedThemes.forEachIndexed { idx, saved ->
            val active = saved.id == themePack.id
            AppSettingRow(
                title = saved.name,
                subtitle = saved.description.ifBlank { "已导入主题 · ${saved.id}" },
                trailing = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(AppSpacing.xs),
                    ) {
                        if (active) {
                            AppSoftBadge(text = "已启用")
                        } else {
                            TextButton(onClick = { onSelectTheme(saved.id) }) { Text("启用") }
                        }
                        IconButton(
                            onClick = { onDeleteTheme(saved.id) },
                            modifier = Modifier.size(32.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = "删除主题",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                },
                showDivider = idx < savedThemes.lastIndex,
                onClick = { if (!active) onSelectTheme(saved.id) },
            )
        }
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = AppSpacing.lg, vertical = AppSpacing.md),
            horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.sm),
        ) {
            FilledTonalButton(onClick = onRequestImportTheme) {
                Text("导入主题")
            }
            if (!isDefaultActive) {
                OutlinedButton(onClick = onResetTheme) {
                    Text("恢复默认")
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PluginsSection(
    plugins: List<PluginManifest>,
    onRequestImportPlugin: () -> Unit,
    onTogglePlugin: (String, Boolean) -> Unit,
    onDisableAllPlugins: () -> Unit,
    onUninstallPlugin: (String) -> Unit,
    onOpenPluginView: (PluginManifest, PluginViewContribution) -> Unit,
) {
    AppSectionCard(title = tr("settings.plugin_pack", "扩展功能")) {
        if (plugins.isEmpty()) {
            AppEmptyState(
                icon = Icons.Outlined.Extension,
                title = "尚未安装扩展",
                subtitle = "导入扩展文件以增加更多实用工具",
                modifier = Modifier.padding(vertical = AppSpacing.sm),
            )
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = AppSpacing.lg),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
            )
        } else {
            plugins.forEachIndexed { index, plugin ->
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = AppSpacing.lg, vertical = AppSpacing.md),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(AppSpacing.md),
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                            ) {
                                Text(
                                    text = plugin.name,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                AppSoftBadge(text = "v${plugin.version}")
                            }
                            if (plugin.description.isNotBlank()) {
                                Text(
                                    text = plugin.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Switch(
                            checked = plugin.enabled,
                            onCheckedChange = { onTogglePlugin(plugin.id, it) },
                        )
                    }

                    FlowRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = AppSpacing.lg, end = AppSpacing.lg, bottom = AppSpacing.md),
                        horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                        verticalArrangement = Arrangement.spacedBy(AppSpacing.xs),
                    ) {
                        if (plugin.enabled && plugin.views.isNotEmpty()) {
                            plugin.views.forEach { view ->
                                val label = if (plugin.views.size == 1) {
                                    "打开视图"
                                } else {
                                    "打开视图 · ${view.title.ifBlank { view.id }}"
                                }
                                FilledTonalButton(
                                    onClick = { onOpenPluginView(plugin, view) },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.OpenInBrowser,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(label)
                                }
                            }
                        }
                        TextButton(onClick = { onUninstallPlugin(plugin.id) }) {
                            Text("卸载", color = MaterialTheme.colorScheme.error)
                        }
                    }

                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = AppSpacing.lg),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                    )
                }
            }
        }

        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = AppSpacing.lg, vertical = AppSpacing.md),
            horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.sm),
        ) {
            FilledTonalButton(onClick = onRequestImportPlugin) {
                Text("导入扩展")
            }
            OutlinedButton(
                onClick = onDisableAllPlugins,
                enabled = plugins.any { it.enabled },
            ) {
                Text("全部停用")
            }
        }
    }
}

@Composable
private fun BackupSection(
    onExportBackupJson: () -> Unit,
    onRequestImportBackupJson: () -> Unit,
) {
    AppSectionCard(title = "本地完整备份") {
        AppSettingRow(
            title = tr("settings.backup_export", "导出本地备份"),
            subtitle = "将所有任务、清单、习惯、纪念日与专注记录导出为本地备份文件",
            leading = {
                Icon(
                    imageVector = Icons.Outlined.Upload,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
            },
            trailing = {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            },
            showDivider = true,
            onClick = onExportBackupJson,
        )
        AppSettingRow(
            title = tr("settings.backup_import", "导入本地备份"),
            subtitle = "从备份文件恢复数据（将覆盖当前本地记录）",
            leading = {
                Icon(
                    imageVector = Icons.Outlined.Restore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(20.dp),
                )
            },
            trailing = {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            },
            onClick = onRequestImportBackupJson,
        )
    }
}

@Composable
private fun AvatarSection(
    settings: AppSettings,
    onUpdateSettings: (AppSettings) -> Unit,
    onStatusMessage: (String) -> Unit,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var avatarDraft by remember(settings.avatarLabel) { mutableStateOf(settings.avatarLabel) }

    val avatarBitmap = remember(settings.avatarImagePath) {
        if (settings.avatarImagePath.isBlank()) {
            null
        } else {
            runCatching {
                val file = File(settings.avatarImagePath)
                if (file.exists()) BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap() else null
            }.getOrNull()
        }
    }

    val pickAvatarLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val rawBytes = ctx.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: error("无法读取图片")
                    val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, boundsOpts)
                    val maxDim = maxOf(boundsOpts.outWidth, boundsOpts.outHeight).coerceAtLeast(1)
                    var sample = 1
                    while (maxDim / sample > 1024) sample *= 2

                    val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
                    val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOpts)
                        ?: error("图片格式不支持")

                    val side = minOf(decoded.width, decoded.height)
                    val startX = (decoded.width - side) / 2
                    val startY = (decoded.height - side) / 2
                    val square = Bitmap.createBitmap(decoded, startX, startY, side, side)
                    val finalSize = minOf(side, 256)
                    val scaled = if (side != finalSize) {
                        Bitmap.createScaledBitmap(square, finalSize, finalSize, true)
                    } else {
                        square
                    }

                    val outFile = File(ctx.filesDir, "avatar_${System.currentTimeMillis()}.png")
                    FileOutputStream(outFile).use { os ->
                        scaled.compress(Bitmap.CompressFormat.PNG, 92, os)
                    }
                    if (scaled !== square) scaled.recycle()
                    if (square !== decoded) square.recycle()
                    decoded.recycle()

                    // Clean up previous internal avatar file
                    if (settings.avatarImagePath.isNotBlank()) {
                        val old = File(settings.avatarImagePath)
                        if (old.exists() && old.parentFile == ctx.filesDir) {
                            runCatching { old.delete() }
                        }
                    }
                    outFile.absolutePath
                }
            }
            result.onSuccess { savedPath ->
                onUpdateSettings(settings.copy(avatarImagePath = savedPath))
                onStatusMessage("头像图片已更新")
            }.onFailure { err ->
                onStatusMessage("头像设置失败：${err.message}")
            }
        }
    }

    AppSectionCard(title = "头像显示") {
        AppSettingRow(
            title = "显示侧边栏头像",
            subtitle = "在左侧导航顶部显示个人头像或缩写徽章",
            trailing = {
                Switch(
                    checked = settings.showAvatar,
                    onCheckedChange = { onUpdateSettings(settings.copy(showAvatar = it)) },
                )
            },
            showDivider = true,
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = AppSpacing.lg, vertical = AppSpacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(AppSpacing.md),
        ) {
            val initials = settings.avatarLabel.take(2).uppercase().ifBlank { "BH" }
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
                    .clickable { pickAvatarLauncher.launch("image/*") },
                contentAlignment = Alignment.Center,
            ) {
                if (avatarBitmap != null) {
                    Image(
                        bitmap = avatarBitmap,
                        contentDescription = "头像预览",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Text(
                        text = initials,
                        color = MaterialTheme.colorScheme.onPrimary,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.xs),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilledTonalButton(onClick = { pickAvatarLauncher.launch("image/*") }) {
                        Text(if (avatarBitmap != null) "更换图片" else "选择图片")
                    }
                    if (settings.avatarImagePath.isNotBlank()) {
                        TextButton(
                            onClick = {
                                val oldPath = settings.avatarImagePath
                                onUpdateSettings(settings.copy(avatarImagePath = ""))
                                scope.launch(Dispatchers.IO) {
                                    val old = File(oldPath)
                                    if (old.exists() && old.parentFile == ctx.filesDir) {
                                        runCatching { old.delete() }
                                    }
                                }
                                onStatusMessage("已移除头像图片")
                            },
                        ) {
                            Text("移除")
                        }
                    }
                }
                Text(
                    text = "支持从相册选择图片，自动居中裁剪为圆形",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        HorizontalDivider(
            modifier = Modifier.padding(horizontal = AppSpacing.lg),
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = AppSpacing.lg, vertical = AppSpacing.md),
        ) {
            OutlinedTextField(
                value = avatarDraft,
                onValueChange = {
                    avatarDraft = it
                    onUpdateSettings(settings.copy(avatarLabel = it))
                },
                label = { Text("头像文字 / 昵称缩写（未设置图片时显示）") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OptionalAuthSection(
    settings: AppSettings,
    onUpdateSettings: (AppSettings) -> Unit,
    onStatusMessage: (String) -> Unit,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()

    var authUrlDraft by remember(settings.authBaseUrl) { mutableStateOf(settings.authBaseUrl) }
    var emailInput by remember(settings.authEmail) { mutableStateOf(settings.authEmail) }
    var passwordInput by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var otpInput by remember { mutableStateOf("") }
    var otpSent by remember { mutableStateOf(false) }

    AppSectionCard(title = "可选登录服务") {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = AppSpacing.lg, vertical = AppSpacing.md),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.md),
        ) {
            Text(
                text = "留空即纯本地运行，无需账号也能使用全部功能。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedTextField(
                value = authUrlDraft,
                onValueChange = {
                    authUrlDraft = it
                    onUpdateSettings(settings.copy(authBaseUrl = it))
                },
                label = { Text("服务器地址") },
                placeholder = { Text("填写登录服务网址") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            if (authUrlDraft.isNotBlank()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                if (settings.authToken.isBlank()) {
                    OutlinedTextField(
                        value = emailInput,
                        onValueChange = { emailInput = it },
                        label = { Text("邮箱") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = passwordInput,
                        onValueChange = { passwordInput = it },
                        label = { Text("密码") },
                        singleLine = true,
                        visualTransformation = if (passwordVisible) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
                        trailingIcon = {
                            IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                Icon(
                                    imageVector = if (passwordVisible) {
                                        Icons.Outlined.VisibilityOff
                                    } else {
                                        Icons.Outlined.Visibility
                                    },
                                    contentDescription = if (passwordVisible) "隐藏密码" else "显示密码",
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (otpSent) {
                        OutlinedTextField(
                            value = otpInput,
                            onValueChange = { otpInput = it },
                            label = { Text("6 位邮箱验证码") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                        verticalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                    ) {
                        if (!otpSent) {
                            Button(
                                onClick = {
                                    scope.launch {
                                        when (val r = AuthServiceClient.requestOtp(authUrlDraft, emailInput, passwordInput)) {
                                            is AuthResult.Success -> {
                                                otpSent = true
                                                onStatusMessage("验证码已发送")
                                            }
                                            is AuthResult.Error -> onStatusMessage(r.message)
                                        }
                                    }
                                },
                            ) {
                                Text("发送验证码")
                            }
                        } else {
                            Button(
                                onClick = {
                                    scope.launch {
                                        when (val r = AuthServiceClient.verifyOtp(authUrlDraft, otpInput)) {
                                            is AuthResult.Success -> {
                                                onUpdateSettings(settings.copy(authToken = r.data, authEmail = emailInput))
                                                otpSent = false
                                                passwordInput = ""
                                                otpInput = ""
                                                onStatusMessage("登录成功")
                                            }
                                            is AuthResult.Error -> onStatusMessage(r.message)
                                        }
                                    }
                                },
                            ) {
                                Text("验证登录")
                            }
                        }

                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    when (val r = AuthServiceClient.loginWithPasskey(ctx, authUrlDraft)) {
                                        is AuthResult.Success -> {
                                            onUpdateSettings(settings.copy(authToken = r.data))
                                            onStatusMessage("通行密钥登录成功")
                                        }
                                        is AuthResult.Error -> onStatusMessage(r.message)
                                    }
                                }
                            },
                        ) {
                            Text("通行密钥登录")
                        }
                    }
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                    ) {
                        AppSoftBadge(text = "已登录")
                        Text(
                            text = settings.authEmail.ifBlank { "已登录账号" },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                        verticalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                    ) {
                        FilledTonalButton(
                            onClick = {
                                scope.launch {
                                    when (val r = AuthServiceClient.bindPasskey(ctx, authUrlDraft, settings.authToken)) {
                                        is AuthResult.Success -> onStatusMessage("通行密钥已绑定")
                                        is AuthResult.Error -> onStatusMessage(r.message)
                                    }
                                }
                            },
                        ) {
                            Text("绑定本机通行密钥")
                        }
                        OutlinedButton(
                            onClick = {
                                val oldToken = settings.authToken
                                onUpdateSettings(settings.copy(authToken = ""))
                                scope.launch { AuthServiceClient.logout(authUrlDraft, oldToken) }
                                onStatusMessage("已退出登录")
                            },
                        ) {
                            Text("退出登录")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AboutSection() {
    AppSectionCard(title = "关于") {
        AppSettingRow(
            title = "Todo",
            subtitle = "本地优先极简待办",
            leading = {
                Icon(
                    imageVector = Icons.Outlined.Info,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
            },
            trailing = { AppSoftBadge(text = "v0.1.0") },
        )
    }
}

private class PluginReadOnlyBridge(
    private val summaryJson: String,
) {
    @JavascriptInterface
    fun getSummaryJson(): String = summaryJson
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun PluginSandboxWebViewDialog(
    plugin: PluginManifest,
    view: PluginViewContribution,
    allItems: List<TodoItem>,
    folders: List<TodoFolder>,
    pomodoroSessions: List<PomodoroSession>,
    onDismiss: () -> Unit,
) {
    val ctx = LocalContext.current
    val resolvedFile = remember(plugin.id, view.entryPath) {
        PluginRuntime.resolvePluginViewFile(ctx, plugin.id, view.entryPath)
    }
    val summaryJson = remember(plugin, allItems, folders, pomodoroSessions) {
        PluginRuntime.buildReadOnlySummaryJson(plugin, allItems, folders, pomodoroSessions)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .heightIn(min = 360.dp, max = 640.dp),
            shape = AppDialogDefaults.shape,
            color = AppDialogDefaults.containerColor,
            tonalElevation = AppDialogDefaults.tonalElevation,
            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = AppSpacing.lg, vertical = AppSpacing.md),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = view.title.ifBlank { plugin.name },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${plugin.name} · 预览页面",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = tr("action.close", "关闭"),
                        )
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                if (resolvedFile == null || !resolvedFile.exists()) {
                    AppEmptyState(
                        icon = Icons.Outlined.Extension,
                        title = "无法加载扩展页面",
                        subtitle = "扩展文件缺失或已损坏",
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    val allowedDirUri = remember(resolvedFile) {
                        resolvedFile.parentFile?.toURI()?.toString().orEmpty()
                    }
                    AndroidView(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        factory = { context ->
                            WebView(context).apply {
                                settings.javaScriptEnabled = true
                                settings.domStorageEnabled = false
                                settings.allowContentAccess = false
                                settings.allowFileAccess = true
                                @Suppress("DEPRECATION")
                                settings.allowFileAccessFromFileURLs = false
                                @Suppress("DEPRECATION")
                                settings.allowUniversalAccessFromFileURLs = false

                                addJavascriptInterface(PluginReadOnlyBridge(summaryJson), "TodoPluginBridge")

                                webViewClient = object : WebViewClient() {
                                    override fun shouldOverrideUrlLoading(
                                        view: WebView?,
                                        request: WebResourceRequest?,
                                    ): Boolean {
                                        val target = request?.url?.toString().orEmpty()
                                        return allowedDirUri.isBlank() || !target.startsWith(allowedDirUri)
                                    }
                                }

                                loadUrl(Uri.fromFile(resolvedFile).toString())
                            }
                        },
                        onRelease = { webView ->
                            webView.removeJavascriptInterface("TodoPluginBridge")
                            webView.destroy()
                        },
                    )
                }
            }
        }
    }
}
