package cn.xmeverylucky.pane.di

import android.content.Context
import cn.xmeverylucky.pane.core.di.DeviceProtectedContext
import cn.xmeverylucky.pane.data.AppSettings
import cn.xmeverylucky.pane.domain.ChinaHolidayCalendar
import cn.xmeverylucky.pane.domain.WorkdayCalendar
import cn.xmeverylucky.pane.region.CnOemPermissionSupport
import cn.xmeverylucky.pane.region.OemPermissionSupport
import cn.xmeverylucky.pane.region.StoreUpdateManager
import cn.xmeverylucky.pane.update.CnStoreUpdateManager
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object RegionModule {

    @Provides
    @Singleton
    fun provideWorkdayCalendar(): WorkdayCalendar = ChinaHolidayCalendar

    @Provides
    @Singleton
    fun provideOemPermissionSupport(): OemPermissionSupport = CnOemPermissionSupport

    @Provides
    @Singleton
    fun provideStoreUpdateManager(
        @ApplicationContext appContext: Context,
        @DeviceProtectedContext storageContext: Context,
        settings: AppSettings,
    ): StoreUpdateManager = CnStoreUpdateManager(appContext, storageContext, settings)
}
