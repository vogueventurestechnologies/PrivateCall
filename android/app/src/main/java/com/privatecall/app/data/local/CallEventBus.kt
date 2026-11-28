package com.privatecall.app.data.local

import com.privatecall.app.domain.model.CallEvent
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Event bus for decoupled communication between CallScreeningService,
 * background workers, and Compose UI dashboards.
 */
object CallEventBus {
    private val _events = MutableSharedFlow<CallEvent>(replay = 20)
    val events: SharedFlow<CallEvent> = _events.asSharedFlow()

    private val _recentEvents = MutableStateFlow<List<CallEvent>>(emptyList())
    val recentEvents: StateFlow<List<CallEvent>> = _recentEvents.asStateFlow()

    suspend fun emitEvent(event: CallEvent) {
        _events.emit(event)
        val updated = listOf(event) + _recentEvents.value.take(19)
        _recentEvents.value = updated
    }
}
