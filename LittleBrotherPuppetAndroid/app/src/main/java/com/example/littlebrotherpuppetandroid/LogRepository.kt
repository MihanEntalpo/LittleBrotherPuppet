package com.example.littlebrotherpuppetandroid

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

object LogRepository {
    private val _stats = MutableStateFlow(StatsState())
    val stats: StateFlow<StatsState> = _stats

    @Synchronized
    fun recordObservedEvent(packageName: String, eventTypeName: String, logMessage: String) {
        val current = _stats.value
        _stats.value = current.copy(
            observedEventsCount = current.observedEventsCount + 1,
            lastEventPackage = packageName,
            lastEventType = eventTypeName,
            lastLogMessage = logMessage,
        )
    }

    @Synchronized
    fun recordAction(actionSummary: String) {
        val current = _stats.value
        _stats.value = current.copy(
            actionsCount = current.actionsCount + 1,
            lastAction = actionSummary,
            lastLogMessage = actionSummary,
        )
    }

    @Synchronized
    fun recordMessage(message: String) {
        val current = _stats.value
        _stats.value = current.copy(lastLogMessage = message)
    }

    @Synchronized
    fun recordError(message: String) {
        val current = _stats.value
        _stats.value = current.copy(lastError = message, lastLogMessage = message)
    }
}
