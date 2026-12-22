package cn.xmeverylucky.pane.domain

import java.time.DateTimeException
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit
import kotlin.random.Random

/**
 * 单次响铃的行为约束状态：控制是否允许贪睡、是否启用普通时段闹钟末次强制滑动兜底，以及本时段内是否仍有后续刻度点。
 */
data class RingBehavior @JvmOverloads constructor(
    val canSnooze: Boolean,
    val isFinalWindowSafeguard: Boolean,
    val hasRemainingWindowOccurrences: Boolean = false,
)

object NextTriggerCalculator {

    private const val MAX_DAYS_AHEAD = 400L
    // 预留 2 小时缓冲，覆盖夏令时进入/回拨偏移跳变窗口
    private const val DST_SAFETY_SECONDS = 7_200L
    // 点击「结束本轮」时允许在窗口结束后的响铃持续缓冲秒数
    private const val DEFAULT_POST_END_GRACE_SECONDS = 600L
    // 最小贪睡剩余间隔，避免秒末点击 1 分钟贪睡导致瞬时重响
    private const val MIN_SNOOZE_LEAD_SECONDS = 15L
    // 时段末尾允许封顶贪睡的最小剩余窗口秒数
    private const val MIN_WINDOW_SNOOZE_REMAINING_SECONDS = 30L
    private val GRID_VALIDATION_DATE: LocalDate = LocalDate.of(2026, 1, 1)

    fun next(alarm: Alarm, now: Instant, defaultZone: ZoneId): Instant? =
        upcoming(alarm, now, defaultZone, 1).firstOrNull()

    fun upcoming(alarm: Alarm, now: Instant, defaultZone: ZoneId, limit: Int): List<Instant> {
        if (limit <= 0) return emptyList()
        val zone = zoneOf(alarm, defaultZone)
        val dismissed = alarm.dismissedUntil?.let(Instant::ofEpochMilli)
        val threshold = if (dismissed != null && dismissed.isAfter(now)) dismissed else now
        val today = now.atZone(zone).toLocalDate()
        val result = ArrayList<Instant>(limit)
        for (date in candidateDates(alarm, today.minusDays(1))) {
            collectOccurrencesAfter(alarm, date, zone, threshold, limit - result.size, result)
            if (result.size >= limit) break
        }
        return result
    }

    fun nextOccurrenceDate(alarm: Alarm, now: Instant, defaultZone: ZoneId): LocalDate? {
        val zone = zoneOf(alarm, defaultZone)
        val dismissed = alarm.dismissedUntil?.let(Instant::ofEpochMilli)
        val threshold = if (dismissed != null && dismissed.isAfter(now)) dismissed else now
        val today = now.atZone(zone).toLocalDate()
        return candidateDates(alarm, today.minusDays(1))
            .firstOrNull { date -> hasOccurrenceAfter(alarm, date, zone, threshold) }
    }

    fun nextIncludingSnooze(alarm: Alarm, now: Instant, defaultZone: ZoneId): Instant? {
        val snooze = alarm.snoozeAt?.let(Instant::ofEpochMilli)?.takeIf { it.isAfter(now) }
        val regular = next(alarm, now, defaultZone)
        return when {
            snooze == null -> regular
            regular == null -> snooze
            snooze.isBefore(regular) -> snooze
            else -> regular
        }
    }

    fun hasValidWindowPoints(alarm: Alarm): Boolean {
        if (alarm.mode != AlarmMode.REPEAT_IN_WINDOW) return true
        return gridBoundsInWindow(alarm, GRID_VALIDATION_DATE) != null
    }

