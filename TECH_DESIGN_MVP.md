# 日历 App（MVP）技术设计文档（Android 原生）

> 范围：仅覆盖 MVP（PRD 4.1）：**月/周/日视图** + **日程 CRUD** + **系统通知提醒**  
> 目标：定义可落地的技术方案、模块边界、数据结构与关键流程，便于快速实现与验收。

---

## 0. 项目基本信息

| 项目 | 值 | 说明 |
|------|-----|------|
| **App 名称** | 轻历 | 用户可见名称（`app_name`），简洁易记 |
| **App 名称（英文）** | TCalendar | 用于应用商店/国际化场景 |
| **项目/模块名** | `tcalendar` | Gradle 模块名、仓库名 |
| **包名** | `com.scullincw.tcalendar` | Application ID，全局唯一 |
| **主 Activity** | `com.scullincw.tcalendar.MainActivity` | 启动入口 |

### 命名约定

- **资源前缀**：建议 `tc_`（如 `tc_ic_launcher`、`tc_color_primary`），避免与第三方库冲突
- **类命名**：`XxxScreen`（Compose）、`XxxViewModel`、`XxxUseCase`、`XxxRepository`
- **包结构**：`com.scullincw.tcalendar.{ui|domain|data|reminder|common}`

---

## 1. 技术栈与约束

### 1.1 语言与基础库

- **语言**：Kotlin
- **最低 SDK**：建议 `minSdk 26`（更容易保证通知/闹钟能力；若需更低可再评估兼容成本）
- **目标 SDK**：跟随当前 Android Gradle 插件建议版本（实现时确定）

### 1.2 UI 技术路线（推荐）

**推荐：Jetpack Compose + Material 3**

- 优点：开发效率高、状态驱动更适合日历视图联动、Material 3 组件完备
- 可替代：XML + Fragment + RecyclerView（若团队/同学更熟悉也可行；本设计以 Compose 为主）

### 1.3 架构

- **MVVM + Repository**
- **异步**：Kotlin Coroutines + Flow/StateFlow
- **依赖注入**：可选 Hilt（MVP 也可以手写简单 Service Locator）

### 1.4 数据与提醒

- **本地存储**：Room（SQLite）
- **提醒调度**：
  - 单次/少量提醒：`AlarmManager.setExactAndAllowWhileIdle`（准时性优先）
  - 重建/修复：`WorkManager`（例如开机后批量重建、或定期对账）
- **通知**：Notification + NotificationChannel（Android 8+）

---

## 2. 模块划分（包结构建议）

```
app/
  ui/                 // Compose 层：screens、components、navigation
  ui/model/           // UI State / UiEvent / UiEffect
  domain/             // UseCases（业务用例）
  data/               // Repository 实现、Room DAO/Entity、mapper
  reminder/           // Alarm/Receiver/Notification
  common/             // 时间工具、日志、Result/Either 等
```

**原则**

- UI 不直接访问 DAO；只通过 ViewModel -> UseCase -> Repository
- 提醒属于“跨页面能力”，单独模块化，避免散落在 UI 代码里

---

## 3. 数据模型与数据库设计（Room）

### 3.1 Entity 设计

#### 3.1.1 `events`（日程）

| 字段 | 类型 | 约束 | 说明 |
|---|---|---|---|
| id | Long | PK, auto | 本地事件主键 |
| title | String | not null | 标题 |
| startAt | Long | not null | 开始时间（epoch millis） |
| endAt | Long | not null | 结束时间（epoch millis） |
| allDay | Boolean | not null | 全天事件 |
| location | String? |  | 地点 |
| notes | String? |  | 备注 |
| createdAt | Long | not null | 创建时间 |
| updatedAt | Long | not null | 更新时间 |

#### 3.1.2 `reminders`（提醒）

| 字段 | 类型 | 约束 | 说明 |
|---|---|---|---|
| id | Long | PK, auto | 本地提醒主键 |
| eventId | Long | FK -> events.id | 所属事件 |
| offsetMinutes | Int | not null | 提前量（例如 -30/-10/0） |
| triggerAt | Long | not null | 触发时间（epoch millis，便于查询与重建） |
| requestCode | Int | unique | 用于 Alarm/通知的唯一标识 |
| createdAt | Long | not null | 创建时间 |

