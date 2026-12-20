package com.example

import android.app.Application
import com.example.di.AppContainer

/**
 * Application class holding the shared dependency container.
 * Note: Firebase App Check is intentionally initialized inside MainActivity.onCreate()
 * with the launch Intent, never here.
 */
class SifoApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
