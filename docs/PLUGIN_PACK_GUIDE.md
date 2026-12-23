# 扩展功能指南二：功能插件包（接口 B，`.zip`）

本文档完整说明 Todo 软件本体功能插件（接口 B）的包结构、权限模型、WebView 只读数据桥接、Webhook 事件钩子、沙盒限制与完整可运行示例，所有细节均与 [`PluginManager.kt`](../app/src/main/java/com/bh2xol/todo/core/plugin/PluginManager.kt)、[`PluginRuntime.kt`](../app/src/main/java/com/bh2xol/todo/core/plugin/PluginRuntime.kt) 及 [`SettingsScreen.kt`](../app/src/main/java/com/bh2xol/todo/feature/settings/SettingsScreen.kt) 保持 100% 一致。

> **定位区分**：**接口 B 插件**用于扩展 Todo 软件本体（在「设置 → 主题与扩展」安装管理）；**AI 助手的 Skill 与远程 MCP** 在「助手」页面配置，两者完全独立。

---

## 一、压缩包目录结构与安装机制

```text
my-plugin.zip
├── plugin.json             # 【必填】位于 zip 根目录的插件清单
└── ui/                     # 【可选】本地 HTML/JS/CSS 扩展页面（路径需与 contributions.views[].entry 一致）
    └── panel.html
```

- **安装与存储**：导入时先在 `filesDir/plugins/_staging_<timestamp>` 解压并执行规范路径（canonical path）Zip-Slip 校验，校验 `plugin.json` 通过后原子重命名至 `filesDir/plugins/<safe_id>/`。同 `id` 插件重复导入会覆盖升级。
- **启用 / 禁用 / 安全模式**：可在「设置 → 主题与扩展 → 功能插件包（接口 B）」单独立即开启/关闭、卸载，或点击**安全模式：一键停用全部扩展**（禁用状态记录于 `todo_plugin_prefs`）。

---

## 二、`plugin.json` 完整字段规范

```json
{
  "schemaVersion": 1,
  "id": "demo.weekly-report",
  "name": "周报预览与导出",
  "author": "Community",
  "version": "1.0.0",
  "description": "汇总已完成任务并生成 Markdown 周报，支持任务完成事件推送 Webhook",
  "permissions": [
    "todo.read",
    "folder.read",
    "pomodoro.read",
    "network.webhook"
  ],
  "contributions": {
    "views": [
      {
        "id": "weekly_summary",
        "title": "打开周报预览",
        "entry": "ui/panel.html"
      }
    ],
    "hooks": [
      {
        "event": "task.completed",
        "type": "webhook",
        "url": "https://example.com/webhook/todo",
        "method": "POST"
      }
    ]
  }
}
```

### 2.1 字段详解

| 字段路径 | 类型 | 必填 | 默认值 | 说明 |
| :--- | :--- | :--- | :--- | :--- |
| `schemaVersion` | Int | 否 | `1` | 清单版本，当前固定 `1` |
| `id` | String | **是** | 无 | 唯一标识，非空。入库目录名会清洗为 `[A-Za-z0-9._-]` |
| `name` | String | 否 | 同 `id` | 插件显示名称 |
| `author` | String | 否 | `"Custom"` | 作者 |
| `version` | String | 否 | `"1.0.0"` | 插件版本 |
| `description` | String | 否 | `""` | 插件功能说明 |
| `permissions` | String[] | 否 | `[]` | 权限声明列表，未声明则运行时不会注入对应数据/不放行请求 |
| `contributions.views` | Object[] | 否 | `[]` | 在插件卡片内展示的可点击入口，点击后在内置沙盒 WebView 弹窗打开 |
| `views[].id` | String | 否 | `""` | 视图 ID |
| `views[].title` | String | 否 | `"插件视图"` | 按钮与弹窗标题 |
| `views[].entry` | String | **是** | `""` | 相对于插件包根目录的 HTML 入口路径（如 `"ui/panel.html"`） |
| `contributions.hooks` | Object[] | 否 | `[]` | 事件异步钩子列表 |
| `hooks[].event` | String | **是** | `""` | 监听的事件名（见第四节） |
| `hooks[].type` | String | 否 | `"webhook"` | 当前运行时仅执行 `"webhook"` 类型 |
| `hooks[].url` | String | **是** | `""` | 目标 URL（仅放行 `http://` 与 `https://`） |