> MVP 只做“事件提醒”，不做重复规则表。

### 3.2 索引与查询策略

- `events(startAt)`、`events(endAt)`：用于日期范围查询（当日/当周/当月）
- `reminders(eventId)`：事件删除时级联清理/取消
- `reminders(triggerAt)`：用于重建未来提醒、以及调试对账

### 3.3 关键 DAO 接口（抽象）

- `EventDao`
  - `insert(event): Long`
  - `update(event)`
  - `deleteById(id)`
  - `getById(id): Flow<EventEntity?>`
  - `queryRange(startInclusive, endExclusive): Flow<List<EventEntity>>`
- `ReminderDao`
  - `insertAll(reminders): List<Long>`
  - `deleteByEventId(eventId)`
  - `queryFuture(fromNow): List<ReminderEntity>`（用于重建）

---

## 4. 领域层（Use Cases）

### 4.1 用例列表

- `CreateEventUseCase`
- `UpdateEventUseCase`
- `DeleteEventUseCase`
- `GetEventDetailUseCase`
- `ObserveEventsInRangeUseCase`
- `RebuildFutureRemindersUseCase`（开机后/修复用）

### 4.2 Create/Update 的校验规则（与 PRD 对齐）

- `title`：非空，trim 后长度 1–50
- `startAt/endAt`：`endAt >= startAt`
- `allDay=true`：
  - UI 输入为日期（Date），保存时规范化：`startAt = 当天00:00`，`endAt = 次日00:00`（半开区间）
- `reminderOffsets`：
  - 允许多选（如 `-30/-10/0`），去重并排序
  - `triggerAt = startAt + offsetMinutes * 60_000`
  - 若 `triggerAt < now`：该提醒不创建（或提示；建议：保存时提示“部分提醒时间已过，将不再提醒”）

### 4.3 Delete 的业务约束

- 删除事件时必须：
  - 删除 DB 中 `reminders(eventId)` 记录
  - **取消所有已注册 Alarm**（按 requestCode 逐个 cancel）
  - 若存在正在展示的通知（可选）：取消通知

---

## 5. UI 信息架构与导航（Compose）

### 5.1 导航图（MVP）

- `CalendarHome`（包含月/周/日 Tab）
- `EventDetail/{eventId}`
- `EventEdit?eventId={eventId}`（无 eventId 表示新建）
- `Settings`（MVP 可先放少量开关；也可延后）

### 5.2 页面职责与状态

#### 5.2.1 `CalendarHomeScreen`

**输入状态**

- `selectedDate: LocalDate`
- `viewMode: Month | Week | Day`
- `eventsForVisibleRange: List<EventUiModel>`
- `eventsForSelectedDate: List<EventUiModel>`

**交互**

- 切换 Tab：更新 `viewMode`，并计算新的可视日期范围（见 6.2）
- 点击某日期：更新 `selectedDate`
- 点击某日程：导航到详情
- FAB：导航到编辑页（预填 selectedDate）

#### 5.2.2 `EventDetailScreen`

- `event: EventDetailUiModel?`
- 加载失败/不存在：展示空态 + 返回
- 操作：编辑（跳转编辑页）、删除（确认后删除并返回首页）

#### 5.2.3 `EventEditScreen`

- 表单状态：`title/start/end/allDay/location/notes/reminderOffsets`
- 保存：调用 `Create/UpdateEventUseCase`
- 保存成功：返回详情或首页（建议：新建后进详情页）

---

## 6. “日历视图”实现方案（MVP）

> MVP 的目标是“可用 + 正确联动”，不追求最复杂的日历排版算法。

### 6.1 月视图（Month）

- 生成 `YearMonth` 对应网格：6 行 * 7 列（常见日历布局）
- 根据“周起始日（默认周一）”计算当月第一格日期
- 每格展示：
  - 日期号
  - 当天事件数量点（或最多 1 条标题摘要）

### 6.2 周视图（Week）

- 以 `selectedDate` 所在周为范围（同样考虑周起始日）
- 展示 7 天条带；点击某天更新 selectedDate
- 下方列表复用“selectedDate 当天列表”

