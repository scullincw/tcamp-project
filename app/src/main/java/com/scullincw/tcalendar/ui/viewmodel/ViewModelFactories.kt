package com.scullincw.tcalendar.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.scullincw.tcalendar.TCalendarApp

class AppViewModelFactory(
    private val app: TCalendarApp,
    private val creator: (TCalendarApp) -> ViewModel
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return creator(app) as T
    }
}


