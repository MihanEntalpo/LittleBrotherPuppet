package com.example.androidpackageguianalyzer

import android.graphics.Rect

data class EventRecord(
    val id: Long,
    val timestamp: Long,
    val packageName: String?,
    val className: String?,
    val eventType: Int,
    val eventTypeName: String,
    val text: List<String>,
    val contentDescription: String?,
    val sourceNodeSummary: String?,
    val windowId: Int,
    val isPassword: Boolean,
    val snapshotId: Long?,
)

data class NodeRecord(
    val snapshotId: Long,
    val id: Int,
    val parentId: Int?,
    val depth: Int,
    val className: String?,
    val packageName: String?,
    val viewIdResourceName: String?,
    val text: String?,
    val textIsMasked: Boolean,
    val textLength: Int,
    val contentDescription: String?,
    val paneTitle: String?,
    val stateDescription: String?,
    val hintText: String?,
    val error: String?,
    val boundsInScreen: Rect,
    val isClickable: Boolean,
    val isLongClickable: Boolean,
    val isScrollable: Boolean,
    val isCheckable: Boolean,
    val isChecked: Boolean,
    val isEditable: Boolean,
    val isEnabled: Boolean,
    val isFocusable: Boolean,
    val isFocused: Boolean,
    val isSelected: Boolean,
    val isVisibleToUser: Boolean,
    val childCount: Int,
    val collectionInfo: String?,
    val collectionItemInfo: String?,
    val rangeInfo: String?,
    val availableActions: List<String>,
)

data class SnapshotRecord(
    val id: Long,
    val timestamp: Long,
    val eventId: Long?,
    val packageName: String?,
    val rootClassName: String?,
    val nodeCount: Int,
)

data class InspectorData(
    val events: List<EventRecord> = emptyList(),
    val snapshots: Map<Long, List<NodeRecord>> = emptyMap(),
)

data class StatsState(
    val eventsCount: Int = 0,
    val snapshotsCount: Int = 0,
    val averageNodesPerSnapshot: Double = 0.0,
    val lastTargetPackage: String = "",
    val lastError: String = "",
)

data class AppEntry(
    val label: String,
    val packageName: String,
)
