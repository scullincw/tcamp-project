### TCalendar（轻历）

**轻历**是一个 Android 原生日历应用（Jetpack Compose + Room），支持 **月/周/日视图**、**日程增删改查**、**提醒通知**，并实现了 **ICS（RFC5545）导入/导出** 以及 **中国公众节假日（2025-2026）自动导入**。

- **项目名**：`TCalendar`
- **包名**：`com.scullincw.tcalendar`
- **App 名称**：轻历

---

### 功能概览

- **视图**：月视图 / 周视图 / 日视图
- **日程**：新建 / 编辑 / 查看 / 删除
- **提醒**：通知提醒（基于 `AlarmManager` + `Notification`）
- **ICS 导入/导出**：设置页支持导入 `.ics` / 导出 `.ics`
- **节假日**：启动时自动导入 `2025-2026` 中国公众节假日（节假日事件仅可查看、无提醒、UI 颜色区分）

---

### 文档

这些文档统一放在 `cursor-workspace/`：

- **PRD**：`cursor-workspace/PRD.md`
- **RFC 5545 笔记**：`cursor-workspace/RFC5545_iCalendar_Notes.md`
- **MVP 技术设计**：`cursor-workspace/TECH_DESIGN_MVP.md`
- **v2 UI/UX 技术设计**：`cursor-workspace/TECH_DESIGN_V2.md`
- **v3 扩展技术设计**：`cursor-workspace/TECH_DESIGN_V3.md`
- **TODO**：`cursor-workspace/TODO.md`

作业原始说明已移动到：`cursor-workspace/README.md`

---

### 环境依赖

- **Android Studio**：建议最新稳定版
- **JDK**：17（本项目 `compileOptions`/`kotlinOptions` 使用 Java 17）
- **Android SDK**：已在 `app/build.gradle.kts` 配置 `minSdk=26`、`targetSdk=36`、`compileSdk=36`

---

### 启动运行（Android Studio）

1. 打开 Android Studio → `File -> Open`，选择项目根目录：`/Users/mac/cursor-workspace/tcamp-project`
2. 等待 Gradle Sync 完成
3. 选择设备：
   - **模拟器**：Device Manager 创建/启动 AVD（建议 API 33+）
   - **真机**：开启「开发者选项 -> USB 调试」，USB 连接并授权
4. 点击右上角 ▶️ `Run 'app'`

---

### 本地构建/测试（命令行）

在项目根目录执行：

```bash
./gradlew test
./gradlew assembleDebug
```

---

### 调试方式

- **Logcat**：推荐使用过滤关键字 `TCAL_DEBUG`（如有）
- **常见排查点**：
  - **提醒不准时**：Android 12+ 可能因精确闹钟权限导致降级为非精确提醒
  - **导入节假日未出现**：如果你之前已经导入过一次，会被标记跳过；可清理应用数据后再验证

---

### 目录结构（核心）

- `app/src/main/java/com/scullincw/tcalendar/ui/`：Compose UI + Navigation
- `app/src/main/java/com/scullincw/tcalendar/ui/viewmodel/`：ViewModel
- `app/src/main/java/com/scullincw/tcalendar/data/`：Room/Repository
- `app/src/main/java/com/scullincw/tcalendar/domain/`：UseCases
- `app/src/main/java/com/scullincw/tcalendar/ics/`：ICS 解析/生成
- `app/src/main/java/com/scullincw/tcalendar/reminder/`：提醒调度/通知
- `app/src/main/assets/ics/`：内置 ICS（示例、节假日）
