# RFC 5545（iCalendar）规范笔记（面向实现）

> 目的：为本项目的“事件导入导出 / 网络订阅 / 重复规则 / 提醒（VALARM）”等扩展能力提供可落地的规范摘要与字段映射。  
> 说明：本文是工程导向摘要，权威定义以 RFC 原文为准。

---

## 1. iCalendar 是什么

`RFC 5545` 定义了 iCalendar 对象：以纯文本方式表示“日历/日程信息”的标准格式，文件常见扩展名为 **`.ics`**（以及 `text/calendar` MIME）。

- **典型用途**：跨应用交换事件、任务、日历订阅（WebCal/HTTP 拉取 `.ics`）。
- **核心思想**：一个 iCalendar 对象由若干“组件（component）”与“属性（property）”组成。

参考（原文）：

- [RFC 5545（RFC Editor）](https://www.rfc-editor.org/rfc/rfc5545)
- [RFC 5545（IETF Datatracker HTML）](https://datatracker.ietf.org/doc/html/rfc5545)

---

## 2. 文件/语法层面（解析器必看）

### 2.1 结构：BEGIN/END 成对

最外层为 `VCALENDAR`：

- `BEGIN:VCALENDAR` ... `END:VCALENDAR`
- 内部包含一个或多个组件，例如：`VEVENT`、`VTODO`、`VTIMEZONE` 等

### 2.2 Content Line 与换行折叠（Line Folding）

iCalendar 以“内容行（content line）”为单位。规范要求：

- 行以 `CRLF` 结尾
- 单行过长时可折叠：下一行以**空格或制表符**开头表示与上一行续接
- 解析时需要做 **unfold**：将折叠行还原成一行

### 2.3 字符转义（常见坑）

部分属性值使用转义序列（尤其 `SUMMARY`/`DESCRIPTION`/`LOCATION` 一类文本字段）：

- `\\n` 或 `\\N`：换行
- `\\,`：逗号
- `\\;`：分号
- `\\\\`：反斜杠

实现导入时需要“反转义”，导出时需要“转义”，避免出现解析错误或内容错乱。

---

## 3. 组件（Components）概览

### 3.1 `VCALENDAR`（容器）

常见属性（至少建议包含）：

- `VERSION:2.0`
- `PRODID:`（生产者标识）
- `CALSCALE:GREGORIAN`（可选但常见）

### 3.2 `VEVENT`（事件）

`VEVENT` 是日程应用最核心的组件，常见属性如下（括号内给出本项目字段映射建议）：

- `UID`（**event.id 的跨系统唯一标识**；导入时用来做“去重/更新”）
- `DTSTAMP`（生成/更新时间戳；本地可用 `updatedAt` 映射）
- `DTSTART`（开始时间 -> `startAt`）
- `DTEND` 或 `DURATION`（结束时间 -> `endAt`，或由持续时间推导）
- `SUMMARY`（标题 -> `title`）
- `DESCRIPTION`（备注 -> `notes`）
- `LOCATION`（地点 -> `location`）
- `STATUS`（可选：`CONFIRMED/TENTATIVE/CANCELLED`）
- `TRANSP`（可选：忙闲透传，`OPAQUE/TRANSPARENT`）

#### 3.2.1 全日事件（All-day）

当日期为“全日”时，时间值通常使用 **DATE** 类型（只含日期，不含时分秒），例如：

- `DTSTART;VALUE=DATE:20251225`
- `DTEND;VALUE=DATE:20251226`（**注意**：对全日事件，`DTEND` 往往是“结束日期的次日”，即半开区间）

本项目建议：

- `allDay=true` 时，UI 以日期选择为主
- 存储层仍可统一用 `epoch millis`，但需约定全日的开始为当天 00:00，结束为次日 00:00（或记录为日期并在映射时处理）

#### 3.2.2 时区（TZID）与 UTC（Z）

`DTSTART/DTEND` 可能出现：

- 末尾带 `Z`：UTC 时间，例如 `20251212T090000Z`
- 或带参数 `TZID=Asia/Shanghai`：本地时区时间

导入建议：

- 优先解析 `TZID`，并在缺省时采用系统时区
- 若带 `Z`，按 UTC 转换到本地展示

### 3.3 `VALARM`（提醒）

`VALARM` 通常作为 `VEVENT` 的子组件存在，用于描述提醒触发方式。

常见属性：

- `ACTION:DISPLAY`（显示通知；移动端最常见）
- `TRIGGER:-PT10M`（提前 10 分钟；也可能是绝对时间）
- `DESCRIPTION:`（提醒文案，可选）

本项目映射建议：

- 将 `TRIGGER` 的相对偏移转换为 `offsetMinutes`（如 `-PT30M` -> `-30`）
- 导出时，将本地多提醒数组生成多个 `VALARM`

### 3.4 重复（RRULE / EXDATE / RDATE）

重复规则在 `VEVENT` 上通过 `RRULE` 描述，例如：

- `RRULE:FREQ=WEEKLY;BYDAY=MO,WE,FR`

常见字段：

- `FREQ`：`DAILY/WEEKLY/MONTHLY/YEARLY`
- `INTERVAL`：间隔
- `BYDAY/BYMONTHDAY/BYMONTH`：筛选条件
- `COUNT` 或 `UNTIL`：结束条件（次数/截止日期）

例外与补充：

- `EXDATE`：排除某些发生日期
- `RDATE`：额外增加某些发生日期

MVP 建议：

- 若暂不支持复杂重复，可先在导入时“降级”为单次事件或仅支持 `FREQ + INTERVAL + BYDAY + UNTIL/COUNT` 的子集

### 3.5 `VTIMEZONE`（时区定义）

复杂场景（夏令时）会在 `.ics` 内携带 `VTIMEZONE` 定义，并在事件上以 `TZID` 引用。

本项目建议：

- MVP：只要能正确解析常见 `TZID` 与 `Z`（UTC）即可
- 扩展：解析 `VTIMEZONE`，在不依赖系统时区数据库的情况下仍能还原历史时区规则

---

## 4. 最小可用 `.ics` 示例（包含提醒）

```ics
BEGIN:VCALENDAR
VERSION:2.0
PRODID:-//TCamp Calendar//CN
BEGIN:VEVENT
UID:demo-1@tcamp
DTSTAMP:20251212T090000Z
DTSTART:20251225T100000Z
DTEND:20251225T110000Z
SUMMARY:圣诞节聚会
DESCRIPTION:与朋友们一起庆祝圣诞节。\\n记得带礼物。
LOCATION:张三家
BEGIN:VALARM
ACTION:DISPLAY
TRIGGER:-PT30M
DESCRIPTION:30 分钟后开始：圣诞节聚会
END:VALARM
END:VEVENT
END:VCALENDAR
```

---

## 5. 与本项目的字段映射（建议）

- `VEVENT.UID` -> `events.id`（或单独存 `icsUid`，本地自增 id 另存）
- `SUMMARY` -> `title`
- `DTSTART/DTEND` -> `startAt/endAt`
- `DESCRIPTION` -> `notes`
- `LOCATION` -> `location`
- `VALARM.TRIGGER` -> `reminders.offsetMinutes`
- `RRULE/EXDATE/RDATE` ->（扩展）`rrules`/`exceptions` 表



