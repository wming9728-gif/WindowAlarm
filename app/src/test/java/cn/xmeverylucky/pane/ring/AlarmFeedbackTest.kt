package cn.xmeverylucky.pane.ring

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AlarmFeedbackTest {

    @Test
    fun effectiveCrescendoMs_returnsZeroWhenDisabled() {
        assertEquals(0L, AlarmFeedback.effectiveCrescendoMs(0, 300_000L))
        assertEquals(0L, AlarmFeedback.effectiveCrescendoMs(-10, 300_000L))
    }

    @Test
    fun effectiveCrescendoMs_clampsShortRepeatingRingDuration() {
        assertEquals(14_000L, AlarmFeedback.effectiveCrescendoMs(60, 20_000L))
        assertEquals(21_000L, AlarmFeedback.effectiveCrescendoMs(30, 30_000L))
        assertEquals(10_000L, AlarmFeedback.effectiveCrescendoMs(10, 30_000L))
        assertEquals(60_000L, AlarmFeedback.effectiveCrescendoMs(60, 300_000L))
    }

    @Test
    fun crescendoVolume_rampsSmoothlyFromStartToMax() {
        assertEquals(AlarmFeedback.CRESCENDO_START_VOLUME, AlarmFeedback.crescendoVolume(0L, 30_000L), 0.0001f)
        val mid = AlarmFeedback.crescendoVolume(15_000L, 30_000L)
        assertTrue(mid > AlarmFeedback.CRESCENDO_START_VOLUME && mid < 0.5f)
        assertEquals(1f, AlarmFeedback.crescendoVolume(30_000L, 30_000L), 0.0001f)
        assertEquals(1f, AlarmFeedback.crescendoVolume(45_000L, 30_000L), 0.0001f)
    }
}