### 6.3 日视图（Day）

- MVP 先做“当日列表 +（可选）时间轴占位”
- 若做时间轴块状：
  - 计算事件在当日的 `startMinuteOfDay/endMinuteOfDay`
  - 冲突处理先简单并排/叠加（可先只做列表，留作增强）

---

## 7. 查询与联动（关键：范围查询）

### 7.1 范围定义（半开区间）

所有查询统一使用半开区间：`[startInclusive, endExclusive)`，避免边界重复。

- 当日：`[00:00, 次日00:00)`
- 当周：`[本周起始日00:00, 下周起始日00:00)`
- 当月：`[月网格起始日00:00, 网格结束后一天00:00)`

### 7.2 DB 查询策略

为了正确展示跨天事件，查询时不要只用 `startAt` 落在区间内：

- 事件与区间有交集即可：`event.endAt > rangeStart && event.startAt < rangeEnd`

Room/SQL 伪表达：

- `WHERE endAt > :rangeStart AND startAt < :rangeEnd`

---

## 8. 提醒系统设计（MVP 核心）

### 8.1 通知渠道（NotificationChannel）

- Channel id：`event_reminders`
- 重要级别：建议 `IMPORTANCE_DEFAULT`（可按需求调整）
- 行为：点击通知打开 `EventDetail/{eventId}`

### 8.2 调度模型

每个提醒（ReminderEntity）对应一个 Alarm：

- `triggerAt`：触发时间
- `requestCode`：唯一标识（用于 `PendingIntent` 区分/取消）

触发时由 `BroadcastReceiver` 接收，构建并展示通知。

### 8.3 创建/更新提醒流程

#### 新建事件

1. 写入 `events`
2. 根据 offsets 计算 reminders（过滤过期 triggerAt）
3. 写入 `reminders`
4. 为每条 reminder 注册 Alarm

#### 更新事件

1. 更新 `events`
2. 读取旧 reminders（或直接按 eventId 删除）
3. **先取消旧 Alarm**（基于旧 reminders 的 requestCode）
4. 删除旧 reminders 记录
5. 生成并插入新 reminders
6. 注册新 Alarm

### 8.4 删除事件流程

1. 查询该 eventId 的 reminders
2. 逐个 cancel Alarm
3. 删除 reminders
4. 删除 event

### 8.5 开机后恢复（BOOT_COMPLETED）

实现 `BootReceiver`：

- 收到 `BOOT_COMPLETED` 后，触发 `WorkManager` 执行 `RebuildFutureRemindersUseCase`
- UseCase：查询 DB 中 `triggerAt >= now` 的 reminders，逐个注册 Alarm（避免重复：可先 cancel 再 set，或利用 requestCode 幂等）

> 备注：Android 12+ 对精确闹钟有额外限制（SCHEDULE_EXACT_ALARM）。MVP 可先在受限设备上降级为不那么精确的调度，或在文档中注明需要用户允许精确闹钟（实现时按 minSdk/targetSdk 决策）。

---

## 9. 权限与系统能力清单（MVP）

- Android 13+：`POST_NOTIFICATIONS`（运行时申请）
- 开机恢复：`RECEIVE_BOOT_COMPLETED`
- （可选/视实现）精确闹钟：`SCHEDULE_EXACT_ALARM`（Android 12+ 相关限制需评估）

---

## 10. 错误处理与边界（MVP 必做）

- **时间合法性**：结束早于开始 → 禁止保存并提示
- **已过期提醒**：保存时提示“部分提醒时间已过，将不再提醒”
- **通知权限缺失**：
  - 仍允许保存事件，但提醒功能降级（提示引导去设置开启）
- **跨天事件展示**：
  - 列表按事件与日期区间“有交集”判断显示
- **删除一致性**：
  - DB 删除与 Alarm cancel 必须同事务语义处理（建议：UseCase 中按顺序执行，失败可重试；必要时记录日志便于自查）

---

## 11. 自测用例（验收对齐）

### 11.1 视图

- 月/周/日切换后，选中日期与列表联动正确
- 左右滑切换月/周后，范围内事件点/列表正确

