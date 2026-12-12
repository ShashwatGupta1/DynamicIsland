package com.shashwat.island.core

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Process-wide hub. Services publish activities here; the overlay UI observes [activities].
 * Transient activities expire on their own; persistent ones stay until [remove] is called.
 */
object IslandBus {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val timers = HashMap<String, Job>()

    private val _all = MutableStateFlow<List<IslandActivity>>(emptyList())
    private val _sorted = MutableStateFlow<List<IslandActivity>>(emptyList())

    /** Sorted by priority, then most recent first. */
    val activities: StateFlow<List<IslandActivity>> = _sorted.asStateFlow()

    /** Categories the user switched off in settings. */
    @Volatile var disabledKinds: Set<EventKind> = emptySet()

    fun post(activity: IslandActivity) {
        if (activity.kind in disabledKinds) return
        _all.update { list -> list.filterNot { it.key == activity.key } + activity }
        publish()
        timers.remove(activity.key)?.cancel()
        if (!activity.persistent) {
            timers[activity.key] = scope.launch {
                delay(activity.ttlMs)
                remove(activity.key)
            }
        }
    }

    fun remove(key: String) {
        timers.remove(key)?.cancel()
        _all.update { list -> list.filterNot { it.key == key } }
        publish()
    }

    fun clear() {
        timers.values.forEach { it.cancel() }
        timers.clear()
        _all.value = emptyList()
        publish()
    }

    private fun publish() {
        _sorted.value = _all.value.sortedWith(
            compareByDescending<IslandActivity> { it.priority.weight }
                .thenByDescending { it.createdAt }
        )
    }
}
