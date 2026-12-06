# Pane 闹钟 UI 重构规格

设计基准为 2026 年 12 月 5 日的概念图，代码基准为 `WindowAlarm` 仓库的 `09d3346`。规格覆盖闹钟首页、新建／编辑闹钟、组件布局编辑三屏。首页已定稿，闹钟编辑采用三联图中间一屏，组件页采用添加前／后的最后一版。锁屏响铃另列现状与回归要求。

**硬约束。保留现有物理按键映射，以及时段闹钟最后一次兜底响铃禁用物理按键、要求滑动关闭的设计。** 第 6 节记录需保护的业务路径和验收用例。

## 1. 设计稿与素材来源

### 原始稿件

| 稿件 | 采用的部分 | 原图 |
| --- | --- | --- |
| 最终首页 | 满宽圆角闹钟卡、居中的响铃摘要、底部五个快捷入口 | 首页定稿 PNG（本地稿件） |
| 统一图标后的三联图 | 中间的闹钟编辑页。首页和组件页以各自的最终单稿为准 | 三联图 PNG（本地稿件） |
| 组件布局编辑 | 左为添加前，右为添加「响铃保障」后。六点手柄和文本空态以这版为准 | 组件页 PNG（本地稿件） |
| 图标对照 | Tabler 的实际轮廓、笔画和功能映射 | 图标对照 PNG（本地稿件） |
| 响铃视觉参考 | 早期三联图的最右屏，大时间、末次提示、底部滑块 | 响铃参考 PNG（本地稿件） |

上述 PNG 是本机聊天的视觉稿。实现使用 Compose 布局、绘制和矢量资源，原图的状态栏、手势条、示例时间和示例闹钟数据只用于评审。

### 可用素材与借鉴来源

