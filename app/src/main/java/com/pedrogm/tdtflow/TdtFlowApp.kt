package com.pedrogm.tdtflow

import android.app.Application
import android.os.Build
import android.os.Handler
import android.os.Looper
import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.crashlytics.FirebaseCrashlytics
import com.pedrogm.tdtflow.analytics.AnrWatchdog
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class TdtFlowApp : Application() {

    override fun onCreate() {
        super.onCreate()
        // Keep debug sessions out of production dashboards.
        FirebaseCrashlytics.getInstance().isCrashlyticsCollectionEnabled = !BuildConfig.DEBUG
        FirebaseAnalytics.getInstance(this).setAnalyticsCollectionEnabled(!BuildConfig.DEBUG)
        watchAnrsOnOldAndroid()
    }

    /** Crashlytics solo recoge los ANR desde Android 11; muchas TV llevan versiones anteriores. */
    private fun watchAnrsOnOldAndroid() {
        if (BuildConfig.DEBUG || Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) return
        val mainLooper = Looper.getMainLooper()
        AnrWatchdog(
            mainThread = mainLooper.thread,
            postToMain = { Handler(mainLooper).post(it) },
            onAnr = FirebaseCrashlytics.getInstance()::recordException
        ).start()
    }
}
