package cn.xmeverylucky.pane.di

import cn.xmeverylucky.pane.domain.StandardWorkdayCalendar
import cn.xmeverylucky.pane.domain.WorkdayCalendar
import cn.xmeverylucky.pane.region.GlobalOemPermissionSupport
import cn.xmeverylucky.pane.region.GlobalStoreUpdateManager
import cn.xmeverylucky.pane.region.OemPermissionSupport
import cn.xmeverylucky.pane.region.StoreUpdateManager
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object RegionModule {

    @Provides
    @Singleton
    fun provideWorkdayCalendar(): WorkdayCalendar = StandardWorkdayCalendar

    @Provides
    @Singleton
    fun provideOemPermissionSupport(): OemPermissionSupport = GlobalOemPermissionSupport

    @Provides
    @Singleton
    fun provideStoreUpdateManager(): StoreUpdateManager = GlobalStoreUpdateManager
}
