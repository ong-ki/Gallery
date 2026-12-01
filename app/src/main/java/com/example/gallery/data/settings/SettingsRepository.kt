package com.example.gallery.data.settings

import android.app.UiModeManager
import android.content.Context
import android.os.Build
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.gallery.di.AppScope
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

enum class ThemeMode { SYSTEM, LIGHT, DARK }

private val Context.settingsStore by preferencesDataStore("settings")
private val THEME = stringPreferencesKey("theme_mode")

@Singleton
class SettingsRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    @AppScope private val scope: CoroutineScope,
) {
    private fun parse(v: String?) = ThemeMode.entries.firstOrNull { it.name == v } ?: ThemeMode.SYSTEM

    /** Read once synchronously (tiny file) so the first frame already uses the right theme. */
    private val initial: ThemeMode = runBlocking { parse(context.settingsStore.data.first()[THEME]) }

    val themeMode: StateFlow<ThemeMode> = context.settingsStore.data
        .map { parse(it[THEME]) }
        .stateIn(scope, SharingStarted.Eagerly, initial)

    fun setThemeMode(mode: ThemeMode) {
        applyAppNightMode(mode)
        scope.launch { context.settingsStore.edit { it[THEME] = mode.name } }
    }

    /**
     * Android 12+: per-app night mode, so the system splash screen (drawn before the app runs)
     * also uses the chosen light/dark variant.
     */
    private fun applyAppNightMode(mode: ThemeMode) {
        if (Build.VERSION.SDK_INT < 31) return
        val ui = context.getSystemService(UiModeManager::class.java) ?: return
        ui.setApplicationNightMode(
            when (mode) {
                ThemeMode.SYSTEM -> UiModeManager.MODE_NIGHT_AUTO
                ThemeMode.LIGHT -> UiModeManager.MODE_NIGHT_NO
                ThemeMode.DARK -> UiModeManager.MODE_NIGHT_YES
            },
        )
    }
}
