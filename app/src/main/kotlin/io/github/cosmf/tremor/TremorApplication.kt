package io.github.cosmf.tremor

import android.app.Application

/**
 * Builds the dependency container before any screen is shown, and makes sure the periodic background
 * sync is scheduled (idempotent: one unique schedule however often the app starts). Declared in the
 * manifest.
 */
class TremorApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        AppContainer.init(this)
        AppContainer.syncScheduler.schedulePeriodicSync()
    }
}
