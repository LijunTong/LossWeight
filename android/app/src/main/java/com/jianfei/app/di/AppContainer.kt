package com.jianfei.app.di

import android.content.Context
import com.jianfei.app.data.HealthRepository
import com.jianfei.app.data.SettingsStore
import com.jianfei.app.data.local.AppDatabase

/** MVP 手动依赖注入：单 Activity、单 app 模块，不引入 DI 框架。 */
class AppContainer(context: Context) {
    val database: AppDatabase = AppDatabase.build(context)
    val settings: SettingsStore = SettingsStore(context)
    val repository: HealthRepository = HealthRepository(context.applicationContext, database, settings)
}
