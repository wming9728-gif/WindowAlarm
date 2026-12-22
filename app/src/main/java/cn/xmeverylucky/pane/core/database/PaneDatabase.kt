package cn.xmeverylucky.pane.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import cn.xmeverylucky.pane.core.database.dao.AlarmDao
import cn.xmeverylucky.pane.core.database.dao.HabitDao
import cn.xmeverylucky.pane.core.database.entity.AlarmEntity
import cn.xmeverylucky.pane.core.database.entity.HabitRecordEntity

@Database(
    entities = [
        AlarmEntity::class,
        HabitRecordEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
@TypeConverters(PaneTypeConverters::class)
abstract class PaneDatabase : RoomDatabase() {

    abstract fun alarmDao(): AlarmDao

    abstract fun habitDao(): HabitDao

    companion object {
        const val DATABASE_NAME = "pane.db"

        fun build(deviceProtectedContext: Context): PaneDatabase =
            Room.databaseBuilder(
                deviceProtectedContext,
                PaneDatabase::class.java,
                DATABASE_NAME,
            )
                .allowMainThreadQueries()
                .build()
    }
}