    /**
     * 按与真实调度完全一致的整点刻度网格规则采样时段内前若干个响铃时刻，供预览动画与界面展示使用。
     */
    fun sampleRepeatWindowTimes(
        windowStart: java.time.LocalTime,
        windowEnd: java.time.LocalTime?,
        intervalMinutes: Int,
        limit: Int = 3,
    ): List<java.time.LocalTime> {
        if (limit <= 0) return emptyList()
        val probe = Alarm(
            mode = AlarmMode.REPEAT_IN_WINDOW,
            windowStart = windowStart,
            windowEnd = windowEnd ?: windowStart,
            intervalMinutes = intervalMinutes.coerceAtLeast(1),
        )
        val (firstGrid, lastGrid) = gridBoundsInWindow(probe, GRID_VALIDATION_DATE) ?: return emptyList()
        val step = probe.intervalMinutes.toLong()
        val result = ArrayList<java.time.LocalTime>(limit)
        var current = firstGrid
        while (!current.isAfter(lastGrid) && result.size < limit) {
            result.add(current.toLocalTime())
            current = current.plusMinutes(step)
        }
        return result
    }

    fun currentWindowEnd(
        alarm: Alarm,
        at: Instant,
        defaultZone: ZoneId,
        postEndGraceSeconds: Long = DEFAULT_POST_END_GRACE_SECONDS,
    ): Instant? = activeWindow(alarm, at, zoneOf(alarm, defaultZone), postEndGraceSeconds)?.windowEnd

    fun hasRemainingGridPointsInWindow(alarm: Alarm, at: Instant, defaultZone: ZoneId): Boolean {
        if (alarm.mode != AlarmMode.REPEAT_IN_WINDOW) return false
        val zone = zoneOf(alarm, defaultZone)
        val active = activeWindow(alarm, at, zone, DEFAULT_POST_END_GRACE_SECONDS) ?: return false
        return hasOccurrenceAfter(alarm, active.date, zone, at.plusSeconds(1))
    }

    /**
     * 计算整分对齐后的贪睡触发时刻：
     * - 截断秒数到整分再累加 snoozeMinutes（若距离当前不足 15 秒则顺延 1 分钟）
     * - 时段重复闹钟严禁越过窗口物理上限 windowEnd；超界时封顶在 windowEnd；已达上限返回 null
     * - 时段重复闹钟贪睡不越过本窗口内的下一个正常整刻点，避免产生非整刻残留触发
     */
    fun computeSnoozeTarget(alarm: Alarm, now: Instant, defaultZone: ZoneId): Instant? {
        val zone = zoneOf(alarm, defaultZone)
        val truncated = now.atZone(zone).truncatedTo(ChronoUnit.MINUTES)
        var candidateZdt = truncated.plusMinutes(alarm.snoozeMinutes.coerceAtLeast(1).toLong())
        if (Duration.between(now, candidateZdt.toInstant()).seconds < MIN_SNOOZE_LEAD_SECONDS) {
            candidateZdt = candidateZdt.plusMinutes(1)
        }
        val rawSnooze = candidateZdt.toInstant()
        if (alarm.mode != AlarmMode.REPEAT_IN_WINDOW) {
            return rawSnooze
        }
        val windowEndInst = currentWindowEnd(alarm, now, defaultZone, postEndGraceSeconds = 0L) ?: return null
        if (!now.isBefore(windowEndInst)) return null
        val clamped = if (rawSnooze.isAfter(windowEndInst)) windowEndInst else rawSnooze
        if (Duration.between(now, clamped).seconds < MIN_WINDOW_SNOOZE_REMAINING_SECONDS) {
            return null
        }
        val nextRegular = next(alarm.copy(dismissedUntil = null, snoozeAt = null), now, defaultZone)
        val nextInWindow = nextRegular?.takeIf { !it.isAfter(windowEndInst) }
        return if (nextInWindow != null && !clamped.isBefore(nextInWindow)) nextInWindow else clamped
    }

