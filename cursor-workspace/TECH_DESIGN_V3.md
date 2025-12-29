# 日历 App v3.0 技术设计（扩展能力）

> 目标：实现作业扩展要求三项：**日历事件导入导出（ICS）**、**网络订阅（ICS URL）**、**农历相关展示**。  
> 约束：保持现有 MVP 架构（Compose + MVVM + Room + WorkManager），在不破坏现有 CRUD/提醒的前提下增量扩展。

---

## 1. 范围与交付拆分（建议）

### 1.1 v3.0 必做范围

- **E1 导入导出**：支持 `.ics`（RFC5545）事件的导入/导出（子集：`VCALENDAR/VEVENT/VALARM`）。
- **E2 网络订阅**：支持订阅一个或多个 `ICS` URL（HTTP/HTTPS），可手动刷新 + 定时刷新。
- **E3 农历**：在月视图日期格里展示农历日（初一/十五等重点样式），并展示常见节日/节气（可选）。

### 1.2 版本拆分（降低风险）

- **v3.0.0**：ICS 导入/导出（本地文件） + 农历日期（仅日期映射，先不做节气/节日）
- **v3.1.0**：网络订阅（URL + 手动刷新 + 定时刷新） + 基础冲突/去重
- **v3.2.0**：VALARM 映射、多提醒导出更完善；农历节气/节日与主题化展示

---

## 2. 总体架构调整

### 2.1 新增模块/包

```
app/
  ics/                // RFC5545 解析/生成、映射、文件IO
  subscription/       // 订阅配置、拉取、合并、WorkManager
  lunar/              // 农历计算与缓存
```

### 2.2 数据流

```mermaid
flowchart TB
  UI[UI: 导入/导出/订阅/农历展示] --> VM[ViewModel]
  VM --> UC[UseCases]
  UC --> Repo[Repository]
  Repo --> DB[(Room)]

  UC --> Ics[IcsParser/IcsWriter]
  UC --> Sub[SubscriptionSyncer]
  Sub --> Net[HttpClient]
  Sub --> DB

  UI --> Lunar[LunarService]
  Lunar --> Cache[(LunarCache)]
```

---

## 3. 数据模型（Room）扩展

> 现有：`events`、`reminders`。

### 3.1 为 ICS 导入导出做字段扩展（推荐新增列）

在 `events` 增加（向后兼容迁移）：

- `sourceType`：`LOCAL | IMPORT | SUBSCRIPTION`（String/Int）
- `icsUid`：ICS 的 `UID`（String?，用于去重/更新）
- `icsLastModified`：订阅拉取的 `Last-Modified`（String?，用于增量）
- `icsEtag`：订阅拉取的 `ETag`（String?）
- `subscriptionId`：所属订阅（Long?，若来自订阅）

> 说明：本地创建的事件 `icsUid` 可为空；导出时若为空可生成 `UID`（例如 `uuid@tcalendar`）。

### 3.2 订阅表 `subscriptions`

新表：`subscriptions`

| 字段 | 类型 | 说明 |
|---|---|---|
| id | Long PK | 订阅主键 |
| name | String | 订阅名称（UI 显示） |
| url | String | 订阅地址（ICS） |
| enabled | Boolean | 是否启用定时刷新 |
| syncIntervalMinutes | Int | 刷新间隔（例如 60/360/1440） |
| lastSyncAt | Long? | 上次同步时间 |
| lastEtag | String? | 上次 ETag |
| lastModified | String? | 上次 Last-Modified |
| lastStatus | String? | 最近一次同步状态/错误摘要 |

索引建议：`url unique`，避免重复订阅。

---

## 4. ICS（RFC5545）导入导出设计（E1）

参考：RFC 5545（iCalendar）。本节以**工程可落地的子集**为准（重点覆盖 `VCALENDAR/VEVENT`，并处理 line folding/转义/全日事件）。

### 4.1 支持的字段子集（v3.0）

- `VCALENDAR`：`VERSION`、`PRODID`、可选 `CALSCALE`
- `VEVENT`：
  - 必须：`UID`、`DTSTART`、`DTEND`/`DURATION`、`SUMMARY`
  - 可选：`DESCRIPTION`、`LOCATION`、`DTSTAMP`
  - 全日：`DTSTART;VALUE=DATE`、`DTEND;VALUE=DATE`（半开区间）
