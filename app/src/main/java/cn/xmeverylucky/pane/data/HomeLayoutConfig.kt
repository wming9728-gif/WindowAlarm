package cn.xmeverylucky.pane.data

import cn.xmeverylucky.pane.region.RegionConfig

/**
 * 首页内容区可配置组件标识。
 * 「下一次响铃」固定归属首页顶部槽位，由 [HomeLayoutConfig.showNextAlarm] 控制，不参与内容区排序。
 */
enum class HomeContentWidget(
    val storageId: String,
    val requiresHolidaySchedule: Boolean = false,
) {
    ALARM_LIST("alarm_list"),
    RELIABILITY("reliability"),
    QUICK_NAP("quick_nap"),
    SLEEP_DURATION("sleep_duration"),
    TOMORROW_HOLIDAY("tomorrow_holiday", requiresHolidaySchedule = true),
    TRAVEL_TIMEZONE("travel_timezone"),
    ;

    fun isSupported(supportsHolidaySchedule: Boolean = RegionConfig.supportsHolidaySchedule): Boolean =
        !requiresHolidaySchedule || supportsHolidaySchedule

    companion object {
        fun availableEntries(
            supportsHolidaySchedule: Boolean = RegionConfig.supportsHolidaySchedule,
        ): List<HomeContentWidget> = entries.filter { it.isSupported(supportsHolidaySchedule) }

        fun fromStorageId(raw: String): HomeContentWidget? =
            entries.firstOrNull { it.storageId == raw }
    }
}

/**
 * 首页组件布局配置。
 * 默认展示顶部「下一次响铃」与内容区「闹钟列表」，其余扩展组件默认位于组件库。
 */
data class HomeLayoutConfig(
    val showNextAlarm: Boolean = true,
    val contentWidgets: List<HomeContentWidget> = listOf(HomeContentWidget.ALARM_LIST),
) {
    /**
     * 当前未展示在首页、位于组件库中的可添加项（由全集推导，避免双份名单不同步）。
     */
    val libraryHasNextAlarm: Boolean get() = !showNextAlarm

    val libraryContentWidgets: List<HomeContentWidget>
        get() = availableLibraryContentWidgets(RegionConfig.supportsHolidaySchedule)

    val isLibraryEmpty: Boolean
        get() = isLibraryEmptyFor(RegionConfig.supportsHolidaySchedule)

    fun availableLibraryContentWidgets(
        supportsHolidaySchedule: Boolean = RegionConfig.supportsHolidaySchedule,
    ): List<HomeContentWidget> =
        HomeContentWidget.availableEntries(supportsHolidaySchedule).filterNot { it in contentWidgets }

    fun isLibraryEmptyFor(
        supportsHolidaySchedule: Boolean = RegionConfig.supportsHolidaySchedule,
    ): Boolean = !libraryHasNextAlarm && availableLibraryContentWidgets(supportsHolidaySchedule).isEmpty()

    fun visibleContentWidgets(
        supportsHolidaySchedule: Boolean = RegionConfig.supportsHolidaySchedule,
    ): List<HomeContentWidget> = contentWidgets.filter { it.isSupported(supportsHolidaySchedule) }

    fun hideNextAlarm(): HomeLayoutConfig = copy(showNextAlarm = false)

    fun showNextAlarm(): HomeLayoutConfig = copy(showNextAlarm = true)

    fun removeContentWidget(widget: HomeContentWidget): HomeLayoutConfig =
        copy(contentWidgets = contentWidgets.filterNot { it == widget })

    fun addContentWidget(widget: HomeContentWidget): HomeLayoutConfig =
        if (widget in contentWidgets) this else copy(contentWidgets = contentWidgets + widget)

    fun moveContentWidget(fromIndex: Int, toIndex: Int): HomeLayoutConfig {
        if (fromIndex == toIndex) return this
        if (fromIndex !in contentWidgets.indices || toIndex !in contentWidgets.indices) return this
        val mutable = contentWidgets.toMutableList()
        val item = mutable.removeAt(fromIndex)
        mutable.add(toIndex, item)
        return copy(contentWidgets = mutable)
    }

    companion object {
        val DEFAULT = HomeLayoutConfig()

        fun encodeContentWidgets(widgets: List<HomeContentWidget>): String =
            widgets.distinct().joinToString(",") { it.storageId }

        fun decodeContentWidgets(raw: String?): List<HomeContentWidget> {
            if (raw.isNullOrBlank()) return emptyList()
            return raw.split(',')
                .map { it.trim() }
                .mapNotNull(HomeContentWidget::fromStorageId)
                .distinct()
        }
    }
}
