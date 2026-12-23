# 扩展功能指南一：主题美化包（接口 A）与外挂语言包（i18n）

本文档完整说明 Todo 软件的两类外观与文案扩展方式，所有字段、范围与生效机制均与端侧源码 [`ThemePackEngine.kt`](../app/src/main/java/com/bh2xol/todo/core/theme/ThemePackEngine.kt)、[`TodoTheme.kt`](../app/src/main/java/com/bh2xol/todo/core/theme/TodoTheme.kt) 及 [`I18nManager.kt`](../app/src/main/java/com/bh2xol/todo/core/i18n/I18nManager.kt) 严格一致。

> **安全保护**：在「设置」中导入任何 `.zip` 主题包或 `.json` 语言包前，应用均会弹窗提示先导出本地 JSON 备份；解压过程中采用规范路径（canonical path）校验拦截 Zip-Slip 路径穿越攻击；任何时候都可在「设置 → 主题与扩展」一键**恢复默认主题**。

---

## 第一部分：接口 A —— 主题美化包（`.zip`）

主题美化包是**纯声明式配置与静态资源压缩包**，不包含任何可执行代码，导入后立即持久化到应用私有目录 `filesDir/active_theme/` 并即时热生效。

### 1.1 压缩包目录结构

```text
my-theme.zip
├── theme.json              # 【必填】位于 zip 根目录的主题清单与样式参数
└── assets/                 # 【可选】静态图片与图标资源（路径可自定义，需与 theme.json 一致）
    ├── bg_light.jpg        # 【可选】浅色模式背景图（jpg / png / webp）
    ├── bg_dark.jpg         # 【可选】深色模式背景图
    └── icons/              # 【可选】SVG 图标覆写文件
        ├── todo.svg
        └── calendar.svg
```

> **重要**：`theme.json` 必须位于压缩包**最顶层目录**（不要多套一层外层文件夹后再压缩），否则导入时会报错 `主题包缺少 theme.json`。

---

### 1.2 `theme.json` 完整字段规范

#### （1）顶层元数据字段

| 字段名 | 类型 | 必填 | 默认值 | 说明 |
| :--- | :--- | :--- | :--- | :--- |
| `schemaVersion` | Int | 否 | `1` | 规范版本号，当前固定填 `1` |
| `id` | String | 否 | `"custom.theme"` | 唯一标识（建议反向域名风格，如 `"author.sakura-mist"`）。注意：**非默认 ID 时会优先使用本主题的调色板，覆盖系统的 Material You 动态取色** |
| `name` | String | 否 | 同 `id` | 主题展示名称，导入成功提示及设置页卡片会展示此名称 |
| `author` | String | 否 | `"Custom"` | 作者名称 |
| `version` | String | 否 | `"1.0.0"` | 主题版本号 |
| `description` | String | 否 | `""` | 主题简介 |
| `tokens` | Object | 否 | 见下表 | 全局形状、字体、透明度与背景模糊令牌 |
| `light` | Object | 否 | `DefaultLightPalette` | 浅色模式调色板（缺少的字段自动回退到默认浅色色值） |
| `dark` | Object | 否 | `DefaultDarkPalette` | 深色模式调色板（缺少的字段自动回退到默认深色色值） |
| `backgrounds` | Object | 否 | `null` | 浅/深色背景图片相对路径 |
| `iconOverrides` | Object | 否 | `{}` | 自定义 SVG 图标相对路径映射 |

#### （2）`tokens` 样式令牌字段

| 字段名 | 类型 | 默认值 | 合法裁剪范围 | 端侧实际生效情况 |
| :--- | :--- | :--- | :--- | :--- |
| `cornerRadiusDp` | Int | `16` | `0 ~ 32` | **全局已生效**：驱动 Material 3 `Shapes`（`small = max(6, r*0.55)`, `medium = r`, `large = min(28, r*1.35)`） |
| `fontScale` | Float | `1.0` | `0.8 ~ 1.4` | **全局已生效**：对 `Typography`（`headline*`/`title*`/`body*`/`label*`）统一缩放 |
| `cardOpacity` | Float | `1.0` | 解析 `0.3 ~ 1.0`；渲染夹紧 `0.4 ~ 1.0` | **全局已生效**：通过 `cardSurfaceColor()` 控制全部卡片背景透明度，文字与边框保持不透明以确保可读性 |
| `backgroundBlurDp` | Int | `0` | `0 ~ 32` | **已生效（Android 12+ / API 31+）**：对 `backgrounds` 指定的背景图片施加高斯模糊（背景图整体以 `0.22` 透明度叠在最底层） |
| `cardSpacingDp` | Int | `10` | 解析 `2 ~ 24`；UI 夹紧 `4 ~ 24` | **部分生效**：当前已在 Todo 主卡片列表（`TodoScreen`）中生效，其余模块采用 `AppSpacing` 标准间距 |
| `listDensity` | String | `"comfortable"` | `"compact"` / `"comfortable"` / `"spacious"` | **已解析持久化，UI 预留**：解析器会保存该枚举值，但当前各页面列表行高尚未统一接入此令牌 |