- `VALARM`（可选 v3.2 完善）：`ACTION:DISPLAY`、`TRIGGER`、`DESCRIPTION`

### 4.2 Parser/Writers

- `IcsParser`：输入 `.ics` 文本 -> `IcsCalendar(IcsEvent[])`
  - 处理 line folding/unfold
  - 处理转义/反转义
  - 解析 DATE vs DATE-TIME，TZID/Z 的基本转换（优先系统时区）
- `IcsWriter`：`EventEntity + ReminderEntity[]` -> `.ics` 文本
  - 输出 CRLF
  - 文本字段转义
  - 全日事件输出 VALUE=DATE 且 DTEND 次日

### 4.2.1 代码组织与接口（实现建议）

新增包：`app/src/main/java/com/scullincw/tcalendar/ics/`

- `IcsModels.kt`
  - `data class IcsCalendar(val events: List<IcsEvent>)`
  - `data class IcsEvent(val uid: String, val dtStart: IcsDateTime, val dtEnd: IcsDateTime?, val summary: String, val description: String?, val location: String?, val dtStamp: Long?)`
  - `sealed class IcsDateTime { data class Date(val yyyymmdd: String); data class DateTime(val yyyymmddThhmmss: String, val isUtc: Boolean, val tzid: String?) }`
- `IcsParser.kt`
  - `fun parse(text: String): IcsCalendar`
  - 内部步骤：`unfoldLines()` → `parseComponents()` → `parseEventProperties()`
- `IcsWriter.kt`
  - `fun write(events: List<EventEntity>, remindersByEventId: Map<Long, List<ReminderEntity>> = emptyMap()): String`
  - 内部步骤：`escapeText()`、`foldLineIfNeeded()`、输出 CRLF
- `IcsMapper.kt`
  - `fun toEventEntity(ics: IcsEvent, sourceType: SourceType, subscriptionId: Long? = null): EventEntityDraft`
  - `fun toIcsEvent(event: EventEntity, reminders: List<ReminderEntity>): IcsEvent`

> 说明：建议引入 `EventEntityDraft`（不含 id/createdAt/updatedAt），由 UseCase 统一补齐时间戳并写库。

### 4.3 导入流程（幂等与去重）

1. 用户通过 SAF 选择 `.ics` 文件
2. `IcsParser.parse()` 得到事件列表
3. 对每个 `VEVENT`：
   - 若 `icsUid` 在 DB 中已存在：更新该事件（按 `DTSTAMP` 或“以导入为准”策略）
   - 否则：插入新事件，并记录 `sourceType=IMPORT`、`icsUid`
4. 提醒导入：
   - v3.0 先忽略或仅支持单 VALARM（避免权限/准时性复杂度）
5. 展示导入结果（成功/失败数量、失败原因）

### 4.3.1 SAF 导入 UI/交互（不需要存储权限）

- 入口建议：
  - 设置页（新增）：`导入/导出` → `导入 ICS`
  - 或首页右上角菜单：`更多` → `导入`
- 使用系统文件选择器：
  - Intent：`ACTION_OPEN_DOCUMENT`
  - MIME：`text/calendar`（并允许 `application/octet-stream` 作为兜底）
  - 读取：`contentResolver.openInputStream(uri)` 读文本（UTF-8 优先）
- 导入完成提示：
  - Toast/Snackbar：`导入成功 X 条，失败 Y 条`
  - 可选：失败详情对话框（展示前 5 条原因）

### 4.3.2 幂等策略（建议）

导入幂等的关键是 `UID`：

- **唯一键**：`icsUid`（单文件导入）或 `subscriptionId + icsUid`（订阅）
- **重复导入同一文件**：
  - 若 DB 已存在同 `icsUid`：更新字段（以导入为准），不插入新行
  - 若不存在：插入新行

字段更新策略（v3.0 简化）：

- `title/location/notes/startAt/endAt/allDay`：以导入为准覆盖
- `createdAt`：保持原值
- `updatedAt`：更新为当前时间

> 可选增强：若 `DTSTAMP` 存在，可用 `DTSTAMP` 判定“是否需要更新”。

### 4.4 导出流程

