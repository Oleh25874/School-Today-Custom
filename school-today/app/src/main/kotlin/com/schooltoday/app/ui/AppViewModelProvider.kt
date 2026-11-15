package com.schooltoday.app.ui

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.schooltoday.app.SchoolTodayApplication
import com.schooltoday.app.ui.viewmodel.CalendarViewModel
import com.schooltoday.app.ui.viewmodel.DiaryViewModel
import com.schooltoday.app.ui.viewmodel.HomeworkViewModel

/**
 * Фабрика ViewModel без DI-бібліотеки: кожен екран створює свою модель
 * з репозиторієм із [com.schooltoday.app.data.AppContainer].
 */
object AppViewModelProvider {

    val Factory = viewModelFactory {
        initializer { CalendarViewModel(container().repository) }
        initializer { DiaryViewModel(container().repository) }
        initializer { HomeworkViewModel(container().repository) }
    }

    private fun CreationExtras.container() =
        (this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as SchoolTodayApplication).container
}
