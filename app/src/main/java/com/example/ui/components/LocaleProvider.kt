package com.example.ui.components

import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.content.res.Resources
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.example.domain.model.AppLanguage
import java.util.Locale

/**
 * Dynamically provides localized Resources, Configuration, and LTR/RTL LayoutDirection
 * when the user switches between English, Arabic, and System Default inside Settings.
 * Falls back safely to the base Activity context if a vendor ROM rejects configuration cloning.
 */
@Composable
fun ProvideAppLocale(
    language: AppLanguage,
    content: @Composable (isArabic: Boolean) -> Unit,
) {
    val baseContext = LocalContext.current
    val baseConfig = LocalConfiguration.current
    val systemLocale = remember { Locale.getDefault() }

    val targetLocale = remember(language, systemLocale) {
        when (language) {
            AppLanguage.ENGLISH -> Locale.forLanguageTag("en")
            AppLanguage.ARABIC -> Locale.forLanguageTag("ar")
            AppLanguage.SYSTEM -> systemLocale
        }
    }

    val isArabic = targetLocale.language.startsWith("ar", ignoreCase = true)
    val layoutDirection = if (isArabic) LayoutDirection.Rtl else LayoutDirection.Ltr

    // Only wrap when the user explicitly selects a non-system language to avoid extra overhead.
    val localizedPair = remember(baseContext, targetLocale, language) {
        if (language == AppLanguage.SYSTEM) {
            null
        } else {
            runCatching {
                val config = Configuration(baseConfig).apply {
                    setLocale(targetLocale)
                    setLayoutDirection(targetLocale)
                }
                val wrappedRes = baseContext.createConfigurationContext(config).resources
                LocalizedContextWrapper(baseContext, wrappedRes) to config
            }.getOrNull()
        }
    }

    val effectiveContext = localizedPair?.first ?: baseContext
    val effectiveConfig = localizedPair?.second ?: baseConfig

    CompositionLocalProvider(
        LocalContext provides effectiveContext,
        LocalConfiguration provides effectiveConfig,
        LocalLayoutDirection provides layoutDirection,
    ) {
        content(isArabic)
    }
}

/**
 * Preserves full Activity base context identity (for dialogs, menus, IME, clipboard)
 * while supplying localized Resources for Compose string lookups.
 */
private class LocalizedContextWrapper(
    base: Context,
    private val localizedResources: Resources,
) : ContextWrapper(base) {
    override fun getResources(): Resources = localizedResources
}