    /**
     * 评估本次响铃的行为约束：
     * - 仅普通全屏时段重复闹钟在无后续自动刻度点时激活末次强制滑动兜底
     * - 习惯打卡闹钟与轻提醒模式完全豁免强制兜底
     */
    fun evaluateRingBehavior(
        alarm: Alarm?,
        isTest: Boolean,
        firedAt: Instant,
        defaultZone: ZoneId,
    ): RingBehavior {
        if (isTest || alarm == null) {
            return RingBehavior(
                canSnooze = false,
                isFinalWindowSafeguard = false,
                hasRemainingWindowOccurrences = false,
            )
        }
        val canSnooze = computeSnoozeTarget(alarm, firedAt, defaultZone) != null
        val zone = zoneOf(alarm, defaultZone)
        val active = if (alarm.mode == AlarmMode.REPEAT_IN_WINDOW) {
            activeWindow(alarm, firedAt, zone, DEFAULT_POST_END_GRACE_SECONDS)
        } else {
            null
        }
        val hasRemaining = active != null && hasOccurrenceAfter(alarm, active.date, zone, firedAt.plusSeconds(1))
        val isFinalSafeguard = alarm.mode == AlarmMode.REPEAT_IN_WINDOW &&
            alarm.habitType == HabitType.NONE &&
            alarm.reminderStyle == ReminderStyle.FULL_ALARM &&
            active != null &&
            !hasRemaining
        return RingBehavior(
            canSnooze = canSnooze,
            isFinalWindowSafeguard = isFinalSafeguard,
            hasRemainingWindowOccurrences = hasRemaining,
        )
    }

    fun firstOneShotDate(alarm: Alarm, now: Instant, defaultZone: ZoneId): LocalDate {
        val zone = zoneOf(alarm, defaultZone)
        val today = now.atZone(zone).toLocalDate()
        return if (hasOccurrenceAfter(alarm, today, zone, now)) today else today.plusDays(1)
    }

    fun resolveForSave(alarm: Alarm, now: Instant, defaultZone: ZoneId): Alarm {
        var resolved = alarm.copy(snoozeAt = null, dismissedUntil = null)
        if (!resolved.isRepeating && resolved.enabled) {
            val shouldRecompute = !resolved.oneShotDateExplicit ||
                resolved.oneShotDate == null ||
                next(resolved, now, defaultZone) == null
            if (shouldRecompute) {
                resolved = resolved.copy(
                    oneShotDate = firstOneShotDate(resolved, now, defaultZone),
                    oneShotDateExplicit = false,
                )
            }
        }
        return resolved
    }

    fun zoneOf(alarm: Alarm, defaultZone: ZoneId): ZoneId {
        val raw = alarm.zoneId ?: return defaultZone
        return try {
            ZoneId.of(raw)
        } catch (_: DateTimeException) {
            defaultZone
        }
    }

    private data class ActiveWindow(
        val date: LocalDate,
        val windowStart: Instant,
        val windowEnd: Instant,
    )

    private fun activeWindow(
        alarm: Alarm,
        at: Instant,
        zone: ZoneId,
        postEndGraceSeconds: Long,
    ): ActiveWindow? {
        val day = at.atZone(zone).toLocalDate()
        // 覆盖跨午夜超长时段第三日凌晨缓冲期（day - 2）与 00:00 起始窗口前置 60 秒容差（day + 1）
        val candidates = arrayOf(day.minusDays(2), day.minusDays(1), day, day.plusDays(1))
        // 优先匹配严格落在窗口本体内的日程，避免相邻日窗口在尾随缓冲期内误抢占
        for (candidate in candidates) {
            if (!matchesDate(alarm, candidate)) continue
            val (first, last) = windowInstantBounds(alarm, candidate, zone) ?: continue
            if (!at.isBefore(first.minusSeconds(60)) && !at.isAfter(last)) {
                return ActiveWindow(candidate, first, last)
            }
        }
        if (postEndGraceSeconds <= 0L) return null
        for (candidate in candidates) {
            if (!matchesDate(alarm, candidate)) continue
            val (first, last) = windowInstantBounds(alarm, candidate, zone) ?: continue
            if (!at.isBefore(first.minusSeconds(60)) && !at.isAfter(last.plusSeconds(postEndGraceSeconds))) {
                return ActiveWindow(candidate, first, last)
            }
        }
        return null
    }

