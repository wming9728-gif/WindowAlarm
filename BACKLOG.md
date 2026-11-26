# Pane 闹钟待处理列表与排期（2026-11-25）

> 基于 `WindowAlarm` 源码、`app/build` 合并清单、`Pane-v1.0.0-cn-release.apk` 及外围静态文件的核查结果整理，供后续版本排期与重构跟踪使用。

---

## 一、已核实排除的外部报告误判项与备忘

以下问题经源码与打包产物交叉核验，已确认属于外部报告误判或已完成工程隔离，**无需返工**：

- [x] **隐私政策与用户协议外链已上线**：`https://xmeverylucky.cn/pane/privacy.html` 与 `terms.html` 已通过 `pane-legal` 静态站上线且可访问。
- [x] **`global` 风味已移除电池优化豁免权限**：`app/src/global/AndroidManifest.xml`（L5–L7）已通过 `tools:node="remove"` 剥离 `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`，且 `SHOW_BATTERY_GUIDE = false`。
- [x] **精确闹钟权限已做版本上限隔离**：主 `app/src/main/AndroidManifest.xml`（L5–L7）已对 `SCHEDULE_EXACT_ALARM` 限定 `android:maxSdkVersion="32"`，未与 API 33+ 的 `USE_EXACT_ALARM` 冲突。
- [x] **零 `INTERNET` 权限已验证**：`cnRelease` 与 `globalRelease` 的合并清单（`app/build/intermediates/merged_manifests/.../AndroidManifest.xml`）均 100% 不含 `android.permission.INTERNET`。
- [x] **无 `runtime-retain` 内存泄漏风险**：`androidx.compose.runtime:runtime-retain` 仅作为 Compose BOM `2026.02.01` 的传递依赖引入，全项目零处调用 `retain {}`。
- [x] **响铃页无壁纸低对比度问题**：`RingActivity.kt`（L226–L283）使用自有浅灰蓝背板与白底半透明卡片搭配 `#18181B` 深黑文字，未叠加系统桌面壁纸。

### 合规与仓库维护备忘
- [ ] **核对主体地区表述口径**：签名证书归属地为 Shanghai，而隐私政策与用户协议正文联系地址写为中国湖北省武汉市；提交国内应用商店人工审核时留意两者口径是否需要统一。
- [ ] **保持静态法律页单一数据源**：目前 `WindowAlarm/web/` 与外层 `pane-legal/` 同时存有 `index.html`、`privacy.html`、`terms.html`，后续修订条款时需以 `pane-legal/` 为唯一源头，避免两边文案不同步。

---

## 二、当前需解决的业务问题（按紧迫度排级）

### B0｜仅发海外时为硬阻塞
- [ ] **`global` 国际版完整本地化（硬编码中文与 `zh-Hans` 锁死）**
  - **现状与影响**：已构建 `global-release.aab`，但缺少 `values-en/strings.xml`；Kotlin 代码（UI 文案、通知内容、`MainActivity.kt` L506–L514 的 `PermissionIssue` 枚举等）存在大量硬编码中文，且 `app/src/main/java/cn/xmeverylucky/pane/ui/Format.kt`（L18）写死了 `Locale.forLanguageTag("zh-Hans")`，无法直接通过 Google Play 海外审核与 `USE_FULL_SCREEN_INTENT` 英文申报。
  - **排期提示**：若近期仅发国内 `cn` 渠道，此项可降级至海外发版前处理。

### B1｜国内核心留存与信任闭环
- [ ] **支持「中国大陆法定节假日及周末调休补班」**
  - **现状与影响**：目前重复闹钟仅支持固定星期重复 + 手动逐日勾选 `skipDates`（`app/src/main/java/cn/xmeverylucky/pane/domain/Alarm.kt` L33–L36、`app/src/main/java/cn/xmeverylucky/pane/domain/NextTriggerCalculator.kt` L250–L253）；既无法自动跳过法定节假日，也无法在周末调休补班日触发周一至周五闹钟，直面系统自带时钟的功能挤压。
  - **落地方向**：在 `Alarm` 新增工作日排班模式及可选 `includeDates`，内置纯离线年度法定放假/调休静态表并在 `NextTriggerCalculator.matchesDate` 统一判断。
- [ ] **防拦截页新增「10 秒锁屏模拟响铃测试」**
  - **现状与影响**：国产 ROM 的「后台弹出界面 / 锁屏显示 / 自启动」无法通过系统 API 直接探测开关状态，当前只能在真实漏弹后被动记录告警（`app/src/main/java/cn/xmeverylucky/pane/ring/RingService.kt` L187–L196）。
  - **落地方向**：在 `app/src/main/java/cn/xmeverylucky/pane/ui/ReliabilityGuide.kt`（L389）增加一键演练入口，触发后提示用户锁屏，10 秒后走真实 `AlarmClock` + `RingService` 全链路响铃，成功弹出即清除 `lockScreenPopupFailed` 警告。

