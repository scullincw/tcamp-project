# TODO（开发任务清单）

> 对应 v2.0 UI/UX 优化阶段

---

## 1. 首页（Home）UI 升级
- [x] **日历网格优化**
  - [x] 选中态：使用 `Primary` 色实心圆背景，文字反白。
  - [x] 今日态：若未选中，文字/边框高亮。
  - [x] 事件点：移至日期下方，最多显示 3 个点。
- [x] **日程列表优化**
  - [x] 左侧时间轴样式（Start - End）。
  - [x] 右侧内容卡片化（Background / SurfaceVariant）。
  - [x] 空状态插画/提示优化。

## 2. 详情页（Detail）UI 升级
- [x] **信息布局重构**（参考 TECH_DESIGN_V2）
  - [x] 顶部标题区（大字号）。
  - [x] 图标 + 内容列表（时间、地点、提醒、备注）。
- [x] **操作栏优化**
  - [x] 顶部导航栏：左侧关闭（X），右侧编辑（✎）和删除（🗑）。

## 3. 编辑页（Edit）UI 升级
- [x] **表单分组与样式**
  - [x] 标题输入框：置顶、大字号、弱边框风格。
  - [x] 时间选择区：日期与时间分开显示，点击弹窗。
  - [x] 辅助信息区：地点、备注使用图标引导的输入行。
- [x] **交互优化**
  - [x] 提醒选择：改为 BottomSheet 多选。
  - [x] 键盘避让：确保备注栏可见（`imePadding`）。

## 4. 工程与质量
- [x] 移除 `TCAL_DEBUG` 日志与 HTTP/NDJSON 埋点工具（v0.1 遗留）。
- [x] 整理资源文件（图标、字符串）。

---

# v3.0（扩展要求：导入导出 / 订阅 / 农历）

> 设计文档：`cursor-workspace/TECH_DESIGN_V3.md`

## 5. ICS 导入/导出（RFC5545 子集）
- [ ] 新增 `ics/` 模块：`IcsParser`（unfold/转义/DATE vs DATE-TIME/TZ）+ `IcsWriter`
- [ ] Room 扩展：`events` 增加 `sourceType/icsUid/subscriptionId/etag/lastModified`（迁移）
- [ ] SAF 导入：选择 `.ics` → 解析 → 幂等写库（按 UID 去重/更新）
- [ ] SAF 导出：选择导出范围（全部/当前月/选中日）→ 生成 `.ics` → 保存
- [ ] 导入导出验收：全日/跨天/普通事件可逆

## 6. 网络订阅（ICS URL）
- [ ] 新表 `subscriptions`（URL 唯一、间隔、lastEtag/lastModified、状态）
- [ ] HttpClient：支持 ETag/Last-Modified 条件请求 + 304
- [ ] WorkManager：手动刷新（OneTime）+ 定时刷新（Periodic）
- [ ] 合并策略：`subscriptionId + icsUid` 幂等 upsert；未返回项按策略隐藏/删除
- [ ] UI：设置页增加订阅管理（新增/删除/启用/刷新/状态）

## 7. 农历（日期/节气/节日）
- [ ] 选型：引入成熟农历库（许可证友好、离线可用）
- [ ] `lunar/`：`LunarService` + 按月缓存
- [ ] 月视图：日期格显示农历日；初一显示月份名（可选节气/节日）
- [ ] 性能：滑动月份不卡顿（缓存命中）
