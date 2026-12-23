# 开放扩展接口总览

Todo 提供三类开放扩展机制，对应源码均位于 `app/src/main/java/com/bh2xol/todo/core/`：

1. **接口 A · 主题美化包（`.zip`）与外挂语言包（`.json`）**
   - 负责全局 Material 3 浅/深色配色、圆角、字体缩放、卡片透明度、背景图与高斯模糊、多语言热切换。
   - **完整开发文档与开箱模板**：[`docs/THEME_PACK_GUIDE.md`](THEME_PACK_GUIDE.md)

2. **接口 B · 功能插件包（`.zip`）**
   - 负责扩展 Todo 本体功能：通过受控 WebView 沙盒视图读取只读任务/清单/番茄专注快照（`TodoPluginBridge`），并通过异步 Webhook 响应任务状态变更事件。
   - **完整开发文档与可运行示例**：[`docs/PLUGIN_PACK_GUIDE.md`](PLUGIN_PACK_GUIDE.md)

> **与 AI 助手扩展的区别**：AI 助手页面中的自定义 Prompt、Skills 与远程 MCP 服务器仅服务于大模型对话与工具调用，由 `AssistantConfigStore` / `AssistantEngine` 管理；接口 A 与接口 B 属于 Todo 应用本体扩展，在「设置 → 主题与扩展」统一管理。
