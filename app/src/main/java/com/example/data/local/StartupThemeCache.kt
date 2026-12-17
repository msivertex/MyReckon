package com.example.data.local

import android.content.Context
import android.content.res.Configuration
import androidx.compose.ui.graphics.toArgb
import com.example.data.model.AppColourTheme
import com.example.data.model.AppThemeMode
import com.example.localization.AppLanguage
import com.example.ui.theme.resolveThemeCanvasColor

/**
 * Lightweight synchronous startup mirror of the user's active theme and language preferences.
 *
 * Because Jetpack DataStore loads asynchronously, reading this small SharedPreferences cache
 * inside [android.app.Activity.onCreate] and [com.example.ui.viewmodel.MainViewModel] ensures the
 * very first Activity window frame and Compose frame 0 match the active Dark/Light theme, colour
 * tint, and language with zero white flash, grey-to-white tone shift, or layout blink.
 */
data class StartupThemeSnapshot(
    val themeMode: AppThemeMode = AppThemeMode.LIGHT,
    val colourTheme: AppColourTheme = AppColourTheme.SKY_CYAN,
    val customThemeColorArgb: Long = 0xFF0284C7L,
    val language: AppLanguage = AppLanguage.EN,
    val hasSavedSnapshot: Boolean = false
) {
    fun resolveIsDark(isSystemDark: Boolean): Boolean = when (themeMode) {
        AppThemeMode.AUTO -> isSystemDark
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
    }

    fun resolveCanvasArgb(isSystemDark: Boolean): Int {
        val dark = resolveIsDark(isSystemDark)
        return resolveThemeCanvasColor(
            darkTheme = dark,
            colourTheme = colourTheme,
            customThemeColorArgb = customThemeColorArgb
        ).toArgb()
    }
}

object StartupThemeCache {
    private const val PREFS_NAME = "amar_hisab_startup_theme"
    private const val KEY_THEME_MODE = "theme_mode"
    private const val KEY_COLOUR_THEME = "colour_theme"
    private const val KEY_CUSTOM_COLOR_ARGB = "custom_theme_color_argb"
    private const val KEY_LANGUAGE = "language"
    private const val KEY_HAS_SNAPSHOT = "has_snapshot"
    private const val DEFAULT_CUSTOM_COLOR_ARGB = 0xFF0284C7L

    fun isSystemDark(context: Context): Boolean {
        val nightFlags = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        return nightFlags == Configuration.UI_MODE_NIGHT_YES
    }

    fun read(context: Context): StartupThemeSnapshot {
        val sp = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val hasSnapshot = sp.getBoolean(KEY_HAS_SNAPSHOT, false)
        val themeMode = sp.getString(KEY_THEME_MODE, null)?.let { raw ->
            runCatching { AppThemeMode.valueOf(raw) }.getOrNull()
        } ?: AppThemeMode.LIGHT
        val colourTheme = sp.getString(KEY_COLOUR_THEME, null)?.let { raw ->
            runCatching { AppColourTheme.valueOf(raw) }.getOrNull()
        } ?: AppColourTheme.SKY_CYAN
        val customColor = sp.getLong(KEY_CUSTOM_COLOR_ARGB, DEFAULT_CUSTOM_COLOR_ARGB)
        val language = AppLanguage.fromCode(sp.getString(KEY_LANGUAGE, null))
        return StartupThemeSnapshot(
            themeMode = themeMode,
            colourTheme = colourTheme,
            customThemeColorArgb = customColor,
            language = language,
            hasSavedSnapshot = hasSnapshot
        )
    }

    fun seedInitialPrefs(context: Context): UserPrefs {
        val snapshot = read(context)
        return UserPrefs(
            language = snapshot.language,
            isDarkTheme = snapshot.themeMode == AppThemeMode.DARK,
            themeMode = snapshot.themeMode,
            colourTheme = snapshot.colourTheme,
            customThemeColorArgb = snapshot.customThemeColorArgb
        )
    }

    fun writeThemeMode(context: Context, mode: AppThemeMode) {
        val sp = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        sp.edit()
            .putString(KEY_THEME_MODE, mode.name)
            .putBoolean(KEY_HAS_SNAPSHOT, true)
            .apply()
    }

    fun writeColourTheme(context: Context, theme: AppColourTheme) {
        val sp = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        sp.edit()
            .putString(KEY_COLOUR_THEME, theme.name)
            .putBoolean(KEY_HAS_SNAPSHOT, true)
            .apply()
    }

    fun writeCustomThemeColor(context: Context, colorArgb: Long) {
        val opaque = colorArgb or 0xFF000000L
        val sp = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        sp.edit()
            .putLong(KEY_CUSTOM_COLOR_ARGB, opaque)
            .putString(KEY_COLOUR_THEME, AppColourTheme.CUSTOM.name)
            .putBoolean(KEY_HAS_SNAPSHOT, true)
            .apply()
    }

    fun writeLanguage(context: Context, language: AppLanguage) {
        val sp = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        sp.edit()
            .putString(KEY_LANGUAGE, language.code)
            .putBoolean(KEY_HAS_SNAPSHOT, true)
            .apply()
    }

    fun syncFromPrefs(context: Context, prefs: UserPrefs) {
        val sp = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val same = sp.getBoolean(KEY_HAS_SNAPSHOT, false) &&
            sp.getString(KEY_THEME_MODE, null) == prefs.themeMode.name &&
            sp.getString(KEY_COLOUR_THEME, null) == prefs.colourTheme.name &&
            sp.getLong(KEY_CUSTOM_COLOR_ARGB, DEFAULT_CUSTOM_COLOR_ARGB) == prefs.customThemeColorArgb &&
            sp.getString(KEY_LANGUAGE, null) == prefs.language.code
        if (same) return

        sp.edit()
            .putString(KEY_THEME_MODE, prefs.themeMode.name)
            .putString(KEY_COLOUR_THEME, prefs.colourTheme.name)
            .putLong(KEY_CUSTOM_COLOR_ARGB, prefs.customThemeColorArgb)
            .putString(KEY_LANGUAGE, prefs.language.code)
            .putBoolean(KEY_HAS_SNAPSHOT, true)
            .apply()
    }

    fun clearForTests(context: Context) {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
    }
}