### 11.2 CRUD

- 新建事件后立即可见
- 编辑后列表/详情刷新，旧提醒不再触发
- 删除后不再出现，也不再提醒

### 11.3 提醒

- 设置 1 个提醒：到点弹通知，点击进入详情页
- 设置多个提醒：多次触达
- 重启手机：未来提醒仍能触达

---

## 12. MVP 开发顺序（推荐）

1. Room 数据层（events/reminders/DAO/Repository）
2. 日程编辑页（表单 + 校验 + 保存）
3. 首页月视图 + 当日列表联动
4. 详情页 + 编辑/删除入口
5. 提醒调度（Alarm + Receiver + Notification）
6. 开机恢复（BootReceiver + WorkManager 重建）
7. 周/日视图（先基础版联动，再增强时间轴）

---

## 13. 开发环境与运行指南

### 13.1 环境要求

| 项目 | 最低版本 | 推荐 |
|------|----------|------|
| JDK | 17 | 21（Temurin/Zulu） |
| Android Studio | Hedgehog (2023.1.1) | 最新稳定版 |
| Android SDK Platform | API 26 | API 34+ |
| Build Tools | 34.0.0 | 最新 |
| Gradle | 8.0+ | 项目 Wrapper 指定版本 |

### 13.2 环境变量配置（可选，便于命令行）

在 `~/.zshrc`（macOS）或 `~/.bashrc`（Linux）中添加：

```bash
export ANDROID_HOME=~/Library/Android/sdk       # macOS 默认路径
export PATH=$PATH:$ANDROID_HOME/platform-tools:$ANDROID_HOME/emulator
```

执行 `source ~/.zshrc` 使配置生效。

### 13.3 在 Android Studio 中运行（推荐）

1. **打开项目**
   - 启动 Android Studio → `File → Open`
   - 选择项目根目录（包含 `build.gradle.kts` / `settings.gradle.kts` 的文件夹）

2. **等待 Gradle 同步**
   - 首次打开会自动下载 Gradle Wrapper 和依赖
   - 底部进度条完成后表示同步成功；如有报错查看 `Build` 面板

3. **创建或选择设备**
   - **模拟器**：点击右上角设备下拉 → `Device Manager` → `Create Device`
     - 推荐选择 Pixel 6 / 7 等；系统镜像选 API 33+ 带 Google APIs
   - **真机**：
     - 手机开启「开发者选项 → USB 调试」
     - USB 连接电脑，授权调试；设备列表会出现该手机

4. **运行 App**
   - 选择目标设备 → 点击绿色 ▶️（或快捷键 `Shift + F10`）
   - 编译 → 安装 → 自动启动 App
   - Logcat 面板可查看日志（过滤 `package:mine` 只看本应用）

5. **调试**
   - 点击 🐞（Debug）或 `Shift + F9` 可断点调试
   - Compose 预览：在 `@Preview` 注解函数上点击 Split/Design 查看

### 13.4 常用 Gradle 任务（命令行）

```bash
# 进入项目目录
cd /path/to/project

# 编译 Debug APK
./gradlew assembleDebug

# 运行单元测试
./gradlew test

# 运行 Lint 检查
./gradlew lint

# 清理构建产物
./gradlew clean
```

### 13.5 安装 APK 到设备（命令行）

```bash
# 确保设备已连接（adb devices 可查看）
adb install -r app/build/outputs/apk/debug/app-debug.apk

# 启动 App（替换为实际包名和 Activity）
adb shell am start -n com.scullincw.tcalendar/.MainActivity
```

### 13.6 常见问题

| 问题 | 解决方案 |
|------|----------|
| Gradle 同步失败 | 检查网络（需科学上网下载 Google 仓库依赖）；或配置阿里云 Maven 镜像 |
| 模拟器启动慢/卡顿 | 确保已开启 HAXM/Hypervisor（macOS 自带）；分配 ≥4GB RAM |
| 真机未识别 | 检查 USB 线/驱动；手机弹出授权对话框需点「允许」 |
| 通知不弹出 | Android 13+ 需运行时申请 `POST_NOTIFICATIONS` 权限 |



