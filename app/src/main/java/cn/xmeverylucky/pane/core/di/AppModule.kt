package cn.xmeverylucky.pane.core.di

import android.content.Context
import cn.xmeverylucky.pane.core.database.PaneDatabase
import cn.xmeverylucky.pane.core.database.dao.AlarmDao
import cn.xmeverylucky.pane.core.database.dao.HabitDao
import cn.xmeverylucky.pane.core.database.migration.LegacyJsonMigrator
import cn.xmeverylucky.pane.data.AlarmStore
import cn.xmeverylucky.pane.data.AppSettings
import cn.xmeverylucky.pane.data.HabitStore
import cn.xmeverylucky.pane.region.StoreUpdateManager
import cn.xmeverylucky.pane.scheduler.AlarmCoordinator
import cn.xmeverylucky.pane.scheduler.AlarmScheduler
import cn.xmeverylucky.pane.timer.TimerController
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    private const val SCHEDULER_PREFS = "scheduler"
    private const val TIMER_PREFS = "timer_state"

    @Provides
    @Singleton
    @ApplicationScope
    fun provideApplicationScope(): CoroutineScope =
        CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Provides
    @Singleton
    @DeviceProtectedContext
    fun provideDeviceProtectedContext(
        @ApplicationContext appContext: Context,
    ): Context = appContext.createDeviceProtectedStorageContext()

    @Provides
    @Singleton
    fun providePaneDatabase(
        @DeviceProtectedContext storageContext: Context,
    ): PaneDatabase {
        val db = PaneDatabase.build(storageContext)
        LegacyJsonMigrator.migrateIfNeededSync(db, storageContext.filesDir)
        return db
    }

    @Provides
    fun provideAlarmDao(database: PaneDatabase): AlarmDao = database.alarmDao()

    @Provides
    fun provideHabitDao(database: PaneDatabase): HabitDao = database.habitDao()

    @Provides
    @Singleton
    fun provideAlarmStore(alarmDao: AlarmDao): AlarmStore = AlarmStore(alarmDao)

    @Provides
    @Singleton
    fun provideHabitStore(habitDao: HabitDao): HabitStore = HabitStore(habitDao)

    @Provides
    @Singleton
    fun provideAppSettings(
        @DeviceProtectedContext storageContext: Context,
    ): AppSettings = AppSettings(storageContext)

    @Provides
    @Singleton
    fun provideAlarmScheduler(
        @ApplicationContext appContext: Context,
        @DeviceProtectedContext storageContext: Context,
        store: AlarmStore,
        settings: AppSettings,
    ): AlarmScheduler = AlarmScheduler(
        context = appContext,
        store = store,
        settings = settings,
        prefs = storageContext.getSharedPreferences(SCHEDULER_PREFS, Context.MODE_PRIVATE),
    )

    @Provides
    @Singleton
    fun provideTimerController(
        @ApplicationContext appContext: Context,
        @DeviceProtectedContext storageContext: Context,
    ): TimerController = TimerController(
        appContext = appContext,
        prefs = storageContext.getSharedPreferences(TIMER_PREFS, Context.MODE_PRIVATE),
    )

    @Provides
    @Singleton
    fun provideAlarmCoordinator(
        @ApplicationContext appContext: Context,
        store: AlarmStore,
        settings: AppSettings,
        scheduler: AlarmScheduler,
        storeUpdateManager: StoreUpdateManager,
        timerController: TimerController,
    ): AlarmCoordinator = AlarmCoordinator(
        appContext = appContext,
        store = store,
        settings = settings,
        scheduler = scheduler,
        storeUpdateManager = storeUpdateManager,
        onCancelTimerForPrivacyRevoke = timerController::cancelForPrivacyRevoke,
    )
}
