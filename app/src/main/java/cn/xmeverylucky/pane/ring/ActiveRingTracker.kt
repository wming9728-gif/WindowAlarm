package cn.xmeverylucky.pane.ring

/**
 * 追踪全屏响铃服务的活跃与启动交接态（含 startForegroundService 到 onStartCommand 之间的异步窗口）。
 * 用于防止单次闹钟在响铃期间被调度器提前落盘为 enabled = false，以及并发响铃切换时的旧闹钟结算。
 */
internal class ActiveRingTracker {

    private val lock = Any()
    private val pendingStartCounts = HashMap<Long, Int>()
    private var activeAlarmId: Long? = null

    /** 记录已提交 ACTION_RING 尚未进入 RingService.ring() 的交接状态。 */
    fun markStarting(alarmId: Long) {
        synchronized(lock) {
            pendingStartCounts[alarmId] = (pendingStartCounts[alarmId] ?: 0) + 1
        }
    }

    /** startForegroundService 抛出异常时回滚本次交接计数。 */
    fun cancelStarting(alarmId: Long) {
        synchronized(lock) {
            decrementPendingLocked(alarmId)
        }
    }

    /**
     * RingService.ring() 正式接管该闹钟响铃。
     * @return 若此前已有另一闹钟正在响铃，返回该被顶替的旧闹钟 ID 供调用方完成状态结算；否则返回 null。
     */
    fun onRingEntered(alarmId: Long): Long? = synchronized(lock) {
        decrementPendingLocked(alarmId)
        val previous = activeAlarmId
        activeAlarmId = alarmId
        if (previous != null && previous != alarmId) previous else null
    }

    /**
     * RingService.ring() 入口发现闹钟已不存在或已被关闭时，仅消费本次交接计数而不覆盖其它正在响的闹钟。
     */
    fun onRingRejected(alarmId: Long) {
        synchronized(lock) {
            decrementPendingLocked(alarmId)
            if (activeAlarmId == alarmId) {
                activeAlarmId = null
            }
        }
    }

    /**
     * RingService.stopRinging() 结束响铃时清理活跃标记。
     * 仅在传入的 stoppedAlarmId 与当前 activeAlarmId 匹配（或未指定）时清空，避免误清外部新登记的闹钟。
     */
    fun onRingStopped(stoppedAlarmId: Long? = null): Long? = synchronized(lock) {
        val current = activeAlarmId
        if (stoppedAlarmId == null || current == stoppedAlarmId) {
            activeAlarmId = null
            current
        } else {
            null
        }
    }

    /**
     * 外部（如用户关闭开关或删除闹钟）请求停止指定闹钟时立即解除其活跃与待启动标记，
     * 避免异步 Service 指令生效前再次点击开关被误判为仍在响铃。
     */
    fun clearForStop(alarmId: Long) {
        synchronized(lock) {
            pendingStartCounts.remove(alarmId)
            if (activeAlarmId == alarmId) {
                activeAlarmId = null
            }
        }
    }

    /** 外部请求停止一切活跃响铃（如撤回隐私协议）时清空所有标记。 */
    fun clearAllForStop() {
        synchronized(lock) {
            pendingStartCounts.clear()
            activeAlarmId = null
        }
    }

    fun isActive(alarmId: Long): Boolean = synchronized(lock) {
        activeAlarmId == alarmId || (pendingStartCounts[alarmId] ?: 0) > 0
    }

    fun hasAnyActive(): Boolean = synchronized(lock) {
        activeAlarmId != null || pendingStartCounts.isNotEmpty()
    }

    private fun decrementPendingLocked(alarmId: Long) {
        val current = pendingStartCounts[alarmId] ?: return
        if (current <= 1) {
            pendingStartCounts.remove(alarmId)
        } else {
            pendingStartCounts[alarmId] = current - 1
        }
    }
}
