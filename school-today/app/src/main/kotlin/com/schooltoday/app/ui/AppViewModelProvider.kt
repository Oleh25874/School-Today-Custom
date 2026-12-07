package com.schooltoday.app.ui

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.schooltoday.app.SchoolTodayApplication
import com.schooltoday.app.ui.viewmodel.AccountViewModel
import com.schooltoday.app.ui.viewmodel.AttendanceViewModel
import com.schooltoday.app.ui.viewmodel.CalendarViewModel
import com.schooltoday.app.ui.viewmodel.ChatListViewModel
import com.schooltoday.app.ui.viewmodel.ChatThreadViewModel
import com.schooltoday.app.ui.viewmodel.ClassViewModel
import com.schooltoday.app.ui.viewmodel.ClassroomViewModel
import com.schooltoday.app.ui.viewmodel.ConnectChildViewModel
import com.schooltoday.app.ui.viewmodel.DiaryViewModel
import com.schooltoday.app.ui.viewmodel.EvaluationsViewModel
import com.schooltoday.app.ui.viewmodel.GradeNotificationsViewModel
import com.schooltoday.app.ui.viewmodel.HomeViewModel
import com.schooltoday.app.ui.viewmodel.HomeworkViewModel
import com.schooltoday.app.ui.viewmodel.LoginViewModel
import com.schooltoday.app.ui.viewmodel.NotificationsViewModel
import com.schooltoday.app.ui.viewmodel.NastyaLoginViewModel
import com.schooltoday.app.ui.viewmodel.OutagesViewModel
import com.schooltoday.app.ui.viewmodel.ProfileViewModel
import com.schooltoday.app.ui.viewmodel.ProgressViewModel
import com.schooltoday.app.ui.viewmodel.ReportsViewModel
import com.schooltoday.app.ui.viewmodel.RewardsViewModel
import com.schooltoday.app.ui.viewmodel.StudyScheduleViewModel

/**
 * Фабрика ViewModel без DI-бібліотеки: кожен екран створює свою модель
 * з контейнером застосунку.
 */
object AppViewModelProvider {

    val Factory = viewModelFactory {
        initializer { AttendanceViewModel(container()) }
        initializer { CalendarViewModel(container()) }
        initializer { ChatListViewModel(container()) }
        initializer { ClassViewModel(container()) }
        initializer { ClassroomViewModel(container()) }
        initializer { DiaryViewModel(container()) }
        initializer { HomeworkViewModel(container()) }
        initializer { OutagesViewModel(container()) }
        initializer { ProfileViewModel(container()) }
        initializer { GradeNotificationsViewModel(container()) }
        initializer { ProgressViewModel(container()) }
        initializer { StudyScheduleViewModel(container()) }
        initializer { ReportsViewModel(container()) }
        initializer { EvaluationsViewModel(container()) }
        initializer { RewardsViewModel(container()) }
        initializer { HomeViewModel(container()) }
        initializer { LoginViewModel(container().auth) }
        initializer { NastyaLoginViewModel(container().nastyaAuth) }
        initializer { AccountViewModel(container()) }
    }

    private fun CreationExtras.container() =
        (this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as SchoolTodayApplication).container

    /** Окрема фабрика для стрічки чату: їй потрібен ID діалогу. */
    fun chatThread(chatId: Int) = viewModelFactory {
        initializer { ChatThreadViewModel(container(), chatId) }
    }

    /** Окрема фабрика для екрана акаунта: модель залежить від контейнера, але без параметрів. */
    fun account() = viewModelFactory {
        initializer { AccountViewModel(container()) }
    }

    fun connectChild() = viewModelFactory {
        initializer { ConnectChildViewModel(container()) }
    }

    fun notifications() = viewModelFactory {
        initializer { NotificationsViewModel(container()) }
    }
}
