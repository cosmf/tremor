package io.github.cosmf.tremor

import android.content.Context
import io.github.cosmf.tremor.data.OfflineFirstQuakeRepository
import io.github.cosmf.tremor.data.QuakeRepository
import io.github.cosmf.tremor.data.local.TremorDatabase
import io.github.cosmf.tremor.data.remote.Network

/**
 * A tiny hand-wired dependency container (a service locator), built once when the app starts: Room
 * needs a Context to open the database, and the repository needs the DAO and the API.
 * Lab 8 replaces it with Hilt. `internal set` is a test seam: instrumented tests swap in fakes.
 */
object AppContainer {
    lateinit var repository: QuakeRepository
        internal set

    fun init(context: Context) {
        if (::repository.isInitialized) return
        val database = TremorDatabase.build(context)
        repository = OfflineFirstQuakeRepository(dao = database.dao(), api = Network.emscApi)
    }
}
