# Pane 闹钟待处理列表与排期（2026-11-26）

> 基于 `WindowAlarm` 源码、`app/build` 合并清单、`Pane-v1.0.0-cn-release.apk` 及近期两轮迭代（`929d58e` 及 2026-11-26 更新）核查结果整理，供后续版本排期与跟踪使用。

---

## 一、已核实排除的外部报告误判项与备忘

以下问题经源码与打包产物交叉核验，已确认属于外部报告误判或已完成工程隔离，**无需返工**：

- [x] **隐私政策与用户协议外链已上线**：`https://xmeverylucky.cn/pane/privacy.html` 与 `terms.html` 已通过 `pane-legal` 静态站上线且可访问。
- [x] **`global` 风味已移除电池优化豁免权限**：`app/src/global/AndroidManifest.xml`（L5–L7）已通过 `tools:node="remove"` 剥离 `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`，且 `SHOW_BATTERY_GUIDE = false`。
- [x] **精确闹钟权限已做版本上限隔离**：主 `app/src/main/AndroidManifest.xml`（L5–L7）已对 `SCHEDULE_EXACT_ALARM` 限定 `android:maxSdkVersion="32"`，未与 API 33+ 的 `USE_EXACT_ALARM` 冲突。
- [x] **零 `INTERNET` 权限已验证**：`cnRelease` 与 `globalRelease` 的合并清单均 100% 不含 `android.permission.INTERNET`。
- [x] **无 `runtime-retain` 内存泄漏风险**：`androidx.compose.runtime:runtime-retain` 仅作为 Compose BOM `2026.02.01` 的传递依赖引入，全项目零处调用 `retain {}`。
- [x] **响铃页无壁纸低对比度问题**：`RingActivity.kt` 使用自有渐变背板与半透明卡片搭配高对比文字，未叠加系统桌面壁纸，且已补齐深色夜间模式。

### 合规与发版核对备忘
- [ ] **核对主体地区表述口径**：签名证书归属地为 Shanghai，而隐私政策与用户协议正文联系地址写为中国湖北省武汉市；提交国内应用商店人工审核时留意两者口径是否需要统一。
- [ ] **复核 2027 年官方放假与调休数据**：`app/src/main/java/cn/xmeverylucky/pane/domain/ChinaHolidayCalendar.kt`（L35–L67）标注 `2027 年（国办发明电〔2026〕10号）`，正式发版前需逐日对照国务院办公厅正式公告核实放假与补班日期。
- [ ] **发新版本前递增版本号**：当前 `app/build.gradle.kts`（L32–L33）仍为 `versionCode = 1`、`versionName = "1.0.0"`，相对 `Pane-v1.0.0-release/` 已有新增功能，正式发布新包前需递增版本号并重新打包。

---

## 二、业务问题处理进度（按紧迫度排级）

### B0｜仅发海外时为硬阻塞
- [ ] **`global` 国际版完整本地化（硬编码中文与 `zh-Hans` 锁死）**
  - **现状与影响**：缺少 `values-en/strings.xml`；UI、通知、新增设置页（`SettingsScreen.kt`）、锁屏测试页（`LockScreenTestScreen.kt`）及 `PermissionIssue` 枚举仍为硬编码中文，且 `app/src/main/java/cn/xmeverylucky/pane/ui/Format.kt`（L20）写死了 `Locale.forLanguageTag("zh-Hans")`，无法直接通过 Google Play 海外审核与 `USE_FULL_SCREEN_INTENT` 英文申报。
  - **排期提示**：若近期仅发国内 `cn` 渠道，此项可留在海外发版前集中处理。

### B1｜国内核心留存与信任闭环（已完成）
- [x] **支持「中国大陆法定节假日及周末调休补班」**：已新增 `ChinaHolidayCalendar.kt`（2025–2027 年）、`Alarm.scheduleMode`（`WEEKDAYS / CN_WORKDAY / CN_HOLIDAY`）及 `includeDates`，接入 `NextTriggerCalculator.matchesDate` 与编辑页 UI。
- [x] **防拦截页新增「10 秒锁屏模拟响铃测试」**：已新增 `LockScreenTestScreen.kt`、`RingPopupPolicy.kt`、`AlarmScheduler.scheduleLockScreenTest` 及广播→服务 `handoffWakeLock`。

### B2｜跨午夜显示缺陷（已完成）
- [x] **修复习惯提醒卡片漏掉「（次日）」标识**：已删除 `HabitScreen.kt` 重复实现，统一调用 `Format.kt` 的 `describeHabitReminderMeta` / `describeWindow`（经 `FormatTest` 覆盖验证）。

### 外部非代码合规事项备忘
- [ ] **软件著作权与 ADV 互认**：补齐软著材料，推进 vivo（个人开发者通道）或小米开放平台（支持纯单机免备案申诉路径）首发上架，完成华米 OV 耀四端 ADV 侧载实名互认。
- [ ] **Google Play 新账号闭测与申报**：完成 12 名测试者连续 14 天闭测，准备含英文“Dismiss / Snooze”界面的锁屏截图通过 `USE_FULL_SCREEN_INTENT` 专项申报（依赖 B0 本地化完成）。
- [ ] **生产环境崩溃感知评估**：目前 `DiagLog` 仅在 `BuildConfig.DEBUG` 启用（`App.kt` L36–L42），若后续需要排查线上偶发崩溃，可在坚持零联网前提下评估“本地记录最近一次崩溃并在关于页供用户手动复制发邮件”。

---

## 三、代码冗余与工程清理进度

