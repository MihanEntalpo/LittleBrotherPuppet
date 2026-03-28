package com.example.androidpackageguianalyzer

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.concurrent.atomic.AtomicInteger

object LogRepository {
    private const val MAX_EVENTS = 200
    private const val MAX_SNAPSHOTS = 100

    private val eventCounter = AtomicInteger(0)
    private val snapshotCounter = AtomicInteger(0)
    private val nodeTotalCounter = AtomicInteger(0)

    private val events = ArrayDeque<EventRecord>()
    private val snapshots = LinkedHashMap<Long, List<NodeRecord>>()

    private val _stats = MutableStateFlow(StatsState())
    val stats: StateFlow<StatsState> = _stats

    fun nextEventId(): Long = System.currentTimeMillis() * 1000 + eventCounter.incrementAndGet()

    fun nextSnapshotId(): Long = System.currentTimeMillis() * 1000 + snapshotCounter.incrementAndGet()

    @Synchronized
    fun addEvent(event: EventRecord) {
        events.addFirst(event)
        while (events.size > MAX_EVENTS) {
            events.removeLast()
        }
        val current = _stats.value
        _stats.value = current.copy(eventsCount = current.eventsCount + 1)
    }

    @Synchronized
    fun addSnapshot(snapshot: SnapshotRecord, nodes: List<NodeRecord>) {
        snapshots[snapshot.id] = nodes
        nodeTotalCounter.addAndGet(nodes.size)
        while (snapshots.size > MAX_SNAPSHOTS) {
            val firstKey = snapshots.keys.firstOrNull() ?: break
            val removed = snapshots.remove(firstKey)
            if (removed != null) {
                nodeTotalCounter.addAndGet(-removed.size)
            }
        }
        val current = _stats.value
        val snapshotsCount = current.snapshotsCount + 1
        val avg = if (snapshotsCount > 0) nodeTotalCounter.get().toDouble() / snapshotsCount.toDouble() else 0.0
        _stats.value = current.copy(snapshotsCount = snapshotsCount, averageNodesPerSnapshot = avg)
    }

    @Synchronized
    fun updateLastTargetPackage(packageName: String) {
        val current = _stats.value
        _stats.value = current.copy(lastTargetPackage = packageName)
    }

    @Synchronized
    fun updateLastError(message: String) {
        val current = _stats.value
        _stats.value = current.copy(lastError = message)
    }

    @Synchronized
    fun clear() {
        events.clear()
        snapshots.clear()
        eventCounter.set(0)
        snapshotCounter.set(0)
        nodeTotalCounter.set(0)
        _stats.value = StatsState()
    }
}