#### （3）`light` / `dark` 调色板字段（12 个色彩位）

支持 `#RRGGBB`（自动补全不透明 `FF`）或 `#AARRGGBB` 十六进制颜色字符串。只需配置这 12 个语义色位，**端侧会自动通过 `ThemeContrast.resolveColorTokens` 推导出完整的 36 个 Material 3 `ColorScheme` 槽位**，并按 WCAG 2.1 对比度算法自动修正深色模式下的暗色表面文本对比度（保证 >= 4.5:1），不会漏出默认紫/薰衣草色残留：

| 字段名 | 浅色默认值 | 深色默认值 | 作用范围 |
| :--- | :--- | :--- | :--- |
| `primary` | `#2563EB` | `#60A5FA` | 主题强调色、选中态、按钮与今日圆圈 |
| `onPrimary` | `#FFFFFF` | `#0B2545` | 强调色上的文字/图标 |
| `surface` | `#F6F8FA` | `#0F1419` | 全局页面底色与 `background` |
| `surfaceContainer` | `#EEF2F6` | `#171E26` | 左侧导航栏、次级容器底色（系统自动衍生 High/Highest/Low/Lowest 5 个层次） |
| `card` | `#FFFFFF` | `#1E2732` | 卡片表面基准色（派生 `surfaceContainerLow`） |
| `onSurface` | `#1E293B` | `#E2E8F0` | 主标题、正文文字 |
| `mutedText` | `#64748B` | `#94A3B8` | 次要提示文字、占位符（派生 `onSurfaceVariant`） |
| `outline` | `#DDE4EC` | `#334155` | 卡片描边、分割线基准（同时派生半透明 `outlineVariant`） |
| `quadrantHigh` | `#DC2626` | `#F87171` | 高优先级旗帜 / 第一象限色 |
| `quadrantMedium` | `#D97706` | `#FBBF24` | 中优先级旗帜 / 第二象限色 |
| `quadrantLow` | `#16A34A` | `#4ADE80` | 低优先级旗帜 / 第三象限色 |
| `quadrantNone` | `#94A3B8` | `#94A3B8` | 无优先级旗帜 / 第四象限色 |

> 注：日历中的“休/班”角标色（红 `#DC2626` / 灰 `#64748B`）与任务条默认色板当前为固定柔和色，不随 `theme.json` 改动。

#### （4）`backgrounds` 与 `iconOverrides` 字段

```json
"backgrounds": {
  "lightImage": "assets/bg_light.jpg",
  "darkImage": "assets/bg_dark.jpg"
},
"iconOverrides": {
  "todo": "assets/icons/todo.svg",
  "calendar": "assets/icons/calendar.svg"
}
```

- **`backgrounds`**：两个字段均可选，填相对于压缩包根目录的路径；如果仅提供浅色或深色图，另一模式下保持纯色底。建议图片分辨率不超过 `1920px` 以免大图占用内存。
- **`iconOverrides`（客观说明）**：`ThemePackParser` 会校验路径并把对应的 `.svg` 文本读取到 `ThemePack.iconOverridesSvg` 中，但当前左侧导航栏仍使用内置矢量绘制（`RailIcons.kt`），尚未将外部 SVG 文本动态渲染覆盖到导航栏图标。

---

### 1.3 完整可直接使用的 `theme.json` 模板

新建目录 `sakura-mist/`，将以下内容保存为 `sakura-mist/theme.json`（可选在 `sakura-mist/assets/` 中放入 `bg_light.jpg` 与 `bg_dark.jpg`）：

