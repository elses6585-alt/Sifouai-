package com.example

import android.app.Application
import android.content.Context
import android.util.Log
import com.example.di.AppContainer

private const val CRASH_PREFS = "sifo_diagnostics"
private const val KEY_LAST_CRASH = "last_crash_summary"

/**
 * Application class holding the shared dependency container.
 * Also stores a compact, privacy-safe technical summary (exception class, message, top frame)
 * if an uncaught exception occurs so startup issues can be diagnosed without ADB.
 * Never logs user messages or secrets.
 */
class SifoApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        installCrashRecorder()
        container = AppContainer(this)
    }

    private fun installCrashRecorder() {
        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                val summary = formatSafeCrashSummary(throwable)
                getSharedPreferences(CRASH_PREFS, Context.MODE_PRIVATE)
                    .edit()
                    .putString(KEY_LAST_CRASH, summary)
                    .commit()
                Log.e("SifoCrashRecorder", "Recorded crash: $summary")
            } catch (_: Throwable) {
                // Never interfere with default crash handling
            }
            previousHandler?.uncaughtException(thread, throwable)
        }
    }

    fun consumeLastCrashSummary(): String? {
        return try {
            val prefs = getSharedPreferences(CRASH_PREFS, Context.MODE_PRIVATE)
            val saved = prefs.getString(KEY_LAST_CRASH, null)
            if (!saved.isNullOrBlank()) {
                saved
            } else {
                null
            }
        } catch (_: Throwable) {
            null
        }
    }

    fun clearLastCrashSummary() {
        try {
            getSharedPreferences(CRASH_PREFS, Context.MODE_PRIVATE)
                .edit()
                .remove(KEY_LAST_CRASH)
                .apply()
        } catch (_: Throwable) {
        }
    }

    private fun formatSafeCrashSummary(throwable: Throwable): String {
        val root = generateSequence(throwable) { it.cause }.lastOrNull() ?: throwable
        val topFrame = root.stackTrace.firstOrNull { it.className.startsWith("com.example") }
            ?: root.stackTrace.firstOrNull()
        val safeMsg = root.message.orEmpty()
            .replace(Regex("AIza[0-9A-Za-z_-]+"), "[REDACTED]")
            .take(220)
        val location = topFrame?.let { "${it.className}.${it.methodName}:${it.lineNumber}" }.orEmpty()
        return buildString {
            append(root.javaClass.simpleName)
            if (safeMsg.isNotBlank()) {
                append(": ")
                append(safeMsg)
            }
            if (location.isNotBlank()) {
                append("\n@ ")
                append(location)
            }
        }
    }
}