### B2｜跨午夜显示缺陷
- [ ] **修复习惯提醒卡片漏掉「（次日）」标识**
  - **现状与影响**：`app/src/main/java/cn/xmeverylucky/pane/ui/HabitScreen.kt`（L578–L591）的 `describeHabitReminderMeta` 单独拼接了一套时段文案，漏判了 `windowEnd < windowStart` 跨午夜场景，导致跨午夜习惯提醒卡片不显示「（次日）」。

### 外部非代码合规事项备忘
- [ ] **软件著作权与 ADV 互认**：补齐软著材料，推进 vivo（个人开发者通道）或小米开放平台（支持纯单机免备案申诉路径）首发上架，完成华米 OV 耀四端 ADV 侧载实名互认。

---

## 三、代码冗余与工程清理（按优先级排级）

### R1｜高优先级（影响包体体积、启动 IO、版本控制或导致逻辑分叉）
- [ ] **裁剪 `cn` 风味模拟器 ABI**：在 `app/build.gradle.kts`（L38–L41）的 `cn` 风味增加 `ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }`，剔除真机分发包中冗余的 `x86` / `x86_64` 原生库（`libandroidx.graphics.path.so`）。
- [ ] **修复 `.gitignore` 误屏蔽单元测试**：从 `.gitignore`（L20）移除 `app/src/test/`，使 `app/src/test/java/cn/xmeverylucky/pane/domain/NextTriggerCalculatorTest.kt` 纳入 Git 版本控制。
- [ ] **收敛 3 处重复的时段文案拼接（同步解决 B2）**：将 `app/src/main/java/cn/xmeverylucky/pane/ui/Format.kt`（L31–L44 `describeWindow`）、`app/src/main/java/cn/xmeverylucky/pane/ui/AlarmListScreen.kt`（L770–L778 `windowTail`）与 `app/src/main/java/cn/xmeverylucky/pane/ui/HabitScreen.kt`（L578–L591 `describeHabitReminderMeta`）统一收敛至 `Format.kt`。
- [ ] **清理首发新包无用的历史兼容死代码**：
  - [ ] 删除 `app/src/main/java/cn/xmeverylucky/pane/zone/ZoneStatusNotifier.kt` 整个文件及 `app/src/main/java/cn/xmeverylucky/pane/App.kt`（L48）对其调用（`cn.xmeverylucky.pane` 从未创建过旧 `"zone_status"` 渠道）。
  - [ ] 移除 `app/src/main/java/cn/xmeverylucky/pane/App.kt`（L43、L74–L88）的 `migrateToDeviceStorage`（首发版直接在设备加密存储读写，避免每次冷启动主线程做 3 次无效文件检查）。
  - [ ] 清理 `app/proguard-rules.pro`（L1–L3）中失效的 `cn.xmeverylucky.pane.R$raw { public static int ring_*; }` 规则（`res/raw` 已不存在）。
  - [ ] 清理或收敛 5 处残留的 `android.resource://` 铃声过滤：`app/src/main/java/cn/xmeverylucky/pane/data/AlarmStore.kt`（L102）、`app/src/main/java/cn/xmeverylucky/pane/ring/GentleReminderNotifier.kt`（L135）、`app/src/main/java/cn/xmeverylucky/pane/ring/RingService.kt`（L124）、`app/src/main/java/cn/xmeverylucky/pane/ui/AlarmEditScreen.kt`（L760、L1052）。

### R2｜中优先级（零引用死代码、遗留细节与仓库冗余文件）
- [ ] **删除零引用属性与死方法**：
  - `app/src/main/java/cn/xmeverylucky/pane/domain/Alarm.kt`（L47）：`val hasWindow: Boolean`（零引用）。
  - `app/src/main/java/cn/xmeverylucky/pane/domain/NextTriggerCalculator.kt`（L93–L114）：`internal fun occurrence(...)` 与 `internal fun localPoints(...)`（引入步长快跳后已无任何调用）。
