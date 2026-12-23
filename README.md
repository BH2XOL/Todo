# Todo (v1.0.0)

本地优先、模块化、支持自由换肤与插件扩展的 Android 平板 / 手机个人效率与任务管理应用，基于 **Kotlin + Jetpack Compose + Material 3** 构建。

> **扩展开发文档**：
> - [扩展接口总览 (`docs/EXTENSION_INTERFACES.md`)](docs/EXTENSION_INTERFACES.md)
> - [接口 A 主题美化包 & 外挂语言包完全指南 (`docs/THEME_PACK_GUIDE.md`)](docs/THEME_PACK_GUIDE.md)
> - [接口 B 功能插件包完全指南 (`docs/PLUGIN_PACK_GUIDE.md`)](docs/PLUGIN_PACK_GUIDE.md)

---

## 一、设计原则与适用场景

1. **本地优先，离线可用**：所有待办、大纲树、番茄专注记录、习惯与纪念日默认存储在本地 SQLite（WAL 模式）中，不依赖任何后端或登录即可完整使用。
2. **Pad 优先的响应式布局**：大屏/平板展示左侧竖向导航栏 + 多栏工作区；紧凑手机端自动切换为抽屉导航 + 自适应单栏，并默认隐藏习惯与纪念日模块以保持高频核心流简洁。
3. **开放但克制的扩展体系**：提供纯声明式主题美化包（接口 A）、受控沙盒功能插件包（接口 B）与单文件 JSON 多语言热切换；导入任何第三方扩展前均会弹窗提醒先导出本地 JSON 备份。

---

## 二、全模块功能详览

### 1. 左侧竖向导航栏 (`feature/rail`)
- 固定顶部到底部顺序：**头像** → **待办 (Todo)** → **日历视图** → **搜索** → **四象限** → **专注（番茄钟）** → **习惯** → **倒数纪念日** → **助手** → **设置**。
- 支持自定义头像文字缩写或相册选图（自动居中裁剪为 `256×256` PNG 存至应用私有目录）。
- 支持在「设置 → 常规与外观」中隐藏除「设置」以外的任意模块；紧凑手机端默认隐藏「习惯」与「倒数纪念日」。

### 2. 待办、收集箱卡片与多级大纲树 (`feature/todo` + `core/model`)
- **目录栏（Pad 占 1/4 宽）**：固定置顶「今天（实时日期）」「收集箱」「订阅日历」，下方支持同级自定义清单（新建、重命名、置顶、删除）。
- **主想法卡片**：
  - 支持快速输入与自然文本日期/优先级解析（`TodoQuickAddParser`）。
  - 卡片支持**右滑完成**、**左滑移动 / 删除 / 设日期**，以及转为纯笔记模式、存为常用模板、创建副本、生成分享卡片图片（`ShareCardRenderer`）、添加文件附件。
- **右侧多级大纲树（`1` / `1.1` / `1.2`）**：
  - 在详情面板中无限级拆解子任务，自动维护大纲编号。
  - **严格时间包含校验（`TimeConstraintValidator`）**：子项起止时间不允许超出任一祖先节点；修改父任务时间若导致子项越界会阻断并给出明确冲突提示（支持在日历检查器内一键扩展父任务或裁剪子任务时间）。

### 3. 年 / 月 / 周三层颗粒度日历 (`feature/calendar`)
- **年视图**：12 个月缩略网格，高亮全年有任务安排的天数，支持点击月份直达月视图。
- **月视图**：展示跨天连续父任务色条（连接段保持无缝接缝），点击日期选中并可点击右上角 `+` 快速建单；支持「+N 溢出」查看当天隐藏任务。
- **周视图（日程 ⇄ 任务双子模式）**：
  - **日程（24h 竖排时间轴）**：以 24 小时时间轴竖向渲染所有有时间段的子任务与独立任务，跨天任务按天竖排并以平角相连；无定时子任务不进入 24h 轴。
  - **任务（周甘特泳道）**：X 轴为周内 7 天、Y 轴为父任务行，同父任务下重叠子任务在行内自动垂直堆叠并带父任务时间背景轨。
