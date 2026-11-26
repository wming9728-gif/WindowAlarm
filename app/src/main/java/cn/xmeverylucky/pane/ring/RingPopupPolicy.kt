package cn.xmeverylucky.pane.ring

enum class TestRingOutcome {
    PASSED_LOCKED,
    PASSED_UNLOCKED,
    DELAYED,
    FAILED_LOCKED,
}

data class TestRingResult(
    val outcome: TestRingOutcome,
    val delayMs: Long = 0L,
)

data class PopupWatchState(
    val alarmId: Long,
    val isTest: Boolean,
    val startedLockedOrOff: Boolean,
    val triggerDelayMs: Long = 0L,
    val detected: Boolean = false,
    val timedOut: Boolean = false,
)

data class PopupDecision(
    val nextState: PopupWatchState,
    val lockScreenPopupFailed: Boolean? = null,
    val testResult: TestRingResult? = null,
)

object RingPopupPolicy {

    const val MAX_ACCEPTABLE_DELAY_MS = 2_000L

    fun onActivityShown(state: PopupWatchState, shownAlarmId: Long): PopupDecision {
        if (state.alarmId != shownAlarmId || state.timedOut || state.detected) {
            return PopupDecision(state)
        }
        return successDecision(state)
    }

    fun onCheckTimeout(state: PopupWatchState, activityShownNow: Boolean): PopupDecision {
        if (state.detected || state.timedOut) {
            return PopupDecision(state)
        }
        if (activityShownNow) {
            return successDecision(state)
        }
        if (state.startedLockedOrOff) {
            return PopupDecision(
                nextState = state.copy(timedOut = true),
                lockScreenPopupFailed = true,
                testResult = if (state.isTest) TestRingResult(TestRingOutcome.FAILED_LOCKED, state.triggerDelayMs) else null,
            )
        }
        return PopupDecision(nextState = state.copy(timedOut = true))
    }

    private fun successDecision(state: PopupWatchState): PopupDecision {
        val nextState = state.copy(detected = true)
        if (!state.isTest) {
            return PopupDecision(nextState = nextState, lockScreenPopupFailed = false, testResult = null)
        }
        if (state.triggerDelayMs > MAX_ACCEPTABLE_DELAY_MS) {
            return PopupDecision(
                nextState = nextState,
                // 若延迟超 2 秒且触发时已亮屏，可能是手动亮屏才唤醒，不误清旧锁屏告警
                lockScreenPopupFailed = if (state.startedLockedOrOff) false else null,
                testResult = TestRingResult(TestRingOutcome.DELAYED, state.triggerDelayMs),
            )
        }
        val outcome = if (state.startedLockedOrOff) TestRingOutcome.PASSED_LOCKED else TestRingOutcome.PASSED_UNLOCKED
        return PopupDecision(
            nextState = nextState,
            lockScreenPopupFailed = false,
            testResult = TestRingResult(outcome, state.triggerDelayMs),
        )
    }
}
