package io.github.cosmf.tremor

import io.github.cosmf.tremor.data.InMemoryQuakeRepository
import io.github.cosmf.tremor.data.QuakeRepository
import io.github.cosmf.tremor.data.remote.Network

/**
 * A tiny hand-wired dependency container (a service locator), built once when the app starts.
 * Lab 8 replaces it with Hilt. `internal set` is a test seam: instrumented tests swap in fakes.
 */
object AppContainer {
    lateinit var repository: QuakeRepository
        internal set

    fun init() {
        if (::repository.isInitialized) return
        repository = InMemoryQuakeRepository(api = Network.emscApi)
    }
}