- 用户选择“导出范围”：
  - 全部
  - 当前月
  - 选中日期
- 生成 `.ics` 文本并通过 SAF 保存到用户选择的位置

### 4.4.1 SAF 导出 UI/交互

- 入口建议：设置页 `导入/导出` → `导出 ICS`
- 导出范围选择：
  - 单选：全部 / 当前月 / 选中日
- 使用系统保存对话框：
  - Intent：`ACTION_CREATE_DOCUMENT`
  - MIME：`text/calendar`
  - 文件名建议：`tcalendar_export_yyyyMMdd.ics`
- 写入：`contentResolver.openOutputStream(uri)` 写出文本（UTF-8，CRLF 行尾）

### 4.4.2 UID 生成规则（导出时）

若 `events.icsUid` 为空（本地创建事件），导出时生成：

- `UID = <uuid>@tcalendar`（一次生成后写回 DB 更好：下次导出稳定）

---

## 4.5 ICS 正确性测试方案（自动化为主）

### 4.5.1 单元测试（推荐必须做）

目标：不依赖 Android UI/SAF，直接验证 parser/writer/mapper 的正确性。

- **Parser 测试**
  - 输入包含：普通事件、全日事件（VALUE=DATE）、跨天事件、包含转义字符（\\n\\,\\;\\\\）、折叠行（line folding）
  - 断言输出 `IcsEvent` 字段准确（时间、标题、地点、备注）
- **Writer 测试**
  - 给定 `EventEntity` 列表 → 生成 `.ics` → 断言：
    - 必须包含 `BEGIN:VCALENDAR/END:VCALENDAR`
    - 每个事件包含 `BEGIN:VEVENT/END:VEVENT`
    - 全日事件输出 `VALUE=DATE` 且 `DTEND` 为次日（半开区间）
    - 文本字段正确转义
    - 行尾为 CRLF（可通过 `\\r\\n` 统计验证）
- **回环（Golden / Roundtrip）测试**
  - `ics_in.ics` → parse → map → write → `ics_out.ics`
  - 再 parse `ics_out.ics` 与第一次 parse 的“关键字段集合”一致（允许排序差异）

落地建议：

- 测试文件放在 `app/src/test/resources/ics/`
- Golden 用例至少 3 个：`basic.ics`、`allday.ics`、`folding_escape.ics`

### 4.5.2 集成测试（可选）

目标：验证“写库 + 幂等更新”。

- 使用 Room in-memory DB（或临时 DB）
- 导入同一份 `.ics` 两次：
  - 第二次不新增事件数量
  - 事件字段发生变更时能覆盖更新

### 4.5.3 验收准则（建议写进提测 Checklist）

- **导入正确性**
  - `.ics` 内每个 `VEVENT` 都能生成一条事件（无崩溃、无卡死）
  - 文本字段（标题/地点/备注）转义能正确还原（`\n` 换行、`\;`、`\,`、`\\`）
  - 全日事件：UI 显示为“全天”；数据库存储为 `[当天 00:00, 次日 00:00)` 半开区间
  - 跨天事件：开始/结束时间在 UI 与列表计算正确
- **幂等性**
  - 重复导入同一文件：事件数量不增加（基于 `UID`）
  - 若 `.ics` 修改了同 UID 的事件内容：再次导入会覆盖更新（`updatedAt` 变化）
- **导出正确性**
  - 导出文件能被本应用再次导入（Roundtrip 通过）
  - 导出行尾为 CRLF；内容包含 `BEGIN:VCALENDAR/END:VCALENDAR` 与 `BEGIN:VEVENT/END:VEVENT`

### 4.5.4 示例测试文件（basic.ics）

建议将下面内容保存为 `app/src/test/resources/ics/basic.ics`（CRLF 行尾更贴近真实环境；但测试中也应兼容 LF）：

```ics
BEGIN:VCALENDAR
VERSION:2.0
PRODID:-//TCalendar//CN
CALSCALE:GREGORIAN
BEGIN:VEVENT
UID:basic-1@tcalendar
DTSTAMP:20251229T080000Z
DTSTART:20251230T010000Z
DTEND:20251230T020000Z
SUMMARY:测试会议
LOCATION:1号会议室
DESCRIPTION:第一行\\n第二行\\;含分号\\,含逗号\\\\含反斜杠
END:VEVENT
END:VCALENDAR
```

