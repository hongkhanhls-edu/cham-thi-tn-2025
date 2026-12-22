package com.chamthi.tn2025.util

import android.content.Context

object CrashHandler : Thread.UncaughtExceptionHandler {

    private var defaultHandler: Thread.UncaughtExceptionHandler? = null

    fun init(@Suppress("UNUSED_PARAMETER") context: Context) {
        defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler(this)
    }

    override fun uncaughtException(thread: Thread, throwable: Throwable) {
        try {
            AppLogger.logError("SẬP ỨNG DỤNG (CRASH) [${thread.name}]", throwable)
        } catch (_: Throwable) {
        }
        defaultHandler?.uncaughtException(thread, throwable)
    }
}
