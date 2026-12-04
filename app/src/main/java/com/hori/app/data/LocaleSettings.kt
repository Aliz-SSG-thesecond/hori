package com.hori.app.data

import android.content.Context
import android.content.res.Configuration
import java.util.Locale

/** The languages Hori ships, plus "follow the device". */
enum class AppLanguage(val tag: String?) {
    SYSTEM(null),
    ENGLISH("en"),
    PERSIAN("fa"),
    ;

    companion object {
        fun fromTag(tag: String?): AppLanguage =
            values().firstOrNull { it.tag == tag } ?: SYSTEM
    }
}

/**
 * Persisted language choice. Read synchronously in
 * [android.app.Activity.attachBaseContext], before any coroutine exists, so it
 * deliberately uses SharedPreferences instead of the async DataStore that holds
 * the rest of the app's state.
 */
object LocaleSettings {
    private const val PREFS = "hori_language"
    private const val KEY = "language"

    fun selected(context: Context): AppLanguage {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return AppLanguage.fromTag(prefs.getString(KEY, null))
    }

    fun setSelected(context: Context, language: AppLanguage) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY, language.tag)
            .apply()
    }

    /** Returns [base] configured for the chosen language, or unchanged for SYSTEM. */
    fun wrap(base: Context): Context {
        val tag = selected(base).tag ?: return base
        val configuration = Configuration(base.resources.configuration)
        configuration.setLocale(Locale.forLanguageTag(tag))
        return base.createConfigurationContext(configuration)
    }
}
