package com.example.shotbrain

import android.app.Application
import com.example.shotbrain.di.AppContainer

class ShotBrainApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
