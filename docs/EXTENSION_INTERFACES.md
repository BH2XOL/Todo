# 开放扩展接口与外挂语言包规范（v1.0）

本文档定义本软件的三类可导入扩展格式，方便用户与开发者制作自己的**主题美化包（接口 A）**、**功能插件包（接口 B）**以及**外挂多语言包（i18n）**。

> **安全提示**：导入任何第三方 `.zip` 主题包、功能插件包或 `.json` 语言包前，软件都会弹窗提醒用户先通过「设置 → 数据备份」导出本地 JSON 备份，并支持一键「恢复默认主题 / 安全模式禁用全部插件」。

---

## 1. 接口 A：主题美化包（Theme Pack，`.zip`）

主题包为**纯声明式样式覆写包**，不包含可执行代码，导入后即时热生效。

### 1.1 压缩包目录结构

```text
my-theme.zip
├── theme.json          # 必填：主题元数据与样式 Token
├── assets/             # 可选：静态资源
│   ├── bg_light.jpg    # 可选：浅色背景图
│   ├── bg_dark.jpg     # 可选：深色背景图
│   └── icons/          # 可选：覆写左侧栏图标的 SVG 文件（按模块名匹配）
│       ├── todo.svg
│       ├── calendar.svg
│       └── ...
```

### 1.2 `theme.json` 字段规范

```json
{
  "schemaVersion": 1,
  "id": "bh2xol.ocean-breeze",
  "name": "海风极简",
  "author": "BH2XOL",
  "version": "1.0.0",
  "description": "柔和蓝灰护眼双色主题",
  "tokens": {
    "cornerRadiusDp": 16,
    "cardSpacingDp": 10,
    "listDensity": "comfortable",
    "fontScale": 1.0,
    "cardOpacity": 0.96,
    "backgroundBlurDp": 0
  },
  "light": {
    "primary": "#0B57D0",
    "onPrimary": "#FFFFFF",
    "surface": "#F8F9FC",
    "surfaceContainer": "#EEF2F8",
    "card": "#FFFFFF",
    "onSurface": "#1B1B1F",
    "mutedText": "#44474F",
    "outline": "#C4C6D0",
    "quadrantHigh": "#D93025",
    "quadrantMedium": "#F9AB00",
    "quadrantLow": "#1E8E3E",
    "quadrantNone": "#9AA0A6"
  },
  "dark": {
    "primary": "#A8C7FA",
    "onPrimary": "#062E6F",
    "surface": "#111318",
    "surfaceContainer": "#1B1D23",
    "card": "#23262E",
    "onSurface": "#E3E2E6",
    "mutedText": "#C4C6D0",
    "outline": "#44474F",
    "quadrantHigh": "#F28B82",
    "quadrantMedium": "#FDD663",
    "quadrantLow": "#81C995",
    "quadrantNone": "#9AA0A6"
  },
  "backgrounds": {
    "lightImage": "assets/bg_light.jpg",
    "darkImage": "assets/bg_dark.jpg"
  },
  "iconOverrides": {
    "todo": "assets/icons/todo.svg",
    "calendar": "assets/icons/calendar.svg"
  }
}
```

---

## 2. 接口 B：功能插件包（Plugin Pack，`.zip`）

功能插件用于给 **Todo 软件本体**扩展新功能视图、数据同步/导入导出能力或事件自动化规则（与 AI 助手内部的 Skill / MCP 完全独立）。

### 2.1 压缩包目录结构

```text
my-plugin.zip
├── plugin.json         # 必填：插件清单、权限声明与扩展入口
├── ui/                 # 可选：声明式卡片或轻量 Web 视图资源
│   └── panel.html
└── scripts/            # 可选：事件钩子脚本（受控沙盒执行）
    └── hook.js
```

### 2.2 `plugin.json` 字段规范

```json
{
  "schemaVersion": 1,
  "id": "bh2xol.weekly-export",
  "name": "周报 Markdown 导出",
  "author": "BH2XOL",
  "version": "1.0.0",
  "description": "每周自动汇总已完成任务并推送 Webhook",
  "permissions": [
    "todo.read",
    "folder.read",
    "network.webhook"
  ],
  "contributions": {
    "views": [
      {
        "id": "weekly_summary",
        "title": "周报预览",
        "placement": "settings_tools",
        "entry": "ui/panel.html"
      }
    ],
    "exporters": [
      {
        "id": "markdown_weekly",
        "label": "导出为周报 Markdown",
        "fileExtension": "md"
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

### 2.3 受控权限枚举

| 权限标识 | 说明 |
| :--- | :--- |
| `todo.read` / `todo.write` | 读取 / 修改任务与大纲子项 |
| `folder.read` / `folder.write` | 读取 / 修改清单与文件夹 |
| `pomodoro.read` | 读取番茄专注统计记录 |
| `network.webhook` | 向清单声明的目标地址发送 HTTP 请求 |

---

## 3. 外挂多语言包（i18n，`.json`）

软件全量 UI 文案均从外挂 JSON 词条表读取，支持在「设置 → 语言」中一键导出默认模板，修改或翻译后导入单文件 `.json` 热切换。缺失的词条自动回退至默认内置语言。

### 3.1 语言包格式示例

```json
{
  "schemaVersion": 1,
  "locale": "zh-CN",
  "displayName": "简体中文",
  "author": "BH2XOL",
  "strings": {
    "nav.todo": "Todo",
    "nav.calendar": "日历视图",
    "nav.search": "搜索",
    "nav.quadrant": "四象限",
    "nav.pomodoro": "番茄钟",
    "nav.habit": "习惯",
    "nav.countdown": "倒数纪念日",
    "nav.assistant": "助手",
    "nav.settings": "设置",
    "todo.today": "今天",
    "todo.inbox": "收集箱",
    "todo.subscribed_calendar": "订阅日历",
    "action.move": "移动",
    "action.delete": "删除",
    "action.set_date": "设置日期",
    "action.complete": "完成",
    "action.abandon": "放弃",
    "action.restart": "重新开始",
    "backup.import_warning": "导入第三方扩展前建议先导出本地数据备份，是否先去备份？"
  }
}
```
