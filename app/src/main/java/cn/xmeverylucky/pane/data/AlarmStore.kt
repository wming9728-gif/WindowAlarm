package cn.xmeverylucky.pane.data

import cn.xmeverylucky.pane.core.database.dao.AlarmDao
import cn.xmeverylucky.pane.core.database.entity.toEntity
import cn.xmeverylucky.pane.domain.Alarm
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class AlarmStore(private val alarmDao: AlarmDao) {

    private val lock = Any()
    private val _alarms = MutableStateFlow(loadAll())
    val alarms: StateFlow<List<Alarm>> = _alarms.asStateFlow()

    fun get(id: Long): Alarm? =
        _alarms.value.firstOrNull { it.id == id }
            ?: alarmDao.getByIdSync(id)?.toDomain()

    fun upsert(alarm: Alarm): Alarm = synchronized(lock) {
        val assignedId = alarmDao.upsertSync(alarm.toEntity())
        val saved = if (alarm.id == 0L) alarm.copy(id = assignedId) else alarm
        val current = _alarms.value
        _alarms.value = if (current.any { it.id == saved.id }) {
            current.map { if (it.id == saved.id) saved else it }
        } else {
            (current + saved).sortedBy { it.id }
        }
        saved
    }

    fun update(id: Long, transform: (Alarm) -> Alarm): Alarm? = synchronized(lock) {
        val current = get(id) ?: return null
        upsert(transform(current))
    }

    fun delete(id: Long) = synchronized(lock) {
        alarmDao.deleteByIdSync(id)
        _alarms.value = _alarms.value.filterNot { it.id == id }
    }

    private fun loadAll(): List<Alarm> =
        alarmDao.getAllSync().map { it.toDomain() }
}
