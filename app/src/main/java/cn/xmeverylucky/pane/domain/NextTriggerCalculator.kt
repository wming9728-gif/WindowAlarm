package cn.xmeverylucky.pane.domain

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.random.Random

object NextTriggerCalculator {

    private const val MAX_DAYS_AHEAD = 400L
    // 预留 2 小时缓冲，覆盖夏令时进入/回拨偏移跳变窗口
    private const val DST_SAFETY_SECONDS = 7_200L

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

    fun currentWindowEnd(alarm: Alarm, at: Instant, defaultZone: ZoneId): Instant? {
        val zone = zoneOf(alarm, defaultZone)
        val day = at.atZone(zone).toLocalDate()
        for (candidate in arrayOf(day.minusDays(1), day)) {
            if (!matchesDate(alarm, candidate)) continue
            val bounds = windowInstantBounds(alarm, candidate, zone) ?: continue
            val (first, last) = bounds
            if (!at.isBefore(first.minusSeconds(60)) && !at.isAfter(last)) {
                return last
            }
        }
        return null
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

    fun zoneOf(alarm: Alarm, defaultZone: ZoneId): ZoneId =
        alarm.zoneId?.let { runCatching { ZoneId.of(it) }.getOrNull() } ?: defaultZone

    internal fun occurrence(alarm: Alarm, date: LocalDate, zone: ZoneId): List<Instant> =
        localPoints(alarm, date)
            .map { ZonedDateTime.of(it, zone).toInstant() }
            .distinct()
            .sorted()

    internal fun localPoints(alarm: Alarm, date: LocalDate): List<LocalDateTime> {
        val start = date.atTime(alarm.windowStart)
        val end = windowEnd(alarm, start)
        return when (alarm.mode) {
            AlarmMode.FIXED -> listOf(start)
            AlarmMode.REPEAT_IN_WINDOW -> {
                val step = alarm.intervalMinutes.coerceAtLeast(1).toLong()
                generateSequence(start) { it.plusMinutes(step) }
                    .takeWhile { !it.isAfter(end) }
                    .toList()
            }
            AlarmMode.RANDOM_IN_WINDOW -> {
                listOf(randomPointInWindow(alarm, date, start, end))
            }
        }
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
                val step = alarm.intervalMinutes.coerceAtLeast(1).toLong()
                val totalMinutes = Duration.between(start, end).toMinutes()
                val lastLocal = start.plusMinutes((totalMinutes / step) * step)
                val latestPossible = ZonedDateTime.of(lastLocal, zone).toInstant().plusSeconds(DST_SAFETY_SECONDS)
                if (!latestPossible.isAfter(threshold)) return false
                // 若最后一个点本身就晚于阈值，必然存在满足条件的触发点
                if (ZonedDateTime.of(lastLocal, zone).toInstant().isAfter(threshold)) return true
                // 仅在夏令时跳变临界区（2 小时窗口内）检查末尾若干步长
                val safeStartLocal = threshold.minusSeconds(DST_SAFETY_SECONDS).atZone(zone).toLocalDateTime()
                val skipSteps = if (safeStartLocal.isAfter(start)) {
                    (Duration.between(start, safeStartLocal).toMinutes() / step).coerceAtLeast(0)
                } else {
                    0L
                }
                var current = start.plusMinutes(skipSteps * step)
                while (!current.isAfter(end)) {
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
                val step = alarm.intervalMinutes.coerceAtLeast(1).toLong()
                val totalMinutes = Duration.between(start, end).toMinutes()
                val lastLocal = start.plusMinutes((totalMinutes / step) * step)
                if (!ZonedDateTime.of(lastLocal, zone).toInstant().plusSeconds(DST_SAFETY_SECONDS).isAfter(threshold)) {
                    return
                }
                val safeStartLocal = threshold.minusSeconds(DST_SAFETY_SECONDS).atZone(zone).toLocalDateTime()
                val skipSteps = if (safeStartLocal.isAfter(start)) {
                    (Duration.between(start, safeStartLocal).toMinutes() / step).coerceAtLeast(0)
                } else {
                    0L
                }
                val dayHits = ArrayList<Instant>(needed + 4)
                var current = start.plusMinutes(skipSteps * step)
                var stopAfterInstant: Instant? = null
                while (!current.isAfter(end)) {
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
                val step = alarm.intervalMinutes.coerceAtLeast(1).toLong()
                val totalMinutes = Duration.between(start, end).toMinutes()
                val lastLocal = start.plusMinutes((totalMinutes / step) * step)
                val firstInst = ZonedDateTime.of(start, zone).toInstant()
                val lastInst = ZonedDateTime.of(lastLocal, zone).toInstant()
                minOf(firstInst, lastInst) to maxOf(firstInst, lastInst)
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

    private fun matchesDate(alarm: Alarm, date: LocalDate): Boolean {
        if (date in alarm.skipDates) return false
        return if (alarm.isRepeating) alarm.repeatsOn(date.dayOfWeek) else date == alarm.oneShotDate
    }
}
