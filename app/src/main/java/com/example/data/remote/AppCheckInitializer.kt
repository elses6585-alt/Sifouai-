package com.example.data.remote

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory

private const val TAG = "AppCheckInit"

private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val APP_CHECK_META_PREFS = "sifo_app_check_meta"
private const val KEY_INTENT_DEBUG_TOKEN_SAVED = "intent_debug_token_saved"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"

/**
 * Configures Firebase App Check before any UI rendering or Firebase AI Logic call.
 * Must be invoked from MainActivity.onCreate() with the launch Intent.
 * - Uses DebugAppCheckProviderFactory when FIREBASE_APPCHECK_DEBUG_TOKEN is supplied (AI Studio / dev).
 * - Uses RecaptchaAppCheckProviderFactory when running standalone on a real device with recaptcha_site_key.
 * Catches Throwable so missing google-services.json or Play Services quirks never crash launch.
 */
fun configureAppCheck(context: Context, intent: Intent?) {
    try {
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }
        val apps = FirebaseApp.getApps(context)
        if (apps.isEmpty()) {
            Log.w(TAG, "FirebaseApp could not be initialized; skipping App Check setup.")
            return
        }

        val persistenceKey = apps.first().persistenceKey
        val debugStorePrefs = context.getSharedPreferences(
            "$DEBUG_STORE_PREFIX$persistenceKey",
            Context.MODE_PRIVATE
        )
        val metaPrefs = context.getSharedPreferences(APP_CHECK_META_PREFS, Context.MODE_PRIVATE)

        if (BuildConfig.DEBUG) {
            val debugToken = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)
            if (!debugToken.isNullOrEmpty()) {
                // Synchronous commit() ensures the secret exists before DebugAppCheckProviderFactory reads it.
                debugStorePrefs.edit()
                    .putString(DEBUG_SECRET_KEY, debugToken)
                    .commit()
                metaPrefs.edit()
                    .putBoolean(KEY_INTENT_DEBUG_TOKEN_SAVED, true)
                    .commit()
                Log.d(TAG, "App Check debug secret configured from launch Intent.")
                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                    DebugAppCheckProviderFactory.getInstance()
                )
                Log.d(TAG, "DebugAppCheckProviderFactory installed.")
                return
            }

            val hasSavedIntentToken = metaPrefs.getBoolean(KEY_INTENT_DEBUG_TOKEN_SAVED, false) &&
                !debugStorePrefs.getString(DEBUG_SECRET_KEY, null).isNullOrBlank()
            if (hasSavedIntentToken) {
                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                    DebugAppCheckProviderFactory.getInstance()
                )
                Log.d(TAG, "DebugAppCheckProviderFactory installed using persisted Intent token.")
                return
            }

            // Standalone debug APK (e.g. built via GitHub Actions and installed directly on a phone):
            // prefer reCAPTCHA Enterprise when configured so Firebase App Check passes without needing ADB/Logcat debug token registration.
            if (installRecaptchaProvider(context)) {
                return
            }

            Log.w(TAG, "No Intent debug token and no recaptcha_site_key found; falling back to DebugAppCheckProviderFactory.")
            FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                DebugAppCheckProviderFactory.getInstance()
            )
            Log.d(TAG, "DebugAppCheckProviderFactory installed.")
        } else {
            installRecaptchaProvider(context)
        }
    } catch (t: Throwable) {
        Log.e(TAG, "Failed to initialize Firebase App Check (${t.javaClass.simpleName})", t)
    }
}

private fun installRecaptchaProvider(context: Context): Boolean {
    val resId = context.resources.getIdentifier(
        RECAPTCHA_SITE_KEY_RES,
        "string",
        context.packageName
    )
    if (resId == 0) {
        Log.e(TAG, "recaptcha_site_key string resource not found.")
        return false
    }
    val siteKey = context.getString(resId)
    if (siteKey.isBlank()) {
        Log.e(TAG, "recaptcha_site_key resource string is blank.")
        return false
    }
    FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
        RecaptchaAppCheckProviderFactory.getInstance(siteKey)
    )
    Log.d(TAG, "RecaptchaAppCheckProviderFactory installed.")
    return true
}
