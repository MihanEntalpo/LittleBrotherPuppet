package com.example.androidpackageguianalyzer

import android.graphics.Rect
import org.json.JSONObject

object JsonlParser {
    fun parse(lines: List<String>): InspectorData {
        val events = ArrayList<EventRecord>()
        val snapshots = LinkedHashMap<Long, MutableList<NodeRecord>>()

        for (line in lines) {
            if (line.isBlank()) continue
            try {
                val json = JSONObject(line)
                when (json.optString("type")) {
                    "event" -> {
                        events.add(
                            EventRecord(
                                id = json.optLong("id"),
                                timestamp = json.optLong("timestamp"),
                                packageName = json.optString("packageName", null),
                                className = json.optString("className", null),
                                eventType = json.optInt("eventType"),
                                eventTypeName = json.optString("eventTypeName"),
                                text = json.optJSONArray("text")?.let { arr ->
                                    List(arr.length()) { idx -> arr.optString(idx) }
                                } ?: emptyList(),
                                contentDescription = json.optString("contentDescription", null),
                                sourceNodeSummary = json.optString("sourceNode", null),
                                windowId = json.optInt("windowId"),
                                isPassword = json.optBoolean("isPassword"),
                                snapshotId = if (json.has("snapshotId")) json.optLong("snapshotId") else null,
                            )
                        )
                    }
                    "node" -> {
                        val snapshotId = json.optLong("snapshotId")
                        val boundsJson = json.optJSONObject("boundsInScreen")
                        val bounds = Rect(
                            boundsJson?.optInt("left") ?: 0,
                            boundsJson?.optInt("top") ?: 0,
                            boundsJson?.optInt("right") ?: 0,
                            boundsJson?.optInt("bottom") ?: 0,
                        )
                        val availableActions = json.optJSONArray("availableActions")?.let { arr ->
                            List(arr.length()) { idx -> arr.optString(idx) }
                        } ?: emptyList()
                        val node = NodeRecord(
                            snapshotId = snapshotId,
                            id = json.optInt("id"),
                            parentId = json.optInt("parentId").takeIf { it >= 0 },
                            depth = json.optInt("depth"),
                            className = json.optString("className", null),
                            packageName = json.optString("packageName", null),
                            viewIdResourceName = json.optString("viewIdResourceName", null),
                            text = if (json.has("text")) json.optString("text", null) else json.optString("textMasked", null),
                            textIsMasked = when {
                                json.has("textIsMasked") -> json.optBoolean("textIsMasked")
                                json.has("textMasked") -> {
                                    val legacyText = json.optString("textMasked", null)
                                    val textLength = json.optInt("textLength")
                                    !legacyText.isNullOrEmpty() && textLength > legacyText.length
                                }
                                else -> false
                            },
                            textLength = json.optInt("textLength"),
                            contentDescription = json.optString("contentDescription", null),
                            paneTitle = json.optString("paneTitle", null),
                            stateDescription = json.optString("stateDescription", null),
                            hintText = json.optString("hintText", null),
                            error = json.optString("error", null),
                            boundsInScreen = bounds,
                            isClickable = json.optBoolean("isClickable"),
                            isLongClickable = json.optBoolean("isLongClickable"),
                            isScrollable = json.optBoolean("isScrollable"),
                            isCheckable = json.optBoolean("isCheckable"),
                            isChecked = json.optBoolean("isChecked"),
                            isEditable = json.optBoolean("isEditable"),
                            isEnabled = json.optBoolean("isEnabled"),
                            isFocusable = json.optBoolean("isFocusable"),
                            isFocused = json.optBoolean("isFocused"),
                            isSelected = json.optBoolean("isSelected"),
                            isVisibleToUser = json.optBoolean("isVisibleToUser"),
                            childCount = json.optInt("childCount"),
                            collectionInfo = json.optString("collectionInfo", null),
                            collectionItemInfo = json.optString("collectionItemInfo", null),
                            rangeInfo = json.optString("rangeInfo", null),
                            availableActions = availableActions,
                        )
                        val list = snapshots.getOrPut(snapshotId) { ArrayList() }
                        list.add(node)
                    }
                }
            } catch (e: Exception) {
                AccessTreeLog.w("Failed to parse JSONL line", e)
            }
        }

        return InspectorData(
            events = events.sortedByDescending { it.timestamp },
            snapshots = snapshots,
        )
    }
}
