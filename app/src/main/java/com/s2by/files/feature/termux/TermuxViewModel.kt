package com.s2by.files.feature.termux

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.s2by.files.core.termux.AndroidTermux
import com.s2by.files.core.termux.TermuxSession

class TermuxViewModel(app: Application) : AndroidViewModel(app) {
    val session = TermuxSession(AndroidTermux(app), viewModelScope)
}
