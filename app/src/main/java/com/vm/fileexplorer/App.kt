package com.vm.fileexplorer

import android.app.Application
import com.vm.fileexplorer.core.di.AppContainer

class App : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
