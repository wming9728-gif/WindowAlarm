package cn.xmeverylucky.pane.data

import cn.xmeverylucky.pane.core.database.dao.HabitDao
import cn.xmeverylucky.pane.core.database.entity.HabitRecordEntity
import cn.xmeverylucky.pane.domain.HabitType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.LocalDate
import java.time.format.DateTimeParseException

class HabitStore(private val habitDao: HabitDao) {

    data class DailyCounts(
        val water: Int = 0,
        val stand: Int = 0,
    )

    private val lock = Any()
    private val _records = MutableStateFlow(loadAll())
    val records: StateFlow<Map<LocalDate, DailyCounts>> = _records.asStateFlow()

    fun countsOn(date: LocalDate): DailyCounts = _records.value[date] ?: DailyCounts()

    fun add(type: HabitType, date: LocalDate, delta: Int = 1): DailyCounts = synchronized(lock) {
        if (type == HabitType.NONE || delta == 0) return countsOn(date)
        val currentMap = _records.value.toMutableMap()
        val prev = currentMap[date] ?: DailyCounts()
        val updated = when (type) {
            HabitType.WATER -> prev.copy(water = (prev.water + delta).coerceAtLeast(0))
            HabitType.STAND -> prev.copy(stand = (prev.stand + delta).coerceAtLeast(0))
            HabitType.NONE -> prev
        }
        val dateIso = date.toString()
        if (updated.water == 0 && updated.stand == 0) {
            habitDao.deleteByDateSync(dateIso)
            currentMap.remove(date)
        } else {
            habitDao.upsertSync(
                HabitRecordEntity(
                    dateIso = dateIso,
                    waterCount = updated.water,
                    standCount = updated.stand,
                ),
            )
            currentMap[date] = updated
        }
        val cutoff = date.minusDays(RETENTION_DAYS)
        habitDao.deleteBeforeSync(cutoff.toString())
        _records.value = currentMap.filterKeys { !it.isBefore(cutoff) }
        updated
    }

    private fun loadAll(): Map<LocalDate, DailyCounts> = buildMap {
        for (entity in habitDao.getAllSync()) {
            val date = try {
                LocalDate.parse(entity.dateIso)
            } catch (_: DateTimeParseException) {
                continue
            }
            if (entity.waterCount > 0 || entity.standCount > 0) {
                put(date, DailyCounts(water = entity.waterCount, stand = entity.standCount))
            }
        }
    }

    private companion object {
        const val RETENTION_DAYS = 90L
    }
}