### 2.2 权限矩阵（客观说明）

| 权限字符串 | 当前运行时的真实行为 |
| :--- | :--- |
| `todo.read` | **已生效**：允许在 `TodoPluginBridge.getSummaryJson()` 中注入 `items` 数组（任务/大纲子项） |
| `folder.read` | **已生效**：允许在 `TodoPluginBridge.getSummaryJson()` 中注入 `folders` 数组（清单列表） |
| `pomodoro.read` | **已生效**：允许在 `TodoPluginBridge.getSummaryJson()` 中注入 `pomodoroSessions` 数组（专注记录） |
| `network.webhook` | **已生效**：允许 `PluginRuntime.dispatchEvent` 在任务事件触发时向 `hooks[].url` 发起异步 POST 请求 |
| `todo.write` / `folder.write` | **规范预留**：当前仅作为只读沙盒安全基线，Bridge 尚未向第三方插件开放写回数据库接口 |

> **未实现特性说明**：`contributions.exporters` 与本地 `scripts/*.js` 运行时目前尚在扩展规划中，当前导出能力请在 `views` 的沙盒 HTML 页面内通过前端 Blob 下载或剪贴板复制实现（见第六节完整示例）。

---

## 三、WebView 沙盒视图与 `TodoPluginBridge` 数据协议

### 3.1 沙盒安全限制

在设置页点击插件的视图入口后，宿主会拉起受控 `WebView` 弹窗（`PluginSandboxWebViewDialog`）：
- **只允许加载本插件目录内的文件**：`shouldOverrideUrlLoading` 会拦截跳出当前入口页面父目录（`allowedDirUri`）的所有外部链接或跨包跳转；
- **开启 JavaScript，禁用高危本地能力**：
  - `javaScriptEnabled = true`
  - `domStorageEnabled = false`
  - `allowContentAccess = false`
  - `allowFileAccessFromFileURLs = false`
  - `allowUniversalAccessFromFileURLs = false`
- **注入唯一桥接对象**：`window.TodoPluginBridge`（Release 正式版已配置 ProGuard/R8 保留 `@JavascriptInterface` 方法，不会因混淆失效）。

### 3.2 `window.TodoPluginBridge.getSummaryJson()` 返回结构

调用 `JSON.parse(window.TodoPluginBridge.getSummaryJson())` 可获取如下 JSON 对象（未授权对应 `*.read` 权限的数组字段不会出现在结果中）：

```json
{
  "pluginId": "demo.weekly-report",
  "permissions": ["todo.read", "folder.read", "pomodoro.read"],
  "generatedAtMillis": 1766500000000,
  "folders": [
    {
      "id": "inbox",
      "name": "收集箱",
      "kind": "INBOX",
      "isPinned": false,
      "isHidden": false,
      "colorHex": 4280647659
    }
  ],
  "items": [
    {
      "id": "uuid-1",
      "folderId": "inbox",
      "parentId": null,
      "title": "重构日历模块",
      "priority": "HIGH",
      "status": "COMPLETED",
      "isPinned": false,
      "startAtMillis": 1766451600000,
      "endAtMillis": 1766484000000,
      "tags": ["Android", "UI"],
      "completedAtMillis": 1766490000000
    }
  ],
  "pomodoroSessions": [
    {
      "id": "session-1",
      "taskId": "uuid-1",
      "durationMinutes": 25,
      "startedAtMillis": 1766460000000,
      "completedAtMillis": 1766461500000
    }
  ]
}
```

