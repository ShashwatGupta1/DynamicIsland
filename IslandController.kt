package com.shashwat.island.overlay

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** UI state shared between the overlay window and the service that owns it. */
object IslandController {
    private val _expanded = MutableStateFlow(false)
    val expanded: StateFlow<Boolean> = _expanded.asStateFlow()

    /** Index into the sorted activity list the user swiped to. */
    private val _selected = MutableStateFlow(0)
    val selected: StateFlow<Int> = _selected.asStateFlow()

    /** True when the foreground app is fullscreen video/game etc. (set by accessibility service). */
    private val _hidden = MutableStateFlow(false)
    val hidden: StateFlow<Boolean> = _hidden.asStateFlow()

    /** True while a text field in the pill needs the keyboard (inline reply); makes the window focusable. */
    private val _needsInput = MutableStateFlow(false)
    val needsInput: StateFlow<Boolean> = _needsInput.asStateFlow()
    fun setNeedsInput(v: Boolean) { _needsInput.value = v }

    fun setExpanded(v: Boolean) { _expanded.value = v }
    fun toggle() { _expanded.value = !_expanded.value }
    fun select(i: Int) { _selected.value = i.coerceAtLeast(0) }
    fun setHidden(v: Boolean) { _hidden.value = v }
}