---

## 4.6 是否需要你用 Android Studio 手动操作？

**不强制**。核心正确性建议靠 **自动化单元测试 + 回环测试**（4.5）保证。

但为了演示录屏/作业验收，建议你在 v3.0 完成后做一次手动验收（5 分钟）：

1. 进入设置 → 导入/导出 → 导入 ICS，选择一份测试 `.ics`（我会提供 `basic.ics` 示例）
2. 回到月视图确认导入事件出现（事件点 + 列表）
3. 导出 ICS（选“当前月”），保存到 Download
4. 再次导入刚导出的 `.ics`，确认没有重复事件（幂等）

---

## 5. 网络订阅（E2）

> 目标：用户输入一个或多个 `ICS URL`（HTTP/HTTPS），App **定期拉取**并将远端日历合并到本地数据库；支持手动刷新；具备幂等性与增量能力（ETag/Last-Modified）。

### 5.0 可靠的“2025/2026 中国公众节假日”订阅源（推荐方案）

**结论：建议用“官方公告作为数据源”，由我们生成并托管 `.ics` 作为订阅源。**

- **权威数据源（Source of Truth）**：国务院办公厅每年发布的“部分节假日安排”通知（官方站点通常在 `gov.cn` 发布）。
- **订阅源（ICS URL）**：在本仓库维护一份 `china_public_holidays_2025_2026.ics`，并将其放到可公网访问的静态地址（最简单是 GitHub Raw）。

这样做的好处：

- **可靠**：数据来源可追溯到官方通知；文件版本可审计（git history）。
- **稳定**：订阅 URL 不依赖第三方服务，后续只需更新 `.ics` 文件内容。
- **可验收**：你手动验收时只要确认“节假日事件都出现”即可。

落地方式（你最终手动验收会用到）：

- 将 `.ics` 文件提交到 GitHub（公开仓库即可）
- 订阅 URL 使用 Raw 地址，例如：`https://raw.githubusercontent.com/<user>/<repo>/<branch>/assets/china_public_holidays_2025_2026.ics`

> 说明：我这里用的是“如何做出可靠订阅源”的方案，不强依赖我去找某个第三方现成 `.ics`。如果你更希望直接订阅第三方公共日历，也可以，但要额外评估：可用性、更新及时性、是否包含调休补班、是否会改 UID 导致重复等。

### 5.1 拉取策略（HTTP 条件请求）

- HTTP GET `url`
- 若有 `ETag`/`Last-Modified`：
  - 发送 `If-None-Match` / `If-Modified-Since`
  - 处理 `304 Not Modified`：仅更新 `lastSyncAt`

实现建议（不额外引入大依赖）：

- 使用 `HttpURLConnection`（标准库）完成 GET/headers/status 处理
- 超时：`connectTimeout/readTimeout`（例如 10s/20s）
- 字符集：按响应 header 的 charset，默认 UTF-8
- 文件大小保护：例如限制 5MB（防止订阅异常导致 OOM）

### 5.2 同步调度

- `WorkManager` 定时任务（`PeriodicWorkRequest`）
- 手动刷新：触发 `OneTimeWorkRequest`

建议实现细节：

- `SubscriptionSyncWorker`（CoroutineWorker）
  - 输入：`subscriptionId`
  - 输出：更新 `subscriptions.lastSyncAt/lastStatus/lastEtag/lastModified`
  - Work 约束：`NetworkType.CONNECTED`
- 调度策略：
  - 新增订阅后立即跑一次 OneTime
  - 开启定时：根据 `syncIntervalMinutes` 注册/更新 Periodic（最小 15 分钟，建议 UI 给 60/360/1440）

### 5.3 合并策略（关键）

以 `icsUid + subscriptionId` 作为唯一键：

- 订阅返回事件 uid 已存在：
  - 更新 `startAt/endAt/title/location/notes` 等字段（来源订阅为准）
- 订阅返回事件 uid 不存在：
  - 插入新事件（`sourceType=SUBSCRIPTION`，写入 `subscriptionId`）
- 本次订阅未返回但 DB 中存在的 uid：
  - 视为被删除：可以选择“软删除”（标记隐藏）或直接删除（推荐软删除以防误删）

