package dev.tessera.launcher.ui

import android.appwidget.AppWidgetProviderInfo
import android.content.Intent
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Rect
import dev.tessera.launcher.data.AppEntry
import dev.tessera.launcher.data.LauncherState
import dev.tessera.launcher.assist.Assistant

interface Actions {
    fun launch(entry: AppEntry, bounds: Rect? = null)
    fun open(intent: Intent): Boolean
    fun edit(change: (LauncherState) -> LauncherState)
    fun authenticate(title: String, onSuccess: () -> Unit)
    fun requestPermission(permission: String)
    fun addWidget(info: AppWidgetProviderInfo)
    fun becomeDefault()
    fun isDefault(): Boolean
    fun message(text: String)
    fun ask(assistant: Assistant, question: String)
    fun talk(assistant: Assistant)
}

val LocalWallpaperVisible = staticCompositionLocalOf { false }
val LocalCardOpacity = staticCompositionLocalOf { 0.94f }

val LocalActions = staticCompositionLocalOf<Actions> { error("Actions missing") }

enum class Overlay { None, Search, Settings, Focus, Hidden, Dock, All, Usage, Note, Setup, Games, News }
