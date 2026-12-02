package com.s2by.files.ui

import androidx.compose.runtime.staticCompositionLocalOf
import com.s2by.files.core.data.StrataSettings
import com.s2by.files.core.model.UiDensity

val LocalUiDensity = staticCompositionLocalOf { UiDensity.DEFAULT }

val LocalSettings = staticCompositionLocalOf { StrataSettings() }
