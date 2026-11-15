package com.schooltoday.app

import android.app.Application
import com.schooltoday.app.data.AppContainer

class SchoolTodayApplication : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