补充：为了避免“远端 UID 不稳定导致重复”，对订阅源我们要求：

- 同一个节假日事件 **UID 稳定**（例如 `holiday-2025-10-01@china.gov`）
- 同一个订阅源内 UID 唯一

数据库建议：

- `events` 表上 `Index(subscriptionId, icsUid)`（已加）
- `subscriptions.url unique`

### 5.4 UI 入口（建议）

- 设置页增加“订阅日历”
  - 列表：name、上次同步时间、状态
  - 新增：输入 URL + 名称
  - 详情：手动刷新、间隔设置、删除订阅

---

## 5.5 测试方案（E2）

### 5.5.1 单元测试（推荐）

目标：不依赖真实网络，覆盖“条件请求/解析/合并”。

- **HTTP 层**
  - 通过可控的 mock server（例如 `MockWebServer`）验证：
    - 首次 200：保存 body 并记录 ETag/Last-Modified
    - 二次请求带 `If-None-Match/If-Modified-Since`
    - 304：不触发写库，仅更新 `lastSyncAt`
- **ICS 解析**
  - 复用 E1 的 `IcsParser` 单测
- **合并逻辑**
  - 给定订阅返回的 `UID` 集合：
    - 新增：插入
    - 已存在：更新（字段覆盖）
    - 不再返回：标记隐藏（软删除）或删除（按选定策略断言）

### 5.5.2 集成测试（可选）

- Room in-memory DB + mock server
- 端到端跑一次 Worker：
  - 200 -> 插入 N 条节假日
  - 304 -> 数据不变
  - 200（内容变更）-> 对应 UID 的事件被更新

---

## 5.6 你手动验收怎么做（最终验收步骤）

### A. 用“我们托管的中国节假日 2025/2026”订阅源验收（推荐）

1. 你把仓库里的 `china_public_holidays_2025_2026.ics` 放到 GitHub（Raw 可访问）
2. App 设置页 → 订阅日历 → 新增订阅：
   - 名称：`中国公众节假日（2025-2026）`
   - URL：填写 Raw 地址
3. 点“手动刷新”：
   - 期望：提示同步成功
4. 回到月视图：
   - 期望：节假日对应日期出现事件点；点开列表能看到“国庆/春节/元旦”等标题
5. 修改远端 `.ics`（例如加一个测试事件 `SUMMARY:订阅测试`），提交后再手动刷新：
   - 期望：App 内出现该事件（同 UID 更新不重复）

### B. 稳定性/错误场景验收

- 断网手动刷新：
  - 期望：提示失败但不崩溃；`lastStatus` 更新
- 同步两次：
  - 期望：不会出现重复事件（UID 幂等）

---

## 6. 农历（E3）

### 6.1 功能范围

- 月视图每个日期格显示农历“日”（初一显示“正月/二月…”）
- 可选增强：
  - 二十四节气
  - 常见节日（春节/中秋/端午等）

### 6.2 技术方案

方案 A（推荐）：集成成熟的农历计算库（本地算法，无网络）

- 优点：正确性高、开发快
- 风险：需要挑选许可证友好、体积可控的库

方案 B：自研简化算法（不推荐 v3.0）

### 6.3 缓存与性能

- `LunarService.get(date): LunarInfo`
- 按月缓存：`Map<YearMonth, Map<LocalDate, LunarInfo>>`
- Compose 重组优化：避免每个格子都实时算一遍

---

## 7. 权限与文件访问

- **导入/导出**：使用 SAF（`ACTION_OPEN_DOCUMENT` / `ACTION_CREATE_DOCUMENT`），避免读写存储权限
- **网络订阅**：`INTERNET`（仅 v3 引入）

---

## 8. 测试与验收

### 8.1 ICS

- 导入包含：普通事件、全日事件、跨天事件
- 导出后再导入：字段可逆（标题/时间/地点/备注保持一致）
- 重复导入同一文件：不会产生重复事件（基于 UID）

### 8.2 订阅

- 手动刷新成功/失败状态可见
- `304` 时不重复写库
- 删除订阅后，订阅事件按策略处理（删除或隐藏）

### 8.3 农历

- 月视图农历显示正确且滑动月份不卡顿