- **`priority` 枚举值**：`"HIGH"` | `"MEDIUM"` | `"LOW"` | `"NONE"`
- **`status` 枚举值**：`"ACTIVE"` | `"COMPLETED"` | `"ABANDONED"`
- **`folder.kind` 枚举值**：`"TODAY"` | `"INBOX"` | `"SUBSCRIBED_CALENDAR"` | `"CUSTOM"`

---

## 四、Webhook 事件钩子契约

当**已启用**的插件在 `permissions` 中声明了 `"network.webhook"`，且 `contributions.hooks` 中存在匹配 `event` 且 `type == "webhook"` 的条目时，`PluginRuntime.dispatchEvent` 会在 `Dispatchers.IO` 协程异步发送 HTTP `POST` 请求（连接超时 8s、读取超时 10s，失败静默忽略，不会阻塞或崩溃主应用）。

### 4.1 当前实际触发的事件

| 事件名 (`event`) | 触发时机 | `payload` 示例 |
| :--- | :--- | :--- |
| `task.updated` | 在 Todo 列表、日历视图创建/修改/拖拽任务后 | `{"folderId": "inbox"}`、`{"source": "calendar"}` 或 `{"id": "...", "title": "..."}` |
| `task.completed` | 在四象限等页面将任务状态标记为完成时 | `{"id": "...", "title": "..."}` |

### 4.2 请求头与请求体

- **HTTP Headers**：
  - `Content-Type: application/json; charset=utf-8`
  - `X-Todo-Plugin-Id: <插件 id>`
  - `X-Todo-Event: <事件名>`
- **HTTP Body**：
  ```json
  {
    "event": "task.completed",
    "timestamp": 1766500000000,
    "payload": {
      "id": "task-uuid",
      "title": "完成周报整理"
    }
  }
  ```

---

## 五、完整可运行示例：任务统计与 Markdown 周报插件

下面提供一个**无需任何构建工具、直接打包就能在 Todo 中使用**的插件示例（含任务汇总、专注时长统计与一键复制 Markdown 周报）。

### 5.1 `weekly-report-plugin/plugin.json`

```json
{
  "schemaVersion": 1,
  "id": "demo.weekly-report",
  "name": "任务统计与周报",
  "author": "BH2XOL",
  "version": "1.0.0",
  "description": "统计当前已完成/待办任务与番茄专注分钟数，并生成 Markdown 周报",
  "permissions": [
    "todo.read",
    "folder.read",
    "pomodoro.read"
  ],
  "contributions": {
    "views": [
      {
        "id": "summary_view",
        "title": "查看统计与周报",
        "entry": "ui/panel.html"
      }
    ],
    "hooks": []
  }
}
```

### 5.2 `weekly-report-plugin/ui/panel.html`

