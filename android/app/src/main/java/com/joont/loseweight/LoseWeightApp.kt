package com.joont.loseweight

import android.app.Application
import com.joont.loseweight.di.AppContainer

class LoseWeightApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