    /**
     * 计算落在 [windowStart, windowEnd] 闭区间内的首个与末个整点刻度网格时刻（以窗口起始日 00:00 为基准）。
     * 若区间过窄不包含任何整点刻度，则返回 null。
     */
    private fun gridBoundsInWindow(alarm: Alarm, date: LocalDate): Pair<LocalDateTime, LocalDateTime>? {
        val start = date.atTime(alarm.windowStart)
        val end = windowEnd(alarm, start)
        val step = alarm.intervalMinutes.coerceAtLeast(1).toLong()
        val dayMidnight = date.atStartOfDay()
        val startMinutes = Duration.between(dayMidnight, start).toMinutes()
        val endMinutes = Duration.between(dayMidnight, end).toMinutes()
        val firstStepIndex = (startMinutes + step - 1) / step
        val lastStepIndex = endMinutes / step
        if (firstStepIndex > lastStepIndex) return null
        return dayMidnight.plusMinutes(firstStepIndex * step) to dayMidnight.plusMinutes(lastStepIndex * step)
    }

    private fun randomPointInWindow(
        alarm: Alarm,
        date: LocalDate,
        start: LocalDateTime,
        end: LocalDateTime,
    ): LocalDateTime {
        val span = Duration.between(start, end).toMinutes()
        val random = Random(alarm.id * 31 + date.toEpochDay())
        return start.plusMinutes(random.nextLong(span + 1))
    }

    private fun hasOccurrenceAfter(alarm: Alarm, date: LocalDate, zone: ZoneId, threshold: Instant): Boolean {
        val start = date.atTime(alarm.windowStart)
        val end = windowEnd(alarm, start)
        return when (alarm.mode) {
            AlarmMode.FIXED -> ZonedDateTime.of(start, zone).toInstant().isAfter(threshold)
            AlarmMode.RANDOM_IN_WINDOW ->
                ZonedDateTime.of(randomPointInWindow(alarm, date, start, end), zone).toInstant().isAfter(threshold)
            AlarmMode.REPEAT_IN_WINDOW -> {
                val (firstGrid, lastGrid) = gridBoundsInWindow(alarm, date) ?: return false
                val step = alarm.intervalMinutes.coerceAtLeast(1).toLong()
                val latestPossible = ZonedDateTime.of(lastGrid, zone).toInstant().plusSeconds(DST_SAFETY_SECONDS)
                if (!latestPossible.isAfter(threshold)) return false
                if (ZonedDateTime.of(lastGrid, zone).toInstant().isAfter(threshold)) return true
                // 仅在夏令时跳变临界区（2 小时窗口内）检查末尾若干步长
                val safeStartLocal = threshold.minusSeconds(DST_SAFETY_SECONDS).atZone(zone).toLocalDateTime()
                val skipSteps = if (safeStartLocal.isAfter(firstGrid)) {
                    (Duration.between(firstGrid, safeStartLocal).toMinutes() / step).coerceAtLeast(0)
                } else {
                    0L
                }
                var current = firstGrid.plusMinutes(skipSteps * step)
                while (!current.isAfter(lastGrid)) {
                    if (ZonedDateTime.of(current, zone).toInstant().isAfter(threshold)) return true
                    current = current.plusMinutes(step)
                }
                false
            }
        }
    }

