package com.example.ui.components

import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.example.domain.model.AppLanguage
import java.util.Locale

/**
 * Dynamically provides localized Resources and LTR/RTL LayoutDirection
 * when the user switches between English, Arabic, and System Default inside Settings.
 */
@Composable
fun ProvideAppLocale(
    language: AppLanguage,
    content: @Composable (isArabic: Boolean) -> Unit,
) {
    val baseContext = LocalContext.current
    val systemLocale = remember {
        Locale.getDefault()
    }

    val targetLocale = remember(language, systemLocale) {
        when (language) {
            AppLanguage.ENGLISH -> Locale.forLanguageTag("en")
            AppLanguage.ARABIC -> Locale.forLanguageTag("ar")
            AppLanguage.SYSTEM -> systemLocale
        }
    }

    val isArabic = targetLocale.language.startsWith("ar", ignoreCase = true)
    val layoutDirection = if (isArabic) LayoutDirection.Rtl else LayoutDirection.Ltr

    val localizedContext = remember(baseContext, targetLocale) {
        val config = Configuration(baseContext.resources.configuration).apply {
            setLocale(targetLocale)
            setLayoutDirection(targetLocale)
        }
        val wrapped = baseContext.createConfigurationContext(config)
        LocalizedContextWrapper(baseContext, wrapped)
    }

    CompositionLocalProvider(
        LocalContext provides localizedContext,
        LocalLayoutDirection provides layoutDirection,
    ) {
        content(isArabic)
    }
}

/**
 * Keeps Activity context accessible via ContextWrapper traversal while serving localized resources.
 */
private class LocalizedContextWrapper(
    base: Context,
    private val localized: Context,
) : ContextWrapper(base) {
    override fun getResources() = localized.resources
    override fun getAssets() = localized.assets
}
