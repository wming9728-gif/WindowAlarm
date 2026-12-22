package cn.xmeverylucky.pane.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import cn.xmeverylucky.pane.core.database.entity.HabitRecordEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface HabitDao {

    @Query("SELECT * FROM habit_records ORDER BY dateIso ASC")
    fun observeAll(): Flow<List<HabitRecordEntity>>

    @Query("SELECT * FROM habit_records ORDER BY dateIso ASC")
    fun getAllSync(): List<HabitRecordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun upsertSync(entity: HabitRecordEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun upsertAllSync(entities: List<HabitRecordEntity>)

    @Query("DELETE FROM habit_records WHERE dateIso = :dateIso")
    fun deleteByDateSync(dateIso: String)

    @Query("DELETE FROM habit_records WHERE dateIso < :cutoffDateIso")
    fun deleteBeforeSync(cutoffDateIso: String)
}
