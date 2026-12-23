package com.example.utils

import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.content.res.Resources
import android.os.LocaleList
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import com.example.domain.model.AppLanguage
import java.util.Locale

private class LocalizedContextWrapper(
    base: Context,
    private val localizedResources: Resources
) : ContextWrapper(base) {
    override fun getResources(): Resources = localizedResources
}

object LocaleHelper {

    fun resolveLocale(language: AppLanguage): Locale {
        return when (language) {
            AppLanguage.EN -> Locale.forLanguageTag("en")
            AppLanguage.KM -> Locale.forLanguageTag("km")
            AppLanguage.SYSTEM -> {
                val systemLocales = Resources.getSystem().configuration.locales
                if (!systemLocales.isEmpty) systemLocales[0] else Locale.getDefault()
            }
        }
    }

    fun applyLanguage(language: AppLanguage) {
        // Update default JVM locale for date/currency formatters without calling
        // AppCompatDelegate.setApplicationLocales(), which destroys and recreates MainActivity
        // and causes a black screen flash/stall. Compose ProvideAppLocale applies resources live.
        Locale.setDefault(resolveLocale(language))
    }

    fun createLocalizedConfiguration(
        baseConfig: Configuration,
        language: AppLanguage
    ): Configuration {
        val targetLocale = resolveLocale(language)
        return Configuration(baseConfig).apply {
            setLocale(targetLocale)
            setLocales(LocaleList(targetLocale))
        }
    }

    fun createLocalizedContext(baseContext: Context, language: AppLanguage): Context {
        val config = createLocalizedConfiguration(baseContext.resources.configuration, language)
        val localizedResources = baseContext.createConfigurationContext(config).resources
        return LocalizedContextWrapper(baseContext, localizedResources)
    }

    @Composable
    fun ProvideAppLocale(
        language: AppLanguage,
        content: @Composable () -> Unit
    ) {
        val baseContext = LocalContext.current
        val baseConfig = LocalConfiguration.current
        val targetLocale = remember(language, baseConfig) { resolveLocale(language) }

        SideEffect {
            if (Locale.getDefault() != targetLocale) {
                Locale.setDefault(targetLocale)
            }
        }

        val localizedConfig = remember(baseConfig, targetLocale) {
            Configuration(baseConfig).apply {
                setLocale(targetLocale)
                setLocales(LocaleList(targetLocale))
            }
        }
        val localizedContext = remember(baseContext, localizedConfig, targetLocale) {
            val localizedResources = baseContext.createConfigurationContext(localizedConfig).resources
            LocalizedContextWrapper(baseContext, localizedResources)
        }

        CompositionLocalProvider(
            LocalConfiguration provides localizedConfig,
            LocalContext provides localizedContext
        ) {
            content()
        }
    }
}
