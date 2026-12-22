package cn.xmeverylucky.pane.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class AppSettingsZoneMismatchTest {

    private val now = Instant.parse("2026-10-07T07:00:00Z")
    private val shanghai = ZoneId.of("Asia/Shanghai")
    private val tokyo = ZoneId.of("Asia/Tokyo")
    private val singapore = ZoneId.of("Asia/Singapore")
    private val london = ZoneId.of("Europe/London")

    @Test
    fun detectSystemZoneMismatch_triggersOnlyWhenOffsetDiffersAndNotAway() {
        val homeState = AppSettings.ZoneState(home = shanghai.id, current = null, recents = listOf(shanghai.id))

        val mismatch = AppSettings.detectSystemZoneMismatch(
            zoneState = homeState,
            activeZone = shanghai,
            dismissedSystemZoneId = null,
            now = now,
            systemZone = tokyo,
        )
        assertNotNull(mismatch)
        assertEquals(tokyo, mismatch!!.systemZone)
        assertEquals(3600, mismatch.offsetDiffSeconds)

        // 同 UTC 偏移（上海 +8 vs 新加坡 +8）不打扰用户
        assertNull(
            AppSettings.detectSystemZoneMismatch(
                zoneState = homeState,
                activeZone = shanghai,
                dismissedSystemZoneId = null,
                now = now,
                systemZone = singapore,
            ),
        )

        // 用户已主动开启临时差旅时区时，不再重复弹出偏移提示
        val awayState = homeState.copy(current = london.id)
        assertNull(
            AppSettings.detectSystemZoneMismatch(
                zoneState = awayState,
                activeZone = london,
                dismissedSystemZoneId = null,
                now = now,
                systemZone = tokyo,
            ),
        )
    }

    @Test
    fun detectSystemZoneMismatch_respectsDismissedZoneAndResumesOnNewZone() {
        val homeState = AppSettings.ZoneState(home = shanghai.id, current = null, recents = listOf(shanghai.id))

        assertNull(
            AppSettings.detectSystemZoneMismatch(
                zoneState = homeState,
                activeZone = shanghai,
                dismissedSystemZoneId = tokyo.id,
                now = now,
                systemZone = tokyo,
            ),
        )

        val resumed = AppSettings.detectSystemZoneMismatch(
            zoneState = homeState,
            activeZone = shanghai,
            dismissedSystemZoneId = tokyo.id,
            now = now,
            systemZone = london,
        )
        assertNotNull(resumed)
        assertEquals(london, resumed!!.systemZone)
    }
}
