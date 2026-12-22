package com.bh2xol.todo.feature.settings

import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bh2xol.todo.core.auth.AuthResult
import com.bh2xol.todo.core.auth.AuthServiceClient
import com.bh2xol.todo.core.i18n.I18nManager
import com.bh2xol.todo.core.i18n.LanguagePack
import com.bh2xol.todo.core.model.FolderKind
import com.bh2xol.todo.core.model.NavModule
import com.bh2xol.todo.core.model.TodoFolder
import com.bh2xol.todo.core.plugin.PluginManifest
import com.bh2xol.todo.core.settings.AppSettings
import com.bh2xol.todo.core.settings.TimeFormatPreference
import com.bh2xol.todo.core.settings.TimeZoneRolloverPreference
import com.bh2xol.todo.core.settings.WeekStartPreference
import com.bh2xol.todo.core.theme.DarkModePreference
import com.bh2xol.todo.core.theme.ThemePack
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

enum class ImportKind {
    THEME_ZIP,
    PLUGIN_ZIP,
    LANGUAGE_JSON,
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    i18n: I18nManager,
    activePack: LanguagePack,
    themePack: ThemePack,
    darkMode: DarkModePreference,
    useDynamicColor: Boolean,
    plugins: List<PluginManifest>,
    folders: List<TodoFolder>,
    onUpdateSettings: (AppSettings) -> Unit,
    onSelectLocale: (String) -> Unit,
    onDarkModeChange: (DarkModePreference) -> Unit,
    onDynamicColorChange: (Boolean) -> Unit,
    onRequestImportWithBackupWarning: (ImportKind) -> Unit,
    onResetTheme: () -> Unit,
    onTogglePlugin: (String, Boolean) -> Unit,
    onDisableAllPlugins: () -> Unit,
    onUninstallPlugin: (String) -> Unit,
    onToggleFolderPin: (TodoFolder) -> Unit,
    onExportBackupJson: () -> Unit,
    onExportLanguageTemplate: () -> Unit,
    onStatusMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()

    var avatarDraft by remember(settings.avatarLabel) { mutableStateOf(settings.avatarLabel) }
    var authUrlDraft by remember(settings.authBaseUrl) { mutableStateOf(settings.authBaseUrl) }
    var syncUrlDraft by remember(settings.syncBaseUrl) { mutableStateOf(settings.syncBaseUrl) }

    var emailInput by remember(settings.authEmail) { mutableStateOf(settings.authEmail) }
    var passwordInput by remember { mutableStateOf("") }
    var otpInput by remember { mutableStateOf("") }
    var otpSent by remember { mutableStateOf(false) }

    var pendingImport by remember { mutableStateOf<ImportKind?>(null) }

    val availableLangs = remember(activePack) { i18n.listAvailablePacks() }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text(i18n.tr("settings.title", activePack), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }

