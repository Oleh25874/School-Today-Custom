package com.schooltoday.app.data.settings

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.schooltoday.app.ui.theme.AppDesignStyle
import com.schooltoday.app.ui.theme.AppThemeMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

private val Context.designDataStore: DataStore<Preferences> by preferencesDataStore(name = "design_settings")

@Immutable
data class DesignSettingsState(
    val style: AppDesignStyle = AppDesignStyle.CLASSIC,
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val accentColorArgb: Long? = null,
    val useDynamicColor: Boolean = false,
)

/**
 * Реактивне сховище стилю (CLASSIC / EDITORIAL / LIQUID_GLASS) та теми (SYSTEM / LIGHT / DARK)
 * на базі DataStore Preferences для миттєвого перемикання без перезапуску Activity.
 */
class DesignSettingsStore(context: Context) {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _state = MutableStateFlow(DesignSettingsState())
    val state: StateFlow<DesignSettingsState> = _state.asStateFlow()

    init {
        scope.launch {
            appContext.designDataStore.data
                .map { prefs ->
                    val style = prefs[KEY_STYLE]?.let { name ->
                        runCatching { AppDesignStyle.valueOf(name) }.getOrNull()
                    } ?: AppDesignStyle.CLASSIC
                    val mode = prefs[KEY_THEME]?.let { name ->
                        runCatching { AppThemeMode.valueOf(name) }.getOrNull()
                    } ?: AppThemeMode.SYSTEM
                    val accent = prefs[KEY_ACCENT_ARGB]
                    val dynamic = prefs[KEY_DYNAMIC_COLOR] ?: false
                    DesignSettingsState(
                        style = style,
                        themeMode = mode,
                        accentColorArgb = accent,
                        useDynamicColor = dynamic,
                    )
                }
                .collect { loaded ->
                    _state.value = loaded
                }
        }
    }

    fun setStyle(style: AppDesignStyle) {
        _state.value = _state.value.copy(style = style)
        scope.launch {
            appContext.designDataStore.edit { prefs ->
                prefs[KEY_STYLE] = style.name
            }
        }
    }

    fun setThemeMode(mode: AppThemeMode) {
        _state.value = _state.value.copy(themeMode = mode)
        scope.launch {
            appContext.designDataStore.edit { prefs ->
                prefs[KEY_THEME] = mode.name
            }
        }
    }

    fun setAccentColor(argb: Long?) {
        _state.value = _state.value.copy(accentColorArgb = argb, useDynamicColor = false)
        scope.launch {
            appContext.designDataStore.edit { prefs ->
                if (argb == null) {
                    prefs.remove(KEY_ACCENT_ARGB)
                } else {
                    prefs[KEY_ACCENT_ARGB] = argb
                }
                prefs[KEY_DYNAMIC_COLOR] = false
            }
        }
    }

    fun setUseDynamicColor(enabled: Boolean) {
        _state.value = _state.value.copy(useDynamicColor = enabled)
        scope.launch {
            appContext.designDataStore.edit { prefs ->
                prefs[KEY_DYNAMIC_COLOR] = enabled
            }
        }
    }

    private companion object {
        val KEY_STYLE = stringPreferencesKey("design_style")
        val KEY_THEME = stringPreferencesKey("theme_mode")
        val KEY_ACCENT_ARGB = longPreferencesKey("accent_color_argb")
        val KEY_DYNAMIC_COLOR = booleanPreferencesKey("use_dynamic_color")
    }
}