### R1｜高优先级
- [x] **裁剪 `cn` 风味模拟器 ABI**：`app/build.gradle.kts`（L41–L43）已配置 `abiFilters += listOf("arm64-v8a", "armeabi-v7a")`。
- [ ] **修复 `.gitignore` 误屏蔽单元测试**：`.gitignore`（L20）仍忽略 `app/src/test/`（按当前要求继续维持测试文件不跟踪状态；若后续团队协作或 CI 需要可再放开）。
- [x] **收敛 3 处重复的时段文案拼接（同步解决 B2）**：已统一收敛至 `Format.kt`。
- [x] **清理首发新包无用的历史兼容死代码**：
  - [x] 删除 `ZoneStatusNotifier.kt` 及 `App.kt` 调用。
  - [x] 移除 `App.kt` 中的 `migrateToDeviceStorage`。
  - [x] 清理 `app/proguard-rules.pro` 失效 `R$raw` 规则。
  - [x] 清理 5 处残留的 `android.resource://` 铃声过滤。
  - [x] 清理 `RingService.kt` / `GentleReminderNotifier.kt` 未使用导入及 `AlarmEditScreen.kt` 空壳透传 `SegmentedSelector`。

### R2｜中优先级
- [x] **删除零引用属性与死方法**：已移除 `Alarm.hasWindow` 与 `NextTriggerCalculator.occurrence / localPoints`。
- [x] **清理多余解释性注释**：已删除原 4 处冗余注释及 `AlarmFeedback.crescendoVolume` 字面复述注释；保留夏令时临界窗口、防坑顺序、文号及测试上下文注释。
- [x] **更新小处遗留与冗余实现**：`RingService.kt` WakeLock Tag 已改为 `"Pane:ring"`；`AboutScreen.kt` 已直接读取 `BuildConfig.VERSION_NAME / VERSION_CODE`。
- [x] **清理仓库外围废弃/重复文件**：已移除 `tools/`、`sounds/`、`licenses/Outfit-OFL.txt` 与 `web/`，以 `pane-legal/` 作为线上法律页面唯一源头。

### R3｜低优先级（部分完成，剩余项可后续重构）
- [x] **抽取 `Vibrator` 兼容与音频渐强反馈工具**：已统一收敛至 `app/src/main/java/cn/xmeverylucky/pane/ring/AlarmFeedback.kt`，并补充 Android 13+ `VibrationAttributes.USAGE_ALARM`。
- [ ] **抽取二级页面共用顶栏与顶部渐变遮罩**：目前 6 个二级页面（`AlarmEditScreen`、`AboutScreen`、`HabitScreen`、`ReliabilityGuide`、`LockScreenTestScreen`、`SettingsScreen`）仍各自重复 `60.dp` 顶栏、3 段式 `BaseTop` 渐变遮罩与返回按钮布局，可抽至 `Glass.kt`。
- [ ] **抽取 `.tmp` 原子写入落盘工具**：`AlarmStore.kt`（L50–L55）与 `HabitStore.kt`（L55–L60）仍各写一份。

---

## 四、近期新增与已完成的优化项（原 L1 与体验增强）

- [x] **可选「音量渐强唤醒（Crescendo）」**（原 L1）：已落地 `AlarmFeedback.kt` 与全局设置项（关闭 / 10 秒 / 30 秒 / 60 秒），短时长时段闹钟自动按 70% 压缩渐强时长。
- [x] **深色液态玻璃主题与冷启动防闪屏**（原 L1）：已实现 `ThemeMode`（跟随系统 / 浅色 / 深色）、`DarkGlassPalette`、`SettingsScreen.kt` 独立设置页、`ZoneSettingsDialog` 整合弹窗，并补齐 `values/themes.xml`、`values-night/themes.xml` 与 `applyPaneWindowBackground` 修复冷启动及夜间响铃闪白。
- [x] **响铃实体按键响应与防误触**：已支持音量+ 贪睡、音量- 结束本轮、电源键熄屏贪睡（含 500ms `ScreenOffSnoozeGuard`）。
- [x] **同步修复 `ZoneSetupScreen.kt` 入口文案**：已将旧文案「…」同步更新为「设置」。

---

## 五、仍待排期的深入优化项（按后续迭代价值排序）

### L2｜差异化深化与商业化
- [ ] **SAF 导入自定义排班表（`.ics` / JSON）与未来年份调休表**：复用现有 SAF 能力扩展轮班/大小周/自定义排班导入，并允许免发版更新年度调休表。
- [ ] **SAF 本地音频文件夹随机轮播唤醒**：在现有单文件导入基础上，支持绑定本地目录实现每日随机轮播铃声。
- [ ] **旧机型（Android 8–11）视觉降级精修 & 「高对比/省电模式」开关**：为不支持实时模糊/折射的 API < 31 设备优化分层渲染，并在设置页提供关闭实时液态玻璃特效的省电/高对比开关。
- [ ] **零联网双轨买断基础设施（按商业化节奏启动）**：坚守无 `INTERNET` 权限底线——`cn` 渠道采用本地内置公钥验签离线激活码解锁 Pro；`global` 渠道采用同签名独立付费应用 `Pane Pro Key` 本地校验解锁。

### 暂不建议投入
- **报告提议的「StandBy 充电横屏待机时钟」与「多城滑动轴工作台」**：开发与充电发热/OLED 防烧屏调优成本高，且容易冲散当前「时段闹钟 + 出行独立时区 + 习惯轻提醒」的核心产品主轴。