- **三层架构拖拽与缩放手势（`CalendarDragLayer` + `CalendarDragMath`）**：
  - 手指按下边缘热区（日条左右 `22.dp`、定时块上下 `14.dp`）瞬间锁定 `HorizontalPager` 与滚动容器，避免翻页抢手势；
  - 拖拽期使用顶层 Ghost 浮层 + 目标虚线槽位 + 实时起止时间胶囊预览，支持跨周行拖拽（月视图）与跨 `24:00` 跨天拖拽（周日程 15 分钟步进，最小 30 分钟）；
  - 松手后保留乐观预览直到数据库刷新完成，若触发父子时间校验冲突则提示并平滑回弹。
- **右侧悬浮检查器（`CalendarInspectorPopover`）**：Pad 端右侧 `360.dp` 悬浮浮层 / 手机端 BottomSheet，支持父子面包屑互跳、改时间与内联冲突一键修复、增删改勾子任务。
- **农历、节气与动态法定节假日（`ChineseCalendarHelper` + `SystemHolidayProvider`）**：
  - 内置 1900–2100 年纯算法农历、二十四节气与传统/公历节日计算；
  - **无硬编码年份表**：法定节假日与调休补班（`休 / 班`）由两类外部源动态加载并缓存到本地 `filesDir/holiday_cache/<year>.json`（7 天联网检查更新，无网络时继续沿用本地已有缓存）：
    1. 设备系统日历（`CalendarContract`，需授予 `READ_CALENDAR` 权限，优先叠加）；
    2. 公开调休 JSON 数据源（`NateScarlet/holiday-cn`，按 `cdn.jsdelivr.net` → `fastly.jsdelivr.net` → `raw.githubusercontent.com` 顺序回退）。
  - 支持在**日历右上角显示菜单**及**设置 → 日期与提醒**中分别关闭「显示农历与节气」或「显示法定节假日（休/班）」，适配不同国家/语言用户。

### 4. 四象限、搜索、专注、习惯与纪念日
- **四象限 (`feature/quadrant`)**：按高/中/低/无优先级四色旗帜自动归入重要紧急四象限，支持直接勾选完成并触发插件 `task.completed` 事件。
- **搜索 (`feature/search`)**：支持按关键字、标签、清单筛选任务与纪念日，直达详情。
- **番茄钟 (`feature/pomodoro`)**：可绑定具体任务开启专注计时，支持自定义时长、白噪音/提示音、年度热力图与年/月/周趋势柱状图统计。
- **习惯打卡 (`feature/habit`)**：习惯频率管理、连续天数与打卡历史统计（Pad 优先）。
- **倒数纪念日 (`feature/countdown`)**：正数/倒数日计算、目标日期提醒与列表管理（Pad 优先）。

### 5. 模型无关 AI 助手 (`feature/assistant`)
- 支持用户自配任意 **OpenAI 兼容接口**（`apiBaseUrl`、`apiKey`、`modelName`）与自定义 System Prompt。
- **内置 6 项本地工具**（可通过 Function Calling 直接读写本地任务库）：
  - `list_tasks`：列出当前文件夹与任务列表
  - `create_task`：创建任务或指定 `parentId` 创建层级大纲子项
  - `update_task`：修改任务标题、备注、优先级或起止时间
  - `complete_task`：幂等标记任务完成
  - `delete_task`：删除任务及其子项
  - `web_search`：开启联网搜索后，调用配置的搜索接口（默认 `https://api.deepseek.com/v1/tools/search`）检索实时信息
- **可扩展能力**：支持注入自定义 **Skills**（提示词技能片段）以及挂载远程 **Streamable HTTP / JSON-RPC MCP** 服务器动态拉取并调用远端工具。
- 支持完整的 Markdown 气泡渲染（标题、代码块、列表、引用、分割线）。

