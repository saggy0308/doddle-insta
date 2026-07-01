package com.doodle

import android.app.Application
import android.content.pm.ApplicationInfo
import com.doodle.feature.overlay.OverlayHost
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import timber.log.Timber
import javax.inject.Inject

@HiltAndroidApp
class DoodleApp : Application() {

    @Inject lateinit var overlayHost: OverlayHost

    @Inject lateinit var appScope: CoroutineScope

    override fun onCreate() {
        super.onCreate()
        if (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0) {
            Timber.plant(Timber.DebugTree())
        }
        // Observe session state for the process lifetime and drive the overlay.
        overlayHost.attach(appScope)
    }
}
