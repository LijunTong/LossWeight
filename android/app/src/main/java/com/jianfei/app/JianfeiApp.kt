package com.jianfei.app

import android.app.Application
import com.jianfei.app.di.AppContainer

class JianfeiApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
