package com.weatherplan.app

import android.app.Application
import com.weatherplan.app.di.AppContainer

class WeatherPlanApp : Application()  {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(cacheDir)
    }

}