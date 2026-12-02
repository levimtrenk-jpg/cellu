package app.cellu.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** UI-wide switches that must recompose the whole app when changed. */
object UiPrefs { var oled by mutableStateOf(false) }