```html
<!DOCTYPE html>
<html lang="zh-CN">
<head>
  <meta charset="UTF-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
  <title>周报统计</title>
  <style>
    :root { color-scheme: light dark; }
    body {
      font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", sans-serif;
      margin: 0; padding: 16px; line-height: 1.5;
      background: transparent; color: #1e293b;
    }
    @media (prefers-color-scheme: dark) {
      body { color: #e2e8f0; }
      .card { background: rgba(255,255,255,0.06); border-color: rgba(255,255,255,0.12); }
      textarea { background: rgba(0,0,0,0.25); color: #e2e8f0; border-color: rgba(255,255,255,0.15); }
    }
    .grid { display: grid; grid-template-columns: repeat(3, 1fr); gap: 10px; margin-bottom: 14px; }
    .card {
      padding: 12px; border-radius: 12px;
      border: 1px solid rgba(100,116,139,0.25);
      background: rgba(100,116,139,0.06);
    }
    .num { font-size: 22px; font-weight: 700; }
    .label { font-size: 12px; opacity: 0.72; }
    textarea {
      width: 100%; box-sizing: border-box; height: 220px; padding: 10px;
      border-radius: 10px; border: 1px solid rgba(100,116,139,0.3);
      font-family: monospace; font-size: 12px;
    }
    button {
      margin-top: 10px; padding: 8px 16px; border: none; border-radius: 8px;
      background: #2563eb; color: #fff; font-weight: 600; cursor: pointer;
    }
    #msg { margin-left: 10px; font-size: 12px; opacity: 0.8; }
  </style>
</head>
<body>
  <div class="grid">
    <div class="card"><div class="num" id="doneCount">-</div><div class="label">已完成任务</div></div>
    <div class="card"><div class="num" id="activeCount">-</div><div class="label">进行中任务</div></div>
    <div class="card"><div class="num" id="focusMin">-</div><div class="label">累计专注(分)</div></div>
  </div>
  <textarea id="md" readonly></textarea>
  <div>
    <button onclick="copyMd()">复制 Markdown 周报</button>
    <span id="msg"></span>
  </div>

  <script>
    (function () {
      if (!window.TodoPluginBridge || !window.TodoPluginBridge.getSummaryJson) {
        document.getElementById('md').value = '未检测到 TodoPluginBridge，请在 Todo 应用插件视图中打开。';
        return;
      }
      const data = JSON.parse(window.TodoPluginBridge.getSummaryJson());
      const items = data.items || [];
      const folders = Object.fromEntries((data.folders || []).map(f => [f.id, f.name]));
      const sessions = data.pomodoroSessions || [];

      const now = Date.now();
      const weekAgo = now - 7 * 24 * 3600 * 1000;
      const done = items.filter(i => i.status === 'COMPLETED');
      const active = items.filter(i => i.status === 'ACTIVE');
      const recentDone = done.filter(i => !i.completedAtMillis || i.completedAtMillis >= weekAgo);
      const totalMinutes = sessions.reduce((acc, s) => acc + (s.durationMinutes || 0), 0);

      document.getElementById('doneCount').textContent = done.length;
      document.getElementById('activeCount').textContent = active.length;
      document.getElementById('focusMin').textContent = totalMinutes;

      const lines = [
        '# 本周任务总结',
        '',
        `- 已完成：${done.length} 项（近 7 天 ${recentDone.length} 项）`,
        `- 进行中：${active.length} 项`,
        `- 累计专注：${totalMinutes} 分钟`,
        '',
        '## 已完成明细',
        ...recentDone.map(i => `- [x] ${i.title}（${folders[i.folderId] || '未分类'}）`),
        '',
        '## 待办跟进',
        ...active.slice(0, 20).map(i => `- [ ] ${i.title}（${folders[i.folderId] || '未分类'}）`),
      ];
      document.getElementById('md').value = lines.join('\n');
    })();

    function copyMd() {
      const el = document.getElementById('md');
      el.select();
      try {
        navigator.clipboard?.writeText(el.value);
        document.getElementById('msg').textContent = '已复制到剪贴板';
      } catch (e) {
        document.execCommand('copy');
        document.getElementById('msg').textContent = '已复制';
      }
    }
  </script>
</body>
</html>
```

### 5.3 打包与安装

1. **打包为 `.zip`（确保 `plugin.json` 位于压缩包根目录）**：
   - **Linux / macOS**：
     ```bash
     cd weekly-report-plugin && zip -r ../weekly-report-plugin.zip .
     ```
   - **Windows PowerShell**：
     ```powershell
     Compress-Archive -Path .\weekly-report-plugin\* -DestinationPath .\weekly-report-plugin.zip -Force
     ```
2. **在应用中安装**：
   - 进入 **设置 → 主题与扩展 → 功能插件包（接口 B）→ 导入扩展包 (.zip)**；
   - 按提醒导出备份后选择 `weekly-report-plugin.zip`；
   - 安装后在插件卡片中点击「查看统计与周报」即可弹出沙盒预览页面。
