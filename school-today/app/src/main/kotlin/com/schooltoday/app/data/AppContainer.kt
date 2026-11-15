package com.schooltoday.app.data

import android.content.Context
import com.schooltoday.app.data.repository.DemoSchoolRepository
import com.schooltoday.app.data.repository.SchoolRepository

/**
 * Ручний DI-контейнер: один екземпляр на застосунок.
 * Свідомо без Hilt — залежностей мало, а зайвий кодогенератор сповільнює збірку.
 */
class AppContainer(context: Context) {

    @Suppress("unused")
    private val appContext: Context = context.applicationContext

    /** Джерело даних для всіх екранів. На етапі 5 стане мережевим. */
    val repository: SchoolRepository = DemoSchoolRepository()
}