- [ ] **清理 4 处多余解释性注释**：详见下方[第四节明细](#四多余解释性注释明细)。
- [ ] **更新小处遗留与冗余实现**：
  - `app/src/main/java/cn/xmeverylucky/pane/ring/RingService.kt`（L74）：WakeLock Tag 仍残留旧项目名 `"WindowAlarm:ring"`，建议统一改为 Pane 标识。
  - `app/src/main/java/cn/xmeverylucky/pane/ui/AboutScreen.kt`（L331–L345）：手写的 `readAppVersion` 可直接改为读取 `BuildConfig.VERSION_NAME` 与 `BuildConfig.VERSION_CODE`。
- [ ] **归档或清理仓库外围废弃/重复文件**：
  - `WindowAlarm/tools/`（`gen_ringtones.py`、`make_celestial.py`）与 `WindowAlarm/sounds/`（已废弃内置铃声的生成脚本与素材，不参与构建）。
  - `WindowAlarm/licenses/Outfit-OFL.txt`（与 `app/src/main/assets/licenses/OFL-1.1.txt` 内容重复）。
  - `WindowAlarm/web/`（与已上线的 `pane-legal/` 静态站重复）。

### R3｜低优先级（结构抽离，不改不影响运行，可随迭代顺手重构）
- [ ] **抽取二级页面共用顶栏与顶部渐变遮罩**：合并 `AlarmEditScreen.kt`（L227–L249）、`AboutScreen.kt`（L204–L224、`AboutTopBar`）、`HabitScreen.kt`（L132–L152、`HabitTopBar`）及 `ReliabilityGuide.kt`（L452–L499、`ReliabilityTopBar`）中重复的 `60.dp` 顶栏、3 段式 `BaseTop` 渐变遮罩与返回按钮布局至 `Glass.kt`。
- [ ] **抽取重复的系统与持久化工具片段**：
  - `Vibrator` 版本兼容获取：`RingService.kt`（L203–L208）与 `GentleReminderNotifier.kt`（L116–L121）。
  - `.tmp` 原子写入落盘：`AlarmStore.kt`（L49–L54）与 `HabitStore.kt`（L55–L60）。

---

## 四、多余解释性注释明细

以下 4 处主代码注释属于“复述代码字面逻辑”或“开发/宣传片对接过程残留”，建议删除：

- [ ] `app/src/main/java/cn/xmeverylucky/pane/ui/HabitScreen.kt`（L346）
  - 注释：`// 按时间正序排列：左起 6 天前 -> 右侧今天，与宣传片柱状图完全一致`
  - 原因：下一行 `(6L downTo 0L).map { today.minusDays(it) }` 已自解释，“宣传片柱状图”为过程残留。
- [ ] `app/src/main/java/cn/xmeverylucky/pane/ring/RingActivity.kt`（L400）
  - 注释：`// 拖动到达最右侧时立即触发关闭，无需等待松手或额外动画`
  - 原因：逐字复述了紧随其后的 `if (next >= maxOffsetPx * 0.96f) { ... currentOnDismiss() }` 逻辑。
- [ ] `app/src/main/java/cn/xmeverylucky/pane/ring/GentleReminderNotifier.kt`（L143）
  - 注释：`// 若上一条轻提醒短音仍在播放，先安全释放，防止多个原生 MediaPlayer 并发驻留`
  - 原因：`stopActiveSound?.invoke()` 命名已充分表意。
- [ ] `app/src/main/java/cn/xmeverylucky/pane/domain/NextTriggerCalculator.kt`（L140）
  - 注释：`// 若最后一个点本身就晚于阈值，必然存在满足条件的触发点`
  - 原因：复述了 `if (ZonedDateTime.of(lastLocal, zone).toInstant().isAfter(threshold)) return true` 的布尔判断。

> **保留建议**：`NextTriggerCalculator.kt`（L14、L142、L200）解释 `DST_SAFETY_SECONDS`（夏令时进入/回拨 2 小时跳变临界窗口）的注释，以及 `NextTriggerCalculatorTest.kt`（L27、L86、L161、L182、L193）中的测试日期/夏令时背景注释，均承载了非直观的业务上下文，**建议保留**。

---

## 五、后置优化项排级（按后续迭代价值排序）

### L1｜v1.1 优先考虑
- [ ] **可选「音量渐强唤醒（Crescendo）」**：为 `Alarm` 增加渐强时长选项（关闭 / 15s / 30s / 60s），在 `RingService.kt`（L117）起播时平滑递增音量，契合温柔唤醒与时段闹钟定位。
- [ ] **深色液态玻璃主题（夜间/响铃护眼）**：在 `Glass.kt`（L134–L181）补充 `darkColorScheme` 与深色背板，改善当前纯亮白界面在深夜设闹钟与清晨暗室亮屏时的刺眼问题。

### L2｜v1.2 拓展能力与商业化
- [ ] **SAF 导入自定义排班表（`.ics` / JSON）与本地音乐目录随机铃声**：复用现有 SAF 能力扩展轮班/大小周规则导入与文件夹每日随机换铃声，不新增任何高危权限。
- [ ] **零联网双轨买断基础设施（按商业化节奏启动）**：坚守无 `INTERNET` 权限底线——`cn` 渠道采用本地内置公钥验签离线激活码解锁 Pro；`global` 渠道采用同签名独立付费应用 `Pane Pro Key` 本地校验解锁。

### L3｜远期可选
- [ ] **旧机型（Android 8–11）无实时模糊时的视觉降级精修**：API < 31 设备存量占比逐步走低，当前半透明白底已可正常使用，整体投入产出比偏低。

### 暂不建议投入
- **报告提议的「StandBy 充电横屏待机时钟」与「多城滑动轴工作台」**：开发与充电发热/OLED 防烧屏调优成本高，且容易冲散当前「时段闹钟 + 出行独立时区 + 习惯轻提醒」的核心产品主轴。
