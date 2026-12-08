package io.github.cosmf.tremor

import android.app.Application

/** Builds the dependency container before any screen is shown. Declared in the manifest. */
class TremorApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        AppContainer.init(this)
    }
}
