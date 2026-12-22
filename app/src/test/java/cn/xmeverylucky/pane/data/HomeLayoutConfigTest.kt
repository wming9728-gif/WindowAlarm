package cn.xmeverylucky.pane.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeLayoutConfigTest {

    @Test
    fun defaultConfig_hasTopNextAlarmAndContentAlarmListOnly() {
        val config = HomeLayoutConfig.DEFAULT
        assertTrue(config.showNextAlarm)
        assertEquals(listOf(HomeContentWidget.ALARM_LIST), config.contentWidgets)
        assertFalse(config.libraryHasNextAlarm)
        assertEquals(
            listOf(
                HomeContentWidget.RELIABILITY,
                HomeContentWidget.QUICK_NAP,
                HomeContentWidget.SLEEP_DURATION,
                HomeContentWidget.TOMORROW_HOLIDAY,
                HomeContentWidget.TRAVEL_TIMEZONE,
            ),
            config.availableLibraryContentWidgets(supportsHolidaySchedule = true),
        )
        assertEquals(
            listOf(
                HomeContentWidget.RELIABILITY,
                HomeContentWidget.QUICK_NAP,
                HomeContentWidget.SLEEP_DURATION,
                HomeContentWidget.TRAVEL_TIMEZONE,
            ),
            config.availableLibraryContentWidgets(supportsHolidaySchedule = false),
        )
        assertFalse(config.isLibraryEmptyFor(supportsHolidaySchedule = true))
        assertFalse(config.isLibraryEmptyFor(supportsHolidaySchedule = false))
    }

    @Test
    fun addMoveAndHide_updateDraftAndLibraryConsistently() {
        var added = HomeLayoutConfig.DEFAULT
            .addContentWidget(HomeContentWidget.RELIABILITY)
            .addContentWidget(HomeContentWidget.QUICK_NAP)
            .addContentWidget(HomeContentWidget.SLEEP_DURATION)
            .addContentWidget(HomeContentWidget.TRAVEL_TIMEZONE)
        assertTrue(added.isLibraryEmptyFor(supportsHolidaySchedule = false))
        assertFalse(added.isLibraryEmptyFor(supportsHolidaySchedule = true))

        added = added.addContentWidget(HomeContentWidget.TOMORROW_HOLIDAY)
        assertTrue(added.isLibraryEmptyFor(supportsHolidaySchedule = true))

        assertEquals(added.contentWidgets, added.addContentWidget(HomeContentWidget.QUICK_NAP).contentWidgets)

        val reordered = HomeLayoutConfig.DEFAULT
            .addContentWidget(HomeContentWidget.QUICK_NAP)
            .moveContentWidget(0, 1)
        assertEquals(listOf(HomeContentWidget.QUICK_NAP, HomeContentWidget.ALARM_LIST), reordered.contentWidgets)

        // global 渠道过滤掉仅大陆支持的明日节假日组件
        assertFalse(HomeContentWidget.TOMORROW_HOLIDAY in added.visibleContentWidgets(supportsHolidaySchedule = false))
        assertTrue(HomeContentWidget.TOMORROW_HOLIDAY in added.visibleContentWidgets(supportsHolidaySchedule = true))

        val empty = reordered
            .hideNextAlarm()
            .removeContentWidget(HomeContentWidget.ALARM_LIST)
            .removeContentWidget(HomeContentWidget.QUICK_NAP)
        assertFalse(empty.showNextAlarm)
        assertTrue(empty.contentWidgets.isEmpty())
        assertTrue(empty.libraryHasNextAlarm)
        assertEquals(
            HomeContentWidget.availableEntries(supportsHolidaySchedule = true),
            empty.availableLibraryContentWidgets(supportsHolidaySchedule = true),
        )
    }

    @Test
    fun encodeAndDecode_deduplicateAndDropUnknownIds() {
        val raw = "quick_nap, reliability, unknown_widget, alarm_list, sleep_duration, tomorrow_holiday, travel_timezone, quick_nap, "
        val decoded = HomeLayoutConfig.decodeContentWidgets(raw)
        assertEquals(
            listOf(
                HomeContentWidget.QUICK_NAP,
                HomeContentWidget.RELIABILITY,
                HomeContentWidget.ALARM_LIST,
                HomeContentWidget.SLEEP_DURATION,
                HomeContentWidget.TOMORROW_HOLIDAY,
                HomeContentWidget.TRAVEL_TIMEZONE,
            ),
            decoded,
        )
        assertEquals(
            "quick_nap,reliability,alarm_list,sleep_duration,tomorrow_holiday,travel_timezone",
            HomeLayoutConfig.encodeContentWidgets(decoded),
        )

        assertTrue(HomeLayoutConfig.decodeContentWidgets("").isEmpty())
        assertTrue(HomeLayoutConfig.decodeContentWidgets(null).isEmpty())
    }
}
