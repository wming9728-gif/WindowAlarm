package cn.xmeverylucky.pane.core.di

import android.content.Context
import cn.xmeverylucky.pane.data.AlarmStore
import cn.xmeverylucky.pane.data.AppSettings
import cn.xmeverylucky.pane.data.HabitStore
import cn.xmeverylucky.pane.region.OemPermissionSupport
import cn.xmeverylucky.pane.region.StoreUpdateManager
import cn.xmeverylucky.pane.scheduler.AlarmCoordinator
import cn.xmeverylucky.pane.scheduler.AlarmScheduler
import cn.xmeverylucky.pane.timer.TimerController
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

@EntryPoint
@InstallIn(SingletonComponent::class)
interface PaneEntryPoint {
    fun alarmStore(): AlarmStore
    fun habitStore(): HabitStore
    fun appSettings(): AppSettings
    fun alarmScheduler(): AlarmScheduler
    fun alarmCoordinator(): AlarmCoordinator
    fun timerController(): TimerController
    fun storeUpdateManager(): StoreUpdateManager
    fun oemPermissionSupport(): OemPermissionSupport
}

fun Context.paneEntryPoint(): PaneEntryPoint =
    EntryPointAccessors.fromApplication(applicationContext, PaneEntryPoint::class.java)
