# Todo

本地优先、模块化、支持自由换肤与插件扩展的 Android Pad / 手机个人效率与任务管理应用（基于 Kotlin + Jetpack Compose + Material 3 构建）。

> 扩展开发规范请查看：[`docs/EXTENSION_INTERFACES.md`](docs/EXTENSION_INTERFACES.md)

## 核心特性

- **本地优先，开箱即用**：无需配置任何服务器或账号即可纯本地运行，数据基于 SQLite（WAL 模式）持久化，支持一键导出/导入本地 JSON 备份。
- **可选云同步与统一认证**：预留接入 [`BH2XOL/auth-service`](https://github.com/BH2XOL/auth-service)（邮箱 OTP + 系统级 WebAuthn / Passkey），验证地址与云库地址留空即保持纯离线模式。
- **Pad 三栏响应式架构**：
  - **左侧竖向导航栏**：头像、Todo、日历视图、搜索、四象限、番茄钟、习惯、倒数纪念日、助手、设置（支持在设置中隐藏除设置以外的全部功能）。
  - **Todo 视图**：左侧导航 + 目录栏（今天实时日期、收集箱、订阅日历与同级自定义文件夹）占 1/4，右侧 3/4 为主工作区。
  - **收集箱想法文件与多级大纲树**：支持创建主想法卡片（左滑移动/删除/设日期，右滑绿色完成）并在最右侧弹出层级大纲树（`1` / `1.1` / `1.2`），严格校验子项时间范围不得超出父级时间范围。
- **四象限 & 优先级联动**：红/黄/绿/空心四档小旗子优先级直接对应四象限，列表按优先级自动排序。
- **年 / 月 / 周三层颗粒度日历**：年视图统计全年忙碌天数，月视图显示连续跨天父任务色块，周视图以 24 小时时间轴精确呈现同父任务同色、同子任务跨天相连的子任务时段。
- **番茄钟与专注统计**：圆形倒计时进度环、关联任务专注、支持年度热力图与年/月/周趋势柱状图。
- **模型无关的 AI 助手**：支持自配任意大模型 API、自定义 System Prompt、Skill 插拔、远程 HTTP/SSE MCP 调用、联网搜索以及内置任务控制工具。
- **开放扩展能力**：
  - **外挂 i18n 语言包（`.json`）**：全量文案可导入自定义语言包实时切换。
  - **接口 A · 主题美化包（`.zip`）**：纯声明式配色、圆角、密度、背景图与图标覆写。
  - **接口 B · 功能插件包（`.zip`）**：从设置导入扩展视图、数据同步/导出器或事件自动化钩子。
  - **安全保护**：导入第三方扩展前自动提醒先导出本地备份，支持一键恢复默认主题与禁用全部插件。

## 项目结构

```text
app/src/main/java/com/bh2xol/todo/
├── MainActivity.kt
├── core/
│   ├── model/       # 核心领域模型、大纲编号与时间包含强校验
│   ├── db/          # 本地 SQLite (WAL) 建表、仓库与 JSON 备份
│   ├── i18n/        # 外挂 JSON 多语言引擎
│   ├── theme/       # Material 3 + 接口 A (.zip) 主题美化包引擎
│   ├── plugin/      # 接口 B (.zip) 功能插件沙盒与 Bridge
│   └── auth/        # 可选 BH2XOL/auth-service + Passkey 客户端
└── feature/
    ├── rail/        # 左侧竖向导航栏与 9 枚自定义 SVG 图标
    ├── todo/        # Todo 主视图、收集箱想法卡片、大纲树与详情面板
    ├── calendar/    # 年 / 月 / 周三层颗粒度日历视图
    ├── search/      # 标签与全内容搜索
    ├── quadrant/    # 四象限视图
    ├── pomodoro/    # 番茄钟与专注统计
    ├── habit/       # 习惯打卡（Pad 优先）
    ├── countdown/   # 倒数纪念日（Pad 优先）
    ├── assistant/   # 模型无关 AI 助手
    └── settings/    # 设置与扩展管理
```

## 构建与测试

```bash
# 运行单元测试
gradle :app:testDebugUnitTest

# 构建 Debug APK
gradle :app:assembleDebug
```

仓库已配置 GitHub Actions（`.github/workflows/ci.yml`），每次推送至 `main` 会自动执行单元测试与 Debug APK 构建。

## 开源协议

[MIT License](LICENSE)