    private fun collectOccurrencesAfter(
        alarm: Alarm,
        date: LocalDate,
        zone: ZoneId,
        threshold: Instant,
        needed: Int,
        out: MutableList<Instant>,
    ) {
        if (needed <= 0) return
        val start = date.atTime(alarm.windowStart)
        val end = windowEnd(alarm, start)
        when (alarm.mode) {
            AlarmMode.FIXED -> {
                val inst = ZonedDateTime.of(start, zone).toInstant()
                if (inst.isAfter(threshold)) out.add(inst)
            }
            AlarmMode.RANDOM_IN_WINDOW -> {
                val inst = ZonedDateTime.of(randomPointInWindow(alarm, date, start, end), zone).toInstant()
                if (inst.isAfter(threshold)) out.add(inst)
            }
            AlarmMode.REPEAT_IN_WINDOW -> {
                val (firstGrid, lastGrid) = gridBoundsInWindow(alarm, date) ?: return
                val step = alarm.intervalMinutes.coerceAtLeast(1).toLong()
                if (!ZonedDateTime.of(lastGrid, zone).toInstant().plusSeconds(DST_SAFETY_SECONDS).isAfter(threshold)) {
                    return
                }
                val safeStartLocal = threshold.minusSeconds(DST_SAFETY_SECONDS).atZone(zone).toLocalDateTime()
                val skipSteps = if (safeStartLocal.isAfter(firstGrid)) {
                    (Duration.between(firstGrid, safeStartLocal).toMinutes() / step).coerceAtLeast(0)
                } else {
                    0L
                }
                val dayHits = ArrayList<Instant>(needed + 4)
                var current = firstGrid.plusMinutes(skipSteps * step)
                var stopAfterInstant: Instant? = null
                while (!current.isAfter(lastGrid)) {
                    val inst = ZonedDateTime.of(current, zone).toInstant()
                    if (inst.isAfter(threshold) && !dayHits.contains(inst)) {
                        dayHits.add(inst)
                        if (dayHits.size == needed && stopAfterInstant == null) {
                            // 继续扫描最多 2 小时以防夏令时秋季回拨存在重排点，随后立即截断
                            stopAfterInstant = inst.plusSeconds(DST_SAFETY_SECONDS)
                        }
                    }
                    if (stopAfterInstant != null && inst.isAfter(stopAfterInstant)) break
                    current = current.plusMinutes(step)
                }
                if (dayHits.size > 1) dayHits.sort()
                val count = minOf(needed, dayHits.size)
                for (i in 0 until count) {
                    out.add(dayHits[i])
                }
            }
        }
    }

    private fun windowInstantBounds(alarm: Alarm, date: LocalDate, zone: ZoneId): Pair<Instant, Instant>? {
        val start = date.atTime(alarm.windowStart)
        val end = windowEnd(alarm, start)
        return when (alarm.mode) {
            AlarmMode.FIXED -> {
                val inst = ZonedDateTime.of(start, zone).toInstant()
                inst to inst
            }
            AlarmMode.RANDOM_IN_WINDOW -> {
                val inst = ZonedDateTime.of(randomPointInWindow(alarm, date, start, end), zone).toInstant()
                inst to inst
            }
            AlarmMode.REPEAT_IN_WINDOW -> {
                val grid = gridBoundsInWindow(alarm, date) ?: return null
                val startInst = ZonedDateTime.of(start, zone).toInstant()
                val firstGridInst = ZonedDateTime.of(grid.first, zone).toInstant()
                val endInst = ZonedDateTime.of(end, zone).toInstant()
                val lower = minOf(startInst, firstGridInst, endInst)
                val upper = maxOf(firstGridInst, endInst)
                lower to upper
            }
        }
    }

    private fun windowEnd(alarm: Alarm, start: LocalDateTime): LocalDateTime {
        val endTime = alarm.windowEnd ?: return start
        val end = start.toLocalDate().atTime(endTime)
        return if (end.isBefore(start)) end.plusDays(1) else end
    }

    private fun candidateDates(alarm: Alarm, from: LocalDate): Sequence<LocalDate> =
        generateSequence(from) { it.plusDays(1) }
            .take(MAX_DAYS_AHEAD.toInt())
            .filter { matchesDate(alarm, it) }

    internal fun matchesDate(
        alarm: Alarm,
        date: LocalDate,
        calendar: WorkdayCalendar = DefaultWorkdayCalendar,
    ): Boolean {
        if (date in alarm.skipDates) return false
        if (!alarm.isRepeating) return date == alarm.oneShotDate
        if (date in alarm.includeDates) return true
        return when (alarm.scheduleMode) {
            ScheduleMode.WEEKDAYS -> alarm.repeatsOn(date.dayOfWeek)
            ScheduleMode.CN_WORKDAY -> calendar.isWorkday(date)
            ScheduleMode.CN_HOLIDAY -> calendar.isRestDay(date)
        }
    }
}