```json
{
  "schemaVersion": 1,
  "id": "demo.soft-sage",
  "name": "柔雾鼠尾草",
  "author": "Community",
  "version": "1.0.0",
  "description": "低饱和度柔雾绿极简主题，适配平板长时间阅读",
  "tokens": {
    "cornerRadiusDp": 18,
    "cardSpacingDp": 12,
    "listDensity": "comfortable",
    "fontScale": 1.0,
    "cardOpacity": 0.92,
    "backgroundBlurDp": 12
  },
  "light": {
    "primary": "#2F6F5E",
    "onPrimary": "#FFFFFF",
    "surface": "#F4F7F5",
    "surfaceContainer": "#E9EFEA",
    "card": "#FFFFFF",
    "onSurface": "#1C2621",
    "mutedText": "#5C6B63",
    "outline": "#D4DFD8",
    "quadrantHigh": "#D94848",
    "quadrantMedium": "#D98A2B",
    "quadrantLow": "#2F855A",
    "quadrantNone": "#8A9890"
  },
  "dark": {
    "primary": "#74C6AF",
    "onPrimary": "#0A2920",
    "surface": "#0E1411",
    "surfaceContainer": "#151E19",
    "card": "#1C2721",
    "onSurface": "#E3ECE7",
    "mutedText": "#90A197",
    "outline": "#2E3D35",
    "quadrantHigh": "#F88B8B",
    "quadrantMedium": "#F6C46A",
    "quadrantLow": "#6EE7B7",
    "quadrantNone": "#8A9890"
  },
  "backgrounds": {
    "lightImage": "assets/bg_light.jpg",
    "darkImage": "assets/bg_dark.jpg"
  }
}
```

### 1.4 打包与导入步骤

1. **打包为 `.zip`（必须在包含 `theme.json` 的目录内部压缩）**：
   - **Linux / macOS**：
     ```bash
     cd sakura-mist && zip -r ../soft-sage-theme.zip .
     ```
   - **Windows PowerShell**：
     ```powershell
     Compress-Archive -Path .\sakura-mist\* -DestinationPath .\soft-sage-theme.zip -Force
     ```
2. **手机 / 平板导入**：
   - 将 `soft-sage-theme.zip` 传至设备；
   - 打开 Todo → **设置 → 主题与扩展 → 主题美化包（接口 A）→ 导入主题包 (.zip)**；
   - 按弹窗提示可先备份数据，随后选择 `.zip` 即可实时热切换主题；
   - 不满意时点击**恢复默认主题**即可一键还原并清除 `active_theme/` 缓存。

---

## 第二部分：外挂多语言包（i18n，`.json`）

Todo 全部界面核心词条均通过 [`I18nManager.kt`](../app/src/main/java/com/bh2xol/todo/core/i18n/I18nManager.kt) 从 JSON 词条表加载。内置 `zh-CN`（[`zh-CN.json`](../app/src/main/assets/i18n/zh-CN.json)）与 `en-US`（[`en-US.json`](../app/src/main/assets/i18n/en-US.json)），用户可一键导出全量词条模板并翻译成任意语言导入。

### 2.1 `.json` 格式规范

```json
{
  "schemaVersion": 1,
  "locale": "ja-JP",
  "displayName": "日本語",
  "author": "Community",
  "strings": {
    "nav.todo": "タスク",
    "nav.calendar": "カレンダー",
    "nav.search": "検索",
    "nav.quadrant": "4象限",
    "nav.pomodoro": "ポモドーロ",
    "nav.habit": "習慣",
    "nav.countdown": "記念日",
    "nav.assistant": "アシスタント",
    "nav.settings": "設定",
    "todo.today": "今日",
    "todo.inbox": "インボックス"
  }
}
```

### 2.2 字段说明与回退规则

- **`locale`**（必填）：语言编码，如 `fr-FR`、`ja-JP`、`de-DE`、`zh-TW`。文件会清洗字符后存入 `filesDir/i18n/<locale>.json`。若与内置 `zh-CN` / `en-US` 同名则会覆盖列表中的对应项。
- **`displayName`**：在「设置 → 语言」列表中展示的名称。
- **`strings`**（必填）：键值对对象。**支持增量翻译**——任何未填写的 key 会自动回退到内置默认语言包（`zh-CN.json`）以及代码中指定的兜底文本，不会出现空白或崩溃。
- **注意格式占位符**：部分词条含 `%s` 或 `%d`（例如 `"todo.completed_snackbar": "已完成「%s」"`），翻译时需保留占位符位置。

### 2.3 制作与导入步骤（最简单流程）

1. 在 Todo 中进入 **设置 → 常规与外观 → 语言 → 导出默认语言模板 (.json)**，导出全量最新 key（目前已覆盖导航、待办、四象限、番茄钟、习惯、纪念日、日历、设置等模块的全部 key）。
2. 修改 `locale`、`displayName`、`author` 并翻译 `strings` 中的文案。
3. 在同一位置点击 **导入自定义语言包 (.json)**，选中编辑好的 JSON 文件即刻切换生效。
