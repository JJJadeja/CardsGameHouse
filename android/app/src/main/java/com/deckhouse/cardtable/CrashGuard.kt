package com.deckhouse.cardtable

import android.content.Context
import android.os.Build
import android.util.Log
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object CrashGuard {
    private const val PREFS_NAME = "club_regale_crash_guard"
    private const val KEY_LAST_CRASH = "last_crash_trace"
    private const val MAX_TRACE_CHARS = 12_000

    @Volatile
    private var installed = false

    @Volatile
    private var currentScreenContext: String = "LOBBY"

    fun setContext(contextLabel: String) {
        currentScreenContext = contextLabel
    }

    fun install(context: Context) {
        if (installed) return
        synchronized(this) {
            if (installed) return
            val appContext = context.applicationContext
            val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
            Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
                runCatching {
                    val time = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
                    val version = runCatching {
                        val pkg = appContext.packageManager.getPackageInfo(appContext.packageName, 0)
                        "${pkg.versionName ?: "?"} (${pkg.longVersionCodeSafe()})"
                    }.getOrDefault("?")
                    val header = buildString {
                        appendLine("Club Regale Crash Report")
                        appendLine("Time: $time")
                        appendLine("Version: $version")
                        appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL}")
                        appendLine("Android: ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
                        appendLine("Screen: $currentScreenContext")
                        appendLine("Thread: ${thread.name}")
                        appendLine()
                    }
                    val fullTrace = (header + Log.getStackTraceString(throwable)).take(MAX_TRACE_CHARS)
                    appContext
                        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                        .edit()
                        .putString(KEY_LAST_CRASH, fullTrace)
                        .commit()
                }
                previousHandler?.uncaughtException(thread, throwable)
            }
            installed = true
        }
    }

    fun readSavedCrash(context: Context): String? =
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_LAST_CRASH, null)
            ?.takeIf { it.isNotBlank() }

    fun clearSavedCrash(context: Context) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_LAST_CRASH)
            .apply()
    }

    @Suppress("DEPRECATION")
    private fun android.content.pm.PackageInfo.longVersionCodeSafe(): Long =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) longVersionCode else versionCode.toLong()
}