| 来源 | 在 Pane 的用法 |
| --- | --- |
| Tabler Icons Outline `3.55.0`，MIT | 从对应版本 SVG 提取路径，转 Android VectorDrawable 或 Compose `ImageVector`。按实际用到的图标引入，随应用附上上游版权和 MIT 许可。 [版本](https://github.com/tabler/tabler-icons/releases/tag/v3.55.0) · [许可证](https://github.com/tabler/tabler-icons/blob/v3.55.0/LICENSE) |
| Outfit，OFL 1.1 | 时间数字用现有 `clockStyle` 与 `outfit.ttf`，中文和普通界面文字沿用 Android 系统字体。 [数字字样实现](../app/src/main/java/cn/xmeverylucky/pane/ui/Glass.kt#L271) · [字体文件](../app/src/main/res/font/outfit.ttf) · [仓库内许可](../app/src/main/assets/licenses/OFL-1.1.txt) · [上游](https://github.com/google/fonts/tree/main/ofl/outfit) |
| AndroidLiquidGlass / Backdrop `1.0.6`，Apache-2.0 | 复用 Pane 的玻璃主题、背景和绘制。给这三屏提供轻量玻璃表面，使用现有版本。 [上游版本](https://github.com/Kyant0/AndroidLiquidGlass/tree/1.0.6) · [项目版本](../gradle/libs.versions.toml#L9) |
| Google Clock、Things 3 | Google Clock 提供卡片信息层级参考，规则在上、时间与开关同排。Things 3 提供编辑页的分组与按需展开参考。应用内使用 Pane 自己的布局与素材。 [Google Clock 实机图](https://9to5google.com/2025/08/22/google-clock-material-3-expressive/) · [Things 3 设计说明](https://culturedcode.com/things/features/) |
| Breezy Weather、Miuix | Breezy Weather 参考收起后回到候选区、从候选区恢复、用专用手柄拖动的流程。Miuix 参考共享底材上用淡色叠层区分每行。 [Breezy Weather 卡片管理](https://github.com/breezy-weather/breezy-weather/blob/v6.2.2/app/src/main/kotlin/org/breezyweather/ui/settings/activities/CardDisplayManageActivity.kt#L115-L191) · [Miuix GlassCard](https://compose-miuix-ui.github.io/miuix/components/glass/glasscard) |
| Calvin-LL/Reorderable `3.1.0`，Apache-2.0 | 组件页排序的依赖候选，支持 `LazyColumn` 和独立手柄。仅在接入构建通过后使用，顺序草稿和保存依旧由 Pane 管理。 [用法](https://github.com/Calvin-LL/Reorderable#lazycolumn) · [发布版本](https://central.sonatype.com/artifact/sh.calvin.reorderable/reorderable/versions) |

### 图标落地表

母版统一为 `24 × 24` viewport、`2` 单位描边、圆端点和圆连接。表中显示尺寸指图标画布，图标独立触区至少 `48 × 48 dp`。列表导航箭头跟随整行触区。 [Android Compose 触控尺寸](https://developer.android.com/develop/ui/compose/accessibility/api-defaults#minimum-touch-target)

| 位置 | Tabler Outline 文件名 | 显示尺寸 |
| --- | --- | --- |
| 首页顶部布局、设置 | `layout-grid.svg`、`settings.svg` | 24 dp |
| 首页底部，从左到右 | `timezone.svg`、`bell-check.svg`、`plus.svg`、`droplet.svg`、`hourglass.svg` | 24 dp；`plus` 带 44 dp 实色圆底 |
| 编辑返回、明细箭头 | `arrow-left.svg`、`chevron-right.svg` | 24 dp、20 dp |
| 组件收起、添加、排序 | `circle-minus.svg`、`circle-plus.svg`、`grip-vertical.svg` | 20 dp、20 dp、20 dp；手柄是两列三行 |

世界时钟使用上游名为 `timezone.svg` 的地球加小时钟图形。应用内资源命名为 `WorldClock`，朗读名为「世界时钟」，入口只用于查看各地时间。 [世界时钟图形](https://github.com/tabler/tabler-icons/blob/v3.55.0/icons/outline/timezone.svg) · [六点手柄](https://github.com/tabler/tabler-icons/blob/v3.55.0/icons/outline/grip-vertical.svg)

## 2. 共用尺寸与材质

以竖屏 `390 dp` 宽为设计基线，同时覆盖 `320 dp` 小屏。宽高、间距、圆角用 `dp`，字级如 `16/22 sp` 表示字号 16、行高 22。除第 6 节标明的现有响铃尺寸，其余数值是从概念图比例整理出的**实现目标值**，供实机首轮校准。状态栏、刘海、横向边缘和手势区使用 `WindowInsets`，尺寸表从可用区计算。 [Compose Window Insets](https://developer.android.com/develop/ui/compose/system/insets-ui)

| 共用项目 | 数值或规则 |
| --- | --- |
| 闹钟编辑、布局编辑左右内容边距 | 16 dp，390 dp 屏的内容宽度 358 dp。首页的闹钟卡独立使用满宽 |
| 顶栏 | 两个编辑页最小高 56 dp，标题居中，左右操作预留等宽 72 dp，按钮最小触区 48 dp |
| 字体 | 编辑顶栏 `20/26 sp` 600，一级表单文字 `16/22 sp`，分组标题 `14/20 sp` 500，辅助 `13/18 sp`。数字采用 Outfit，等宽数字特性继续沿用现有 `clockStyle` |
| 表面层级 | 页面共用一层冷雾背景。首页卡和布局行以叠色区分，浅边仅一圈，投影 elevation 0 dp。编辑页的短分隔线用 `Glass.Divider` |
| 参考配色 | 现有浅色底 `#F6F8FC → #E8EEF5`，墨色 `#18181B`、次级 `#52525B`，深色底 `#0A0F1A → #131C2E`，墨色 `#F3F6FC`、次级 `#A2ACC0`。保留系统／浅色／深色主题切换 |
| 本次浅色实现起点 | 开启卡 `#DFE7F6`、关闭卡 `#E8E9EE`、组件行 `#E5EAF5` 为参考合成色。普通图标和主圆底 `#30343B`，关闭卡的时间与状态文字从 `#52525B` 起校准。深色以现有调色板为基准，开启表面可用 `#1B253A`，关闭表面可用 `#16202F`，关键文字仍可读 |
| 动效 | 普通按压约 120 ms，用淡色或透明度反馈。组件换位约 180 ms，直接跟手，拖起时只微调亮度。系统关闭动画时即时切换 |

`GlassCard` 当前默认有 `6 dp` 模糊、透镜、白边、高光与 `20 dp` 阴影。首页卡和组件行建议在 `Glass.kt` 内加专用轻量表面或让调用点选用轻量样式，保留现有默认参数。共享背板用 `glassBackground`，行面使用淡色叠层，边线至多 `0.5 dp`。首页开关的石墨色通过首页专用样式落地，现有 `GlassSwitch` 的全局绿轨留作其他页面的默认值。 [现有玻璃组件](../app/src/main/java/cn/xmeverylucky/pane/ui/Glass.kt#L519) · [开关](../app/src/main/java/cn/xmeverylucky/pane/ui/Glass.kt#L700)

## 3. 闹钟首页

打开首页直接看到下一次实际响铃和各闹钟的开关。顶部横向对称，列表卡从左到右填满可用宽度，底部只有居中的新建按钮具有实色底。顶部去掉 App 标题，闹钟名称仍是卡片内的辅助字段。

### 布局参数

| 区域 | 目标尺寸与排法 |
| --- | --- |
| 顶栏 | `72 dp` 最小高，左右按钮同规格。默认两侧 inset `32 dp`，宽度 `<360 dp` 时收至 `16 dp`。中心文本按整个可用宽度真居中，左右各预留 inset、48 dp 按钮和 8 dp 连续安全区 |
| 下一次响铃 | 居中两行，无边框或胶囊背景。首行 `12/17 sp`，第二行 `16/22 sp`，时间用 600 字重，行间 `2 dp`。顶栏到首张卡的间隔 `16 dp` |
| 闹钟卡 | 外侧左右 `0 dp`，宽等于可用区。默认最小高 `96 dp`，四角独立圆角 `20 dp`，约为基准高度的五分之一。卡间 `4 dp`。每卡独立着色，保留清晰的上下直边 |
| 卡片内排版 | 左右内边距默认 `32 dp`，宽度 `<360 dp` 时 `20 dp`。上下 `14 dp`。第一行「名称 · 重复规则／已关闭」用 `14/20 sp`。间隔 `4 dp`，第二行时间／完整时段用 `30/36 sp` 600，开关和时间行垂直居中，时间区与开关至少相隔 `12 dp` |
| 开关 | 可见轨道 `52 × 28 dp`，白色圆钮 `20 dp`，实际触区至少 `52 × 48 dp`。浅色开轨 `#4B4E55`，关轨 `#D4D7E0`。状态同时由钮的位置及「已关闭」文字表达 |
| 底部快捷区 | 可用宽度等分 5 列，两侧 `24 dp`。按钮槽 `56 dp` 高，区块含上下留白共 `72 dp`，手势／三键导航区另计。中间 `44 dp` 实色圆，其他图标为透明底。正文尾部补齐实际底栏高度和系统底部 inset，确保最后一张卡与撤销提示可见 |
| 选装「响铃保障」 | 在首页内容位置占满宽，最小高 `56 dp`，独立 `16 dp` 圆角，左右内边距与闹钟卡对齐。标题 `14/20 sp`，权限状态 `13/18 sp`。权限状态按现有快照更新，点击进现有保障页 |

标准例子为「起床 · 周一至周五」上行、`07:00–07:30` 下行，关闭的单点例子为「周末补觉 · 已关闭」上行、`08:30` 下行。屏宽或字体不足时，优先保证完整时间和开关可见，允许名称、摘要换行和卡片增高，时段可在连接符处折行。真实闹钟状态沿用前后缀、跨日、跳过和贪睡的格式化语义。

### 入口、状态与交互

- 顶部左侧进入「编辑布局」，右侧进入现有设置。隐藏「下一次响铃」时中间留空，左右按钮保持原位。启用的闹钟没有下一次触发时显示「暂无待响闹钟」。用实际下一次触发结果驱动摘要，包含有效贪睡，随时间、系统时区与数据重新计算。
- 底部固定顺序为**世界时钟、响铃测试、新建闹钟、习惯打卡、倒计时**。铃铛先进入已有锁屏测试页，由用户确认启动。世界时钟仅显示各地时间。全局闹钟时区切换集中在「设置 → 时区」，首页的出差卡和切回按钮从可见层移出，组件库也只包含第 5 节的三项。
- 点击卡片进入编辑，点开关仅切换启用。现有长按／更多菜单继续提供跳过、取消贪睡、清除跳过和删除等适用动作。保留首页现有 5 秒删除撤销，菜单还需有可被 TalkBack 找到的入口或等效操作。
- 闹钟列表可显示但暂无闹钟时，显示紧凑空态，并沿用现有快速模板入口。列表被收起时，首页底部仍有新建入口，用户可由布局页恢复列表。切换到编辑、设置或测试页再返回后，用闹钟 ID 恢复接近原来的滚动位置。
- 常驻权限卡由用户选择是否添加。现有设置、响铃保障页、响铃测试页继续提供权限排查和修复入口。正在解决的权限问题用具体影响和行动文案呈现，沿用现有权限请求流程。

### 代码改造位置

| 现有入口 | 修改内容 |
| --- | --- |
| [AlarmListScreen.kt](../app/src/main/java/cn/xmeverylucky/pane/ui/AlarmListScreen.kt#L109) | `AlarmListScreen` 接入已保存的组件配置，拆分固定顶栏、可排序首页内容、固定底栏。把之前作用于整列的 20 dp 横向 padding 下移到实际需要的区域，闹钟卡使用 `fillMaxWidth()` 和 4 dp 纵缝 |
| [列表顶栏和摘要](../app/src/main/java/cn/xmeverylucky/pane/ui/AlarmListScreen.kt#L373) | `ListHeader` 加四宫格和居中状态，`NextAlarmCard` 精简为两行摘要，保留上游下一次触发计算。移除 `AwayCard` 的首页展示和 `onSwitchBack` 首页连线 |
| [AlarmCard](../app/src/main/java/cn/xmeverylucky/pane/ui/AlarmListScreen.kt#L799) · [AlarmTextFormatter.kt](../app/src/main/java/cn/xmeverylucky/pane/format/AlarmTextFormatter.kt#L75) | 调整名称和规则的顺序、将整个时段做成主数字。格式化层只在新展示确有需要时增加文案组合，保留现有时间规则、闹钟 ID、开关和菜单行为 |
| [响铃保障提示](../app/src/main/java/cn/xmeverylucky/pane/ui/AlarmListScreen.kt#L551) · [路由绑定](../app/src/main/java/cn/xmeverylucky/pane/ui/PaneAppRoot.kt#L318) | 把 `CompactReliabilityStrip` 的状态来源接进可选组件。监听现有权限快照。底栏复用 `LockScreenTest`、`CreateAlarm`、`Habit` 路由，布局入口接第 5 节新路由 |
| [设置页时区入口](../app/src/main/java/cn/xmeverylucky/pane/ui/SettingsScreen.kt#L177) · [权限快照](../app/src/main/java/cn/xmeverylucky/pane/ui/permission/PermissionCoordinator.kt#L35) | 时区切换继续走设置页现有入口，保障状态仍由共享权限快照驱动 |
| [现有路由定义](../app/src/main/java/cn/xmeverylucky/pane/ui/navigation/PaneBackStack.kt#L14) | 当前没有世界时钟或通用倒计时页面。这两个是新目的地，三屏规格定义其入口、图形和语义。功能实现另列任务，已有响铃测试的十秒倒计时保留原用途 |

## 4. 新建／编辑闹钟

同一屏支持两种入口。居中显示「新建闹钟」或「编辑闹钟」，左侧返回，右侧只有一个「保存」。首屏顺序为**名称 → 模式 → 时间 → 响铃间隔（适用时）→ 重复 → 下次响铃 → 更多设置**。数值可直接扫读，修改时再展开相应字段。

### 布局参数

| 区域 | 目标尺寸与排法 |
| --- | --- |
| 表单起点 | 固定顶栏下 `12 dp` 开始，左右各 `16 dp`。内容可滚动，末尾留 `24 dp` 加导航安全区，键盘弹出后能滚到当前输入项 |
| 名称、模式、间隔、重复行 | 每行最小高 `52 dp`，可见分隔线 `0.5 dp`，不超出表单内容边界。左标签 `16/22 sp`，右值 `15/22 sp`，两列最小 `12 dp` 间距，20 dp 箭头，与值隔 `6 dp`。值放不下可换行 |
| 时间区 | 最小高 `76 dp`，上下内边距 `12 dp`。定点为一个满宽时间区，时段模式分为两等列，列间 `16 dp`。标题 `13/18 sp`、数字 `30/36 sp`，标签和数字间 `2 dp`。跨日用现有「次日」提示展示 |
| 下次响铃／更多设置 | 与前一组间隔 `16 dp`。下次响铃行最小高 `52 dp`，值右对齐。更多设置行最小高 `52 dp`，整行可点，展开内容距入口 `8 dp`，相邻组 `12 dp` |
| 星期和例外日期 | 重复选项展开后用两行星期按钮，默认 4＋3，触区至少 `48 × 48 dp`，横纵间隔 `8 dp`。跳过／额外响铃日期按现有资格显示，长文案和多个日期自然换行 |
| 错误和危险操作 | 校验提示紧贴相关字段，`13/18 sp`，距字段 `6 dp`。已有闹钟的「删除闹钟」放在高级区末尾，独立触区至少 48 dp，距上组 `16 dp` |

### 模式、状态与数据

- **定点**只有一个时间。**时段重复**显示开始、结束和间隔。**时段随机**显示开始、结束与现有随机规则说明。下次响铃使用既有预览计算。随机点按闹钟 ID 与日期生成，新建草稿尚未取得正式 ID 时，使用「预计」或展示时段，保存后首页再显示已调度结果。 [随机点计算](../app/src/main/java/cn/xmeverylucky/pane/domain/NextTriggerCalculator.kt#L214)
- 重复行展开后支持现有工作日、节假日（按版本能力）、自选星期、一次性日期和跳过／额外日期。更多设置保留音色或铃声、试播、导入、振动、贪睡、习惯类型及完整响铃／轻提醒。已有的单闹钟固定时区字段可保留在高级区，它只编辑当前闹钟；全局时区的切换入口放在设置。
- 修改仅更新当前闹钟草稿，点顶部「保存」才走现有协调器。禁用中的闹钟若显示按启用推算的预览，保留「启用后」提示。无有效响铃点时维持现有校验，留在页内并显示对应提示。保存一击只提交一次。返回和弹层关闭复用现有入口，弹层优先返回字段，恢复原滚动位置。删除仍走现有业务回调，重构只调整入口位置。

### 代码改造位置

| 现有入口 | 修改内容 |
| --- | --- |
| [AlarmEditScreen.kt](../app/src/main/java/cn/xmeverylucky/pane/ui/AlarmEditScreen.kt#L135) · [EditTopBar](../app/src/main/java/cn/xmeverylucky/pane/ui/AlarmEditScreen.kt#L365) | 重排表单，保留顶部唯一保存，页内底部移除重复保存。继续使用 `trySave`、时间与日期弹层、铃声选择和导入回调 |
| [TimingCard](../app/src/main/java/cn/xmeverylucky/pane/ui/AlarmEditScreen.kt#L390) · [RepeatCard](../app/src/main/java/cn/xmeverylucky/pane/ui/AlarmEditScreen.kt#L604) | 名称、模式、间隔与重复拆为摘要行／展开区，时间区改等宽。继续用 `AlarmMode`、`ScheduleMode` 和现有日期状态 |
| [SettingsCard](../app/src/main/java/cn/xmeverylucky/pane/ui/AlarmEditScreen.kt#L769) · [下次响铃预览](../app/src/main/java/cn/xmeverylucky/pane/ui/AlarmEditScreen.kt#L1076) | 低频项收进「更多设置」。首个预览提升为「下次响铃」摘要，原有多条预览可按需展开。共用 `NextTriggerCalculator` 的窗内校验与预览，避免模板数据硬编码 |
| [PaneAppRoot 的新建／编辑路由](../app/src/main/java/cn/xmeverylucky/pane/ui/PaneAppRoot.kt#L228) | 继续由根路由绑定 `AlarmCoordinator.saveAlarm`、删除和返回。闹钟数据模型、铃声文件生命周期和调度入口继续由原模块负责 |

## 5. 组件布局编辑

首页左上角四宫格 → 「编辑布局」。固定顶栏为取消、居中标题、完成。主体只有「首页顶部」「首页内容」「组件库」三组，行颜色浅于普通卡片。底部显示 Android 系统导航区。

### 布局参数

| 区域 | 目标尺寸与排法 |
| --- | --- |
| 首组与分组 | 顶栏下 `16 dp` 开始。组标题左右相对行再缩进 `8 dp`，`14/20 sp`。标题到首行 `8 dp`，两组间 `20 dp` |
| 组件行 | 页面左右各 `12 dp`，390 dp 宽的行宽 `366 dp`。单行最小高 `52 dp`、双行库项 `62 dp`，圆角 `16 dp`。同组行间 `2 dp`，默认文字内边距 `12 dp`，图标与正文 `8 dp` |
| 行内文字和操作 | 组件名 `16/22 sp`，次级状态 `14/20 sp`，组件描述 `13/18 sp`。减号在左，排序手柄在右，库项加号在右。可点击与拖动区域各至少 `48 × 48 dp`，组件名、状态和手柄各占独立空间 |
| 空态 | 组内无组件时用普通次级文本，区域最小高 `48 dp`，`14/20 sp`。组件库为空时居中显示「暂无可添加的组件」 |

### 组件归属、草稿与持久化

| 组件 | 默认状态 | 编辑行为 |
| --- | --- | --- |
| 下一次响铃 | 显示 | 永远属于「首页顶部」槽位，可收起并恢复，无拖动手柄。已显示时右侧可显示紧凑时间摘要 |
| 闹钟列表 | 显示 | 属于「首页内容」。可收起并恢复。收起只隐藏显示，所有已启用闹钟照常调度和响铃 |
| 响铃保障 | 在组件库 | 加入后放到「首页内容」末尾。显示权限状态，入口进入保障页。首页底部的响铃测试是独立入口 |

- 进入时复制已保存布局到草稿。减号把组件移回组件库，加号把组件放回所属区域。库由可用组件集合减去当前草稿中的显示项推导，避免双份名单和重复项。
- 「首页内容」至少有两项时才显示六点手柄，拖动只能改变这一组的顺序。拖动时用稳定 ID 交换草稿项，手柄保留 TalkBack 的「上移／下移」等效操作，顶部和组件库永不参与位次比较。 [Reorderable 无障碍示例](https://github.com/Calvin-LL/Reorderable#accessibility)
- 「完成」一次保存顶部可见性与有序内容，返回首页。保存失败留在当前页，保留草稿并允许重试。「取消」与系统返回丢弃草稿。旋转时可恢复当前编辑草稿，正式布局只认已经提交的值。
- 本地存储区分「从未保存」与「主动清空」。老用户首次打开使用默认布局，已保存的空内容允许恢复为真正空内容。读取时清理未知或重复 ID，已知项保持用户顺序。布局保存不触发闹钟保存、启停或权限修改。

### 代码改造位置

| 位置 | 修改内容 |
| --- | --- |
| 新增 `ui/HomeLayoutEditorScreen.kt` | 放置顶栏、分组、组件行、编辑草稿与无障碍操作。排序与行控件保持独立 |
| [PaneBackStack.kt](../app/src/main/java/cn/xmeverylucky/pane/ui/navigation/PaneBackStack.kt#L14) · [PaneAppRoot.kt](../app/src/main/java/cn/xmeverylucky/pane/ui/PaneAppRoot.kt#L66) | 增加布局编辑路由及 Saver 的编解码。根层持有已提交布局和保存回调，首页和编辑页共享同一份已提交值。返回首页保留滚动锚点 |
| [AppSettings.kt](../app/src/main/java/cn/xmeverylucky/pane/data/AppSettings.kt#L15) | 沿用当前本地设置机制，新增一个独立的布局配置值。模型最小只需顶部是否显示和内容 ID 顺序。`AlarmStore` 仍只保存闹钟 |
| [Glass.kt](../app/src/main/java/cn/xmeverylucky/pane/ui/Glass.kt#L519) · [版本目录](../gradle/libs.versions.toml) | 加轻量表面与新的矢量图标。仅在采用 Reorderable 时在版本目录和 `app/build.gradle.kts` 增加相应依赖，兼容性以 `cn` 和 `global` 实际构建为准 |
| [共用字符串](../app/src/main/res/values/strings.xml) · [国内版](../app/src/cn/res/values/strings.xml) · [国际版](../app/src/global/res/values/strings.xml) | 三屏新增的标签、状态、图标朗读名、错误反馈与排序动作使用 `stringResource`。按现有地区资源结构补齐中英文，示例值从闹钟数据生成 |

## 6. 响铃页现状与保护边界

视觉基线是大号时间、明确的末次提示、底部单一滑动主操作。以下均为现有代码尺寸，可用来核对这次三屏共用主题调整是否影响响铃页。

| 区域 | 现有实现 |
| --- | --- |
| 内容区域 | 左右 `24 dp`、上下 `32 dp`，另计系统安全区。时钟 `84 sp`，时区文字 `13 sp`，名称 `20 sp`，时段说明 `14 sp` |
| 时钟表面、末次提示 | 时钟卡圆角 `32 dp`，内边距水平 `24 dp`、垂直 `32 dp`，内部 `10 dp` 间距。末次提示圆角 `20 dp`，内边距 `16 × 12 dp`，提示 `13.5/19 sp` |
| 滑动关闭 | 满内容宽、高 `58 dp`，圆滑块 `50 dp`，内缩 `4 dp`。保留拖动到 `96%` 即完成、松手达到 `78%` 即完成、其余 `220 ms` 回弹的现有行为。 [响铃排版](../app/src/main/java/cn/xmeverylucky/pane/ring/RingActivity.kt#L311) · [滑块实现](../app/src/main/java/cn/xmeverylucky/pane/ring/RingActivity.kt#L500) |

| 响铃场景 | 保留的实体输入结果 |
| --- | --- |
| 普通定点／时段随机一次 | 音量 `+`、音量 `−` 和符合现有前台熄屏条件的电源键，沿用当前贪睡处理 |
| 响铃测试、习惯打卡全屏响铃、普通时段非末次 | 同样的实体输入关闭本次响铃，沿用当前映射 |
| 普通时段闹钟最后一次兜底响铃 | 音量键被消费并提示滑动，保持当前铃声和音量。电源键可令系统熄屏，熄屏事件不会停铃或贪睡。末次操作保持滑动关闭，保留服务侧对普通停止和提前结束时段的拦截 |

**重构时保护以下代码和动作语义。** 音量键在 `RingActivity.onKeyDown/onKeyUp`，实体映射在 `resolveHardwareKeyAction`。电源键处理在 `RingService.registerScreenOffReceiver`，由现有全屏前台条件和熄屏守卫控制。末次识别由 `NextTriggerCalculator.evaluateRingBehavior` 提供，`RingService` 继续验证停止、贪睡、结束时段和通知动作。保留现有按键反馈、动作参数和滑动阈值。首页与组件页的开关只影响页面或闹钟原有启用操作。 [音量键与映射](../app/src/main/java/cn/xmeverylucky/pane/ring/RingActivity.kt#L167) · [电源键熄屏路径](../app/src/main/java/cn/xmeverylucky/pane/ring/RingService.kt#L291) · [服务侧保护](../app/src/main/java/cn/xmeverylucky/pane/ring/RingService.kt#L113) · [末次判定](../app/src/main/java/cn/xmeverylucky/pane/domain/NextTriggerCalculator.kt#L122)

## 7. 实施次序与验收

1. **先做共用样式和首页。** 接入专用玻璃表面、Tabler 矢量、满宽卡、固定顶栏和五个入口。从长列表打开一条既有闹钟，系统返回后恢复原锚点。切换开关、删除撤销、跨日、贪睡状态都走旧数据链。用 `320 dp`／大字体实拍做回归。 改版前窄屏实拍（本地稿件）
2. **重排闹钟表单。** 用同一条闹钟检查定点、随机和时段重复。覆盖工作日、一次性日期、跨日与无有效响铃点。核对顶部保存仅提交一次，返回、铃声选择、贪睡和权限链路正常。
3. **接入布局编辑和持久化。** 从默认状态添加响铃保障、拖换顺序、收起列表、取消一次，再完成一次。杀进程重开后配置能恢复，已收起的闹钟仍按排程响铃。TalkBack 可读出局部状态和添加、收起、上移、下移各动作。
4. **构建两个版本并做锁屏回归。** 项目根目录运行 `./gradlew.bat :app:assembleCnDebug :app:assembleGlobalDebug :app:testCnDebugUnitTest :app:testGlobalDebugUnitTest`。应用两个版本分别检查深浅色、320/390 dp、系统放大字体、手势与三键导航。先用现有测试确认普通闹钟、习惯和末次规则，再在真实 Android 设备按音量 `+`、`−` 和电源键，完成短拖回弹、完整拖动关闭的验证。 [实体按键测试](../app/src/test/java/cn/xmeverylucky/pane/ring/RingHardwareKeyTest.kt#L15) · [时段末次与习惯豁免测试](../app/src/test/java/cn/xmeverylucky/pane/domain/NextTriggerCalculatorTest.kt#L423)

世界时钟和通用倒计时属于新功能入口，进入正式版本需各自有可用目的地。此稿已对照现有源码与概念图，dp、sp、叠色及动效值待首次实机实现校准。
