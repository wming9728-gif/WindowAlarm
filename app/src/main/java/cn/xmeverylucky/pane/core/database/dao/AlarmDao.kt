package cn.xmeverylucky.pane.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import cn.xmeverylucky.pane.core.database.entity.AlarmEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AlarmDao {

    @Query("SELECT * FROM alarms ORDER BY id ASC")
    fun observeAll(): Flow<List<AlarmEntity>>

    @Query("SELECT * FROM alarms ORDER BY id ASC")
    fun getAllSync(): List<AlarmEntity>

    @Query("SELECT * FROM alarms WHERE id = :id LIMIT 1")
    fun getByIdSync(id: Long): AlarmEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun upsertSync(entity: AlarmEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun upsertAllSync(entities: List<AlarmEntity>)

    @Query("DELETE FROM alarms WHERE id = :id")
    fun deleteByIdSync(id: Long)

    @Query("SELECT COUNT(*) FROM alarms")
    fun countSync(): Int
}