### 6. 设置、本地备份与可选统一认证 (`feature/settings` + `core/db` + `core/auth`)
- **常规与外观**：浅色/深色/跟随系统、Android 12+ 动态取色、语言切换与导出/导入语言包、导航栏模块显隐、清单置顶。
- **时间与日历**：12/24 小时制、周起始日（自动/周一/周日/周六）、跨天基准小时（`0:00~6:00`）与可搜索时区下拉选择器、农历与节假日显示开关及数据源手动刷新。
- **本地提醒与备份**：基于精确闹钟的本地通知提醒（重启自动重排）；支持全量数据导出/导入单文件 JSON 备份（`BackupJsonCodec`）。
- **可选账号认证（`AuthServiceClient`）**：预留接入 [`BH2XOL/auth-service`](https://github.com/BH2XOL/auth-service)（邮箱密码 + OTP 验证码登录、系统级 Credential Manager Passkey / WebAuthn 登录与绑定）。若不填写服务端地址，应用保持 100% 离线运行。

---

## 三、扩展功能开发与使用

软件开放了三类扩展机制，详细字段、限制与可直接打包的模板请阅读对应专篇文档：

1. **主题美化包（接口 A，`.zip`）与外挂多语言包（`.json`）**
   → 阅读完整指南：[`docs/THEME_PACK_GUIDE.md`](docs/THEME_PACK_GUIDE.md)
2. **功能插件包（接口 B，`.zip`）**
   → 阅读完整指南：[`docs/PLUGIN_PACK_GUIDE.md`](docs/PLUGIN_PACK_GUIDE.md)

---

## 四、权限与隐私说明

所有运行时权限均为按需触发，未授权时核心本地功能不受影响：

| 权限 | 用途 | 是否必需 |
| :--- | :--- | :--- |
| `INTERNET` | AI 助手 API / MCP、插件 Webhook、联网抓取年度法定节假日、可选账号认证 | 仅联网功能需要，纯离线可正常使用 |
| `READ_CALENDAR` | 读取设备系统日历中的节假日/调休事件（优先级高于网络调休库） | 可选；拒绝仍可用公开调休缓存或关闭角标 |
| `POST_NOTIFICATIONS` | Android 13+ 发送任务定时本地提醒通知 | 可选；仅开启本地提醒时申请 |
| `SCHEDULE_EXACT_ALARM` | 按任务设定时刻准时触发提醒闹钟 | 仅本地定时提醒使用 |
| `RECEIVE_BOOT_COMPLETED` | 设备重启后自动重新注册未到期的本地提醒 | 仅本地定时提醒使用 |
| `VIBRATE` | 番茄钟结束或提醒触发时振动反馈 | 系统基础权限 |

---

## 五、项目结构

```text
app/src/main/
├── AndroidManifest.xml
├── assets/i18n/                    # 内置简体中文 (zh-CN.json) 与英文 (en-US.json) 语言包
└── java/com/bh2xol/todo/
    ├── MainActivity.kt             # 主入口、三栏响应式骨架、权限与数据快照调度
    ├── core/
    │   ├── auth/                   # BH2XOL/auth-service + Passkey 可选认证客户端
    │   ├── db/                     # SQLite (WAL) 建表、TodoRepository 与 JSON 备份编解码
    │   ├── i18n/                   # 外挂 JSON 多语言引擎
    │   ├── model/                  # 领域模型、大纲编号与 TimeConstraintValidator 强校验
    │   ├── notify/                 # 本地提醒渠道、精确闹钟与开机重排广播接收器
    │   ├── plugin/                 # 接口 B (.zip) 插件包解析、沙盒视图文件解析与 Webhook 运行时
    │   ├── settings/               # SharedPreferences 应用设置持久化
    │   ├── theme/                  # Material 3、WCAG 对比度衍生与接口 A (.zip) 主题引擎
    │   └── ui/                     # 设计令牌、响应式间距、通用弹窗/Snackbar 组件
    └── feature/
        ├── assistant/              # 模型无关 AI 助手（内置工具、Skill、远程 MCP、Markdown）
        ├── calendar/               # 年/月/周日历、三层拖拽浮层、检查器、农历与双源节假日
        ├── countdown/              # 倒数纪念日
        ├── habit/                  # 习惯打卡与统计
        ├── pomodoro/               # 番茄钟计时与热力图/趋势图
        ├── quadrant/               # 四象限视图
        ├── rail/                   # 左侧竖向导航栏与自定义矢量图标
        ├── search/                 # 全局与标签搜索
        ├── settings/               # 设置分类页、扩展导入/安全模式、插件 WebView 沙盒
        └── todo/                   # Todo 目录栏、滑动想法卡片、多级大纲树与分享卡片
```

---

## 六、构建、测试与发布正式版

### 环境要求
- **JDK**: 17（Temurin / OpenJDK 17）
- **Gradle**: 8.11.1（`compileSdk = 35`，`minSdk = 26`，`targetSdk = 35`）

### 本地命令

```bash
# 1. 运行全部 JVM 单元测试（共 17 个测试文件）
gradle :app:testDebugUnitTest --no-daemon

# 2. 构建 Debug APK（自带 debug 签名，可直接 adb install）
gradle :app:assembleDebug --no-daemon

# 3. 构建 Release 正式版 APK（已开启 R8 代码压缩与资源裁剪）
gradle :app:assembleRelease --no-daemon
```

### 正式版签名配置

`app/build.gradle.kts` 已支持两种正式签名方式：

1. **本地签名**：在仓库根目录创建 `keystore.properties`（已被 `.gitignore` 忽略，不会误提交）并放入密钥库 `app/release.keystore`：
   ```properties
   storeFile=release.keystore
   storePassword=你的keystore密码
   keyAlias=bh2xol
   keyPassword=你的key密码
   ```
   随后执行 `gradle :app:assembleRelease` 即可输出已签名的 `app/build/outputs/apk/release/app-release.apk`。

2. **GitHub Actions 自动构建正式版**：
   仓库工作流 [`.github/workflows/ci.yml`](.github/workflows/ci.yml) 在每次推送 `main` 或打 `v*` 标签时自动执行单元测试、Debug APK 与 Release APK 构建，并分别上传 `todo-debug-apk` 与 `todo-release-apk` 产物：
   - 若在 GitHub Repository Secrets 中配置 `RELEASE_KEYSTORE_BASE64`、`RELEASE_STORE_PASSWORD`、`RELEASE_KEY_ALIAS`、`RELEASE_KEY_PASSWORD`，CI 会自动输出已签名正式包 `todo-v1.0.0-release.apk`；
   - 未配置 Secrets 时会输出未签名的 `todo-v1.0.0-release-unsigned.apk`（可使用 Android Build Tools 的 `apksigner` 自行补签后安装）。

---

## 七、客观现状与已知边界

- **云同步地址**：`AppSettings` 中预留了 `authBaseUrl` 与 `syncBaseUrl` 配置字段，但当前仓库为纯端侧工程，业务数据的跨设备实时双向同步协议需配合自建服务端使用，当前多设备迁移主要通过「设置 → 数据与备份」的 JSON 导入/导出完成。
- **插件写入与脚本**：接口 B 插件当前已完整跑通「只读快照注入 WebView（`TodoPluginBridge`）」与「任务事件异步 Webhook 推送」，写权限（`todo.write` / `folder.write`）与本地 JS Hook 脚本目前处于规范预留阶段，详情见 [`docs/PLUGIN_PACK_GUIDE.md`](docs/PLUGIN_PACK_GUIDE.md)。
- **主题局部细节**：接口 A 已完整支持浅/深色全套调色板、全局圆角、字体缩放、卡片透明度、背景图与高斯模糊；`listDensity` 与 `iconOverrides` 已在解析器中支持，UI 消费范围详见 [`docs/THEME_PACK_GUIDE.md`](docs/THEME_PACK_GUIDE.md)。

---

## 开源协议

本项目基于 [MIT License](LICENSE) 开源。