        // 1. Avatar & Optional Cloud/Auth (Blank = Local-only mode)
        item {
            SettingsCard("头像与可选云库认证（全部留空即纯本地运行）") {
                OutlinedTextField(
                    value = avatarDraft,
                    onValueChange = {
                        avatarDraft = it
                        onUpdateSettings(settings.copy(avatarLabel = it))
                    },
                    label = { Text("头像显示文字 / 昵称缩写") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = authUrlDraft,
                    onValueChange = {
                        authUrlDraft = it
                        onUpdateSettings(settings.copy(authBaseUrl = it))
                    },
                    label = { Text("验证服务网址（例如 https://auth.bh2xol.com，留空不登录）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = syncUrlDraft,
                    onValueChange = {
                        syncUrlDraft = it
                        onUpdateSettings(settings.copy(syncBaseUrl = it))
                    },
                    label = { Text("云库服务地址（留空则仅本地存储，不同步）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                if (authUrlDraft.isNotBlank()) {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                    if (settings.authToken.isBlank()) {
                        OutlinedTextField(
                            value = emailInput,
                            onValueChange = { emailInput = it },
                            label = { Text("白名单邮箱") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = passwordInput,
                            onValueChange = { passwordInput = it },
                            label = { Text("管理员密码") },
                            singleLine = true,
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
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (!otpSent) {
                                Button(onClick = {
                                    scope.launch {
                                        when (val r = AuthServiceClient.requestOtp(authUrlDraft, emailInput, passwordInput)) {
                                            is AuthResult.Success -> {
                                                otpSent = true
                                                onStatusMessage("验证码已发送")
                                            }
                                            is AuthResult.Error -> onStatusMessage(r.message)
                                        }
                                    }
                                }) { Text("发送验证码") }
                            } else {
                                Button(onClick = {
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
                                }) { Text("验证登录") }
                            }

                            OutlinedButton(onClick = {
                                scope.launch {
                                    when (val r = AuthServiceClient.loginWithPasskey(ctx, authUrlDraft)) {
                                        is AuthResult.Success -> {
                                            onUpdateSettings(settings.copy(authToken = r.data))
                                            onStatusMessage("Passkey 登录成功")
                                        }
                                        is AuthResult.Error -> onStatusMessage(r.message)
                                    }
                                }
                            }) { Text("Passkey 登录") }
                        }
                    } else {
                        Text("已连接账号会话", color = MaterialTheme.colorScheme.primary, fontSize = 13.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = {
                                scope.launch {
                                    when (val r = AuthServiceClient.bindPasskey(ctx, authUrlDraft, settings.authToken)) {
                                        is AuthResult.Success -> onStatusMessage("Passkey 绑定成功")
                                        is AuthResult.Error -> onStatusMessage(r.message)
                                    }
                                }
                            }) { Text("绑定当前设备 Passkey") }
                            OutlinedButton(onClick = {
                                val oldToken = settings.authToken
                                onUpdateSettings(settings.copy(authToken = ""))
                                scope.launch { AuthServiceClient.logout(authUrlDraft, oldToken) }
                                onStatusMessage("已注销")
                            }) { Text("退出登录") }
                        }
                    }
                }
            }
        }

        // 2. Hide Sidebar Features (can hide all except Settings)
        item {
            SettingsCard("隐藏侧边功能（除「设置」外均可隐藏）") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("显示头像")
                    Switch(
                        checked = settings.showAvatar,
                        onCheckedChange = { onUpdateSettings(settings.copy(showAvatar = it)) },
                    )
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    NavModule.entries.filter { it.hideable }.forEach { module ->
                        val isVisible = module !in settings.hiddenModules
                        FilterChip(
                            selected = isVisible,
                            onClick = {
                                val next = settings.hiddenModules.toMutableSet()
                                if (isVisible) next.add(module) else next.remove(module)
                                onUpdateSettings(settings.copy(hiddenModules = next))
                            },
                            label = { Text(i18n.tr("nav.${module.key}", activePack), fontSize = 12.sp) },
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = {
                        val allHideable = NavModule.entries.filter { it.hideable }.toSet()
                        onUpdateSettings(settings.copy(hiddenModules = allHideable, showAvatar = false))
                    }) { Text("一键仅留设置") }
                    OutlinedButton(onClick = {
                        onUpdateSettings(settings.copy(hiddenModules = emptySet(), showAvatar = true))
                    }) { Text("全部恢复显示") }
                }
            }
        }

        // 3. Layout & Todo Directory Pinned Adjustments
        item {
            SettingsCard("Todo 布局与目录顶置调整") {
                val pct = (settings.defaultDetailPaneFraction * 100).roundToInt()
                Text("最右侧主想法详情页默认宽度：$pct%", fontSize = 13.sp)
                Slider(
                    value = settings.defaultDetailPaneFraction,
                    onValueChange = { onUpdateSettings(settings.copy(defaultDetailPaneFraction = it)) },
                    valueRange = 0.32f..0.72f,
                )
                Text("目录置顶控制（默认顶置今天/收集箱/订阅日历）", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    folders.forEach { folder ->
                        FilterChip(
                            selected = folder.isPinned,
                            onClick = { onToggleFolderPin(folder) },
                            label = {
                                val prefix = if (folder.isPinned) "顶置 · " else ""
                                Text("$prefix${folder.name}", fontSize = 12.sp)
                            },
                        )
                    }
                }
            }
        }

        // 4. External i18n Language Packs
        item {
            SettingsCard("多语言 (i18n 外挂 JSON 语言包)") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    availableLangs.forEach { pack ->
                        FilterChip(
                            selected = pack.locale == activePack.locale,
                            onClick = { onSelectLocale(pack.locale) },
                            label = { Text("${pack.displayName} (${pack.locale})", fontSize = 12.sp) },
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { pendingImport = ImportKind.LANGUAGE_JSON }) { Text("导入自定义语言包 (.json)") }
                    OutlinedButton(onClick = onExportLanguageTemplate) { Text("导出语言模板") }
                }
            }
        }

        // 5. Time & Calendar Preferences (Follow System vs Custom)
        item {
            SettingsCard("时间与日历偏好（支持跟随系统 / 自定义）") {
                Text("时间制式", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        TimeFormatPreference.SYSTEM to "跟随系统",
                        TimeFormatPreference.HOUR_24 to "自定义 24小时",
                        TimeFormatPreference.HOUR_12 to "自定义 12小时",
                    ).forEach { (pref, label) ->
                        FilterChip(
                            selected = settings.timeFormat == pref,
                            onClick = { onUpdateSettings(settings.copy(timeFormat = pref)) },
                            label = { Text(label, fontSize = 12.sp) },
                        )
                    }
                }

                Text("每周起始日", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        WeekStartPreference.SYSTEM to "跟随系统",
                        WeekStartPreference.MONDAY to "自定义 周一",
                        WeekStartPreference.SUNDAY to "自定义 周日",
                        WeekStartPreference.SATURDAY to "自定义 周六",
                    ).forEach { (pref, label) ->
                        FilterChip(
                            selected = settings.weekStart == pref,
                            onClick = { onUpdateSettings(settings.copy(weekStart = pref)) },
                            label = { Text(label, fontSize = 12.sp) },
                        )
                    }
                }

                Text("时区与跨天基准", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = settings.timeZoneMode == TimeZoneRolloverPreference.SYSTEM,
                        onClick = { onUpdateSettings(settings.copy(timeZoneMode = TimeZoneRolloverPreference.SYSTEM)) },
                        label = { Text("跟随系统时间", fontSize = 12.sp) },
                    )
                    FilterChip(
                        selected = settings.timeZoneMode == TimeZoneRolloverPreference.CUSTOM,
                        onClick = { onUpdateSettings(settings.copy(timeZoneMode = TimeZoneRolloverPreference.CUSTOM)) },
                        label = { Text("自定义跨天 (${settings.customRolloverHour}:00)", fontSize = 12.sp) },
                    )
                }
            }
        }

        // 6. Interface A: Theme Pack (.zip)
        item {
            SettingsCard("接口 A · 主题美化包（当前：${themePack.name}）") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        DarkModePreference.SYSTEM to "跟随系统明暗",
                        DarkModePreference.LIGHT to "浅色",
                        DarkModePreference.DARK to "深色",
                    ).forEach { (m, label) ->
                        FilterChip(
                            selected = darkMode == m,
                            onClick = { onDarkModeChange(m) },
                            label = { Text(label, fontSize = 12.sp) },
                        )
                    }
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Android 12+ 动态取色", fontSize = 13.sp)
                        Switch(checked = useDynamicColor, onCheckedChange = onDynamicColorChange)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { pendingImport = ImportKind.THEME_ZIP }) { Text("导入主题包 (.zip)") }
                    OutlinedButton(onClick = onResetTheme) { Text("恢复默认主题") }
                }
            }
        }

        // 7. Interface B: Feature Extension Plugin Pack (.zip)
        item {
            SettingsCard("接口 B · 设置扩展功能插件 (.zip)") {
                if (plugins.isEmpty()) {
                    Text("尚未导入功能插件", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    plugins.forEach { plugin ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${plugin.name} v${plugin.version}", fontWeight = FontWeight.Medium, fontSize = 13.sp)
                                Text(plugin.description.ifBlank { plugin.id }, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(checked = plugin.enabled, onCheckedChange = { onTogglePlugin(plugin.id, it) })
                            TextButton(onClick = { onUninstallPlugin(plugin.id) }) {
                                Text("卸载", color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                            }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { pendingImport = ImportKind.PLUGIN_ZIP }) { Text("导入功能插件 (.zip)") }
                    OutlinedButton(onClick = onDisableAllPlugins) { Text("安全禁用全部插件") }
                }
            }
        }

        // 8. Local Reminders & JSON Backup
        item {
            SettingsCard("本地定时提醒与 JSON 数据备份") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("启用本地任务定时通知", fontSize = 13.sp)
                    Switch(
                        checked = settings.enableLocalReminders,
                        onCheckedChange = { onUpdateSettings(settings.copy(enableLocalReminders = it)) },
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onExportBackupJson) { Text("导出本地 JSON 备份") }
                    OutlinedButton(onClick = {
                        runCatching {
                            ctx.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                        }
                    }) { Text("电池后台保活设置") }
                }
            }
        }
    }

    // Mandatory backup warning dialog before importing any third-party theme / plugin / language pack
    pendingImport?.let { kind ->
        AlertDialog(
            onDismissRequest = { pendingImport = null },
            title = { Text(i18n.tr("backup.import_warning_title", activePack)) },
            text = { Text(i18n.tr("backup.import_warning_body", activePack)) },
            confirmButton = {
                TextButton(onClick = {
                    pendingImport = null
                    onRequestImportWithBackupWarning(kind)
                }) { Text(i18n.tr("backup.continue_import", activePack)) }
            },
            dismissButton = {
                TextButton(onClick = {
                    pendingImport = null
                    onExportBackupJson()
                }) { Text(i18n.tr("backup.go_backup", activePack)) }
            },
        )
    }
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(title, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = MaterialTheme.colorScheme.primary)
            content()
        }
    }
}
