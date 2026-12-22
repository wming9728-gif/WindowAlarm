package cn.xmeverylucky.pane.core.di

import javax.inject.Qualifier

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class DeviceProtectedContext

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class ApplicationScope
