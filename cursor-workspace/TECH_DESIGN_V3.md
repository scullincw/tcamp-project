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

参考：`cursor-workspace/RFC5545_iCalendar_Notes.md`（已整理字段映射与坑点）。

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

### 4.3 导入流程（幂等与去重）

1. 用户通过 SAF 选择 `.ics` 文件
2. `IcsParser.parse()` 得到事件列表
3. 对每个 `VEVENT`：
   - 若 `icsUid` 在 DB 中已存在：更新该事件（按 `DTSTAMP` 或“以导入为准”策略）
   - 否则：插入新事件，并记录 `sourceType=IMPORT`、`icsUid`
4. 提醒导入：
   - v3.0 先忽略或仅支持单 VALARM（避免权限/准时性复杂度）
5. 展示导入结果（成功/失败数量、失败原因）

### 4.4 导出流程

- 用户选择“导出范围”：
  - 全部
  - 当前月
  - 选中日期
- 生成 `.ics` 文本并通过 SAF 保存到用户选择的位置

---

## 5. 网络订阅（E2）

### 5.1 拉取策略

- HTTP GET `url`
- 若有 `ETag`/`Last-Modified`：
  - 发送 `If-None-Match` / `If-Modified-Since`
  - 处理 `304 Not Modified`：仅更新 `lastSyncAt`

### 5.2 同步调度

- `WorkManager` 定时任务（`PeriodicWorkRequest`）
- 手动刷新：触发 `OneTimeWorkRequest`

### 5.3 合并策略（关键）

以 `icsUid + subscriptionId` 作为唯一键：

- 订阅返回事件 uid 已存在：
  - 更新 `startAt/endAt/title/location/notes` 等字段（来源订阅为准）
- 订阅返回事件 uid 不存在：
  - 插入新事件（`sourceType=SUBSCRIPTION`，写入 `subscriptionId`）
- 本次订阅未返回但 DB 中存在的 uid：
  - 视为被删除：可以选择“软删除”（标记隐藏）或直接删除（推荐软删除以防误删）

### 5.4 UI 入口（建议）

- 设置页增加“订阅日历”
  - 列表：name、上次同步时间、状态
  - 新增：输入 URL + 名称
  - 详情：手动刷新、间隔设置、删除订阅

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


