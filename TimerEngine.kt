package com.shashwat.island.services

import android.os.SystemClock
import com.shashwat.island.core.EventKind
import com.shashwat.island.core.IslandActivity
import com.shashwat.island.core.IslandBus
import com.shashwat.island.core.Priority
import com.shashwat.island.ui.fmtTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class TimerItem(
    val id: Int,
    val label: String,
    val isStopwatch: Boolean,
    val totalMs: Long,                 // countdown length (0 for stopwatch)
    val running: Boolean,
    val baseElapsed: Long,             // ms accumulated before the current run
    val startedAt: Long,               // SystemClock.elapsedRealtime() when current run began
    val laps: List<Long> = emptyList(),
    val finished: Boolean = false
)

/**
 * All timing uses elapsedRealtime, so it is immune to wall-clock changes and keeps counting while
 * the app is in the background as long as the island service (foreground) is alive. Completion is
 * checked by a single ticker that runs only while at least one timer is running.
 */
object TimerEngine {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _timers = MutableStateFlow<List<TimerItem>>(emptyList())
    val timers: StateFlow<List<TimerItem>> = _timers.asStateFlow()
    private var nextId = 1
    private var ticker: Job? = null

    private fun elapsed(t: TimerItem, now: Long) = t.baseElapsed + if (t.running) now - t.startedAt else 0L

    fun display(t: TimerItem, now: Long): String {
        val e = elapsed(t, now)
        return if (t.isStopwatch) fmtTime(e, true) else if (t.finished) "00:00" else fmtTime(t.totalMs - e)
    }

    fun addTimer(ms: Long, label: String) {
        val t = TimerItem(nextId++, label, false, ms, true, 0, SystemClock.elapsedRealtime())
        _timers.value = _timers.value + t; ensureTicker(); publish()
    }

    fun addStopwatch() {
        val t = TimerItem(nextId++, "Stopwatch", true, 0, true, 0, SystemClock.elapsedRealtime())
        _timers.value = _timers.value + t; ensureTicker(); publish()
    }

    fun toggle(id: Int) = mutate(id) { t ->
        val now = SystemClock.elapsedRealtime()
        if (t.running) t.copy(running = false, baseElapsed = elapsed(t, now))
        else t.copy(running = true, startedAt = now, finished = false)
    }

    fun reset(id: Int) = mutate(id) { it.copy(running = false, baseElapsed = 0, laps = emptyList(), finished = false) }
    fun lap(id: Int) = mutate(id) { t -> t.copy(laps = t.laps + elapsed(t, SystemClock.elapsedRealtime())) }
    fun remove(id: Int) { _timers.value = _timers.value.filterNot { it.id == id }; publish() }

    private fun mutate(id: Int, f: (TimerItem) -> TimerItem) {
        _timers.value = _timers.value.map { if (it.id == id) f(it) else it }
        ensureTicker(); publish()
    }

    private fun ensureTicker() {
        if (ticker?.isActive == true) return
        ticker = scope.launch {
            while (_timers.value.any { it.running }) {
                val now = SystemClock.elapsedRealtime()
                var changed = false
                _timers.value = _timers.value.map { t ->
                    if (!t.isStopwatch && t.running && elapsed(t, now) >= t.totalMs) {
                        changed = true
                        IslandBus.post(IslandActivity("timer_done_${t.id}", EventKind.TIMER, "Timer finished", t.label,
                            priority = Priority.URGENT, on = true, ttlMs = 6000, extra = mapOf("done" to "1")))
                        t.copy(running = false, baseElapsed = t.totalMs, finished = true)
                    } else t
                }
                publish()
                delay(250)
            }
        }
    }

    /** Island shows the most relevant timer; compact mode displays its live countdown. */
    private fun publish() {
        val list = _timers.value
        val active = list.firstOrNull { it.running } ?: list.firstOrNull()
        if (active == null) { IslandBus.remove("timers"); return }
        val now = SystemClock.elapsedRealtime()
        IslandBus.post(
            IslandActivity(
                "timers", if (active.isStopwatch) EventKind.STOPWATCH else EventKind.TIMER,
                active.label, display(active, now), persistent = true,
                priority = if (active.running) Priority.HIGH else Priority.NORMAL, on = active.running,
                progress = if (!active.isStopwatch && active.totalMs > 0) elapsed(active, now).toFloat() / active.totalMs else null
            )
        )
    }
}
