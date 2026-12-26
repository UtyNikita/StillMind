package com.stillmind.app.util

import android.app.LocaleManager
import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import android.os.LocaleList
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import com.stillmind.app.domain.AppLanguage
import java.util.Locale

object AppLocale {
    private const val PREFS_NAME = "stillmind_app_locale"
    private const val KEY_LANGUAGE = "app_language"
    private const val SYSTEM_VALUE = "system"

    @Volatile
    private var cachedLanguage: AppLanguage? = null

    fun attach(context: Context) {
        cachedLanguage = readPersisted(context) ?: languageFromPlatform(context)
    }

    fun current(context: Context? = null): AppLanguage {
        if (context != null) {
            readPersisted(context)?.let { persisted ->
                cachedLanguage = persisted
                return persisted
            }
            val resolved = languageFromPlatform(context)
            cachedLanguage = resolved
            if (resolved != AppLanguage.SYSTEM) {
                persist(context, resolved)
            }
            return resolved
        }
        return cachedLanguage ?: languageFromDelegate()
    }

    fun apply(language: AppLanguage, context: Context) {
        cachedLanguage = language
        persist(context, language)
        applyPlatformLocales(language, context)
        Locale.setDefault(language.resolveLocale(systemLocale()))
    }

    fun wrap(base: Context): Context {
        val language = current(base)
        val locale = language.resolveLocale(systemLocale())
        val config = Configuration(base.resources.configuration)
        config.setLocale(locale)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            config.setLocales(LocaleList(locale))
        }
        Locale.setDefault(locale)
        return base.createConfigurationContext(config)
    }

    fun localizedContext(base: Context): Context = AppLocaleContext(base.applicationContext ?: base)

    fun systemLocale(): Locale {
        val system = Resources.getSystem().configuration
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            system.locales[0] ?: Locale.getDefault()
        } else {
            @Suppress("DEPRECATION")
            system.locale ?: Locale.getDefault()
        }
    }

    private fun persist(context: Context, language: AppLanguage) {
        prefs(context).edit()
            .putString(KEY_LANGUAGE, language.languageTag ?: SYSTEM_VALUE)
            .apply()
    }

    private fun readPersisted(context: Context): AppLanguage? {
        val raw = prefs(context).getString(KEY_LANGUAGE, null) ?: return null
        if (raw == SYSTEM_VALUE) return AppLanguage.SYSTEM
        return AppLanguage.fromLanguageTags(raw)
    }

    private fun languageFromPlatform(context: Context): AppLanguage {
        val fromDelegate = languageFromDelegate()
        if (fromDelegate != AppLanguage.SYSTEM) return fromDelegate
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val tags = context.getSystemService(LocaleManager::class.java)
                ?.applicationLocales
                ?.toLanguageTags()
            val fromManager = AppLanguage.fromLanguageTags(tags)
            if (fromManager != AppLanguage.SYSTEM) return fromManager
        }
        return AppLanguage.SYSTEM
    }

    private fun languageFromDelegate(): AppLanguage =
        AppLanguage.fromLanguageTags(AppCompatDelegate.getApplicationLocales().toLanguageTags())

    private fun applyPlatformLocales(language: AppLanguage, context: Context) {
        val locales = if (language.languageTag == null) {
            LocaleListCompat.getEmptyLocaleList()
        } else {
            LocaleListCompat.forLanguageTags(language.languageTag)
        }
        AppCompatDelegate.setApplicationLocales(locales)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val localeManager = context.getSystemService(LocaleManager::class.java) ?: return
            localeManager.applicationLocales = if (language.languageTag == null) {
                LocaleList.getEmptyLocaleList()
            } else {
                LocaleList.forLanguageTags(language.languageTag)
            }
        }
    }

    private fun prefs(context: Context) =
        (context.applicationContext ?: context).getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}

internal class AppLocaleContext(base: Context) : ContextWrapper(base) {
    override fun getResources(): Resources = AppLocale.wrap(baseContext).resources

    override fun getAssets() = resources.assets

    override fun createConfigurationContext(overrideConfiguration: Configuration): Context {
        return AppLocale.wrap(super.createConfigurationContext(overrideConfiguration))
    }
}

fun Context.withAppLanguage(): Context = AppLocale.wrap(this)
