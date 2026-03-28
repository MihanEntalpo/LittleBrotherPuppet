package com.example.androidpackageguianalyzer

import android.content.Context
import java.io.File
import java.io.FileOutputStream
import java.nio.charset.StandardCharsets

class JsonlLogger(private val context: Context) {
    private val lock = Any()
    private val maxBytes = 5L * 1024L * 1024L

    private fun logFile(): File {
        return File(context.filesDir, "access_tree.jsonl")
    }

    fun clear() {
        synchronized(lock) {
            val file = logFile()
            if (file.exists()) {
                file.writeText("")
            }
        }
    }

    fun writeEvent(event: EventRecord) {
        appendLine(buildEventLine(event))
    }

    fun writeSnapshotStart(snapshot: SnapshotRecord) {
        appendLine(buildSnapshotStartLine(snapshot))
    }

    fun writeNode(node: NodeRecord) {
        appendLine(buildNodeLine(node))
    }

    fun writeSnapshotEnd(snapshotId: Long, timestamp: Long, nodeCount: Int) {
        appendLine(buildSnapshotEndLine(snapshotId, timestamp, nodeCount))
    }

    fun writeError(timestamp: Long, message: String, throwable: Throwable? = null) {
        appendLine(buildErrorLine(timestamp, message, throwable))
    }

    private fun appendLine(line: String) {
        synchronized(lock) {
            val file = logFile()
            // Keep the log file bounded to avoid unbounded disk growth.
            if (file.exists() && file.length() > maxBytes) {
                file.writeText("")
            }
            FileOutputStream(file, true).use { output ->
                output.write(line.toByteArray(StandardCharsets.UTF_8))
                output.write("\n".toByteArray(StandardCharsets.UTF_8))
            }
        }
    }

    fun readAllLines(fromAssets: Boolean = false): List<String> {
        return if (fromAssets) {
            context.assets.open("mock_snapshot.jsonl").bufferedReader().use { it.readLines() }
        } else {
            val file = logFile()
            if (!file.exists()) {
                emptyList()
            } else {
                file.bufferedReader().use { it.readLines() }
            }
        }
    }

    companion object {
        fun buildEventLine(event: EventRecord): String {
            return buildString {
                append("{\"type\":\"event\"")
                append(",\"id\":${event.id}")
                append(",\"timestamp\":${event.timestamp}")
                append(",\"packageName\":${JsonUtil.quote(event.packageName)}")
                append(",\"className\":${JsonUtil.quote(event.className)}")
                append(",\"eventType\":${event.eventType}")
                append(",\"eventTypeName\":${JsonUtil.quote(event.eventTypeName)}")
                append(",\"text\":[")
                event.text.forEachIndexed { index, text ->
                    if (index > 0) append(',')
                    append(JsonUtil.quote(text))
                }
                append(']')
                append(",\"contentDescription\":${JsonUtil.quote(event.contentDescription)}")
                append(",\"sourceNode\":${JsonUtil.quote(event.sourceNodeSummary)}")
                append(",\"windowId\":${event.windowId}")
                append(",\"isPassword\":${event.isPassword}")
                if (event.snapshotId != null) {
                    append(",\"snapshotId\":${event.snapshotId}")
                }
                append('}')
            }
        }

        fun buildSnapshotStartLine(snapshot: SnapshotRecord): String {
            return buildString {
                append("{\"type\":\"snapshot_start\"")
                append(",\"snapshotId\":${snapshot.id}")
                append(",\"timestamp\":${snapshot.timestamp}")
                append(",\"eventId\":${snapshot.eventId ?: -1}")
                append(",\"packageName\":${JsonUtil.quote(snapshot.packageName)}")
                append(",\"rootClassName\":${JsonUtil.quote(snapshot.rootClassName)}")
                append('}')
            }
        }

        fun buildNodeLine(node: NodeRecord): String {
            return buildString {
                append("{\"type\":\"node\"")
                append(",\"snapshotId\":${node.snapshotId}")
                append(",\"id\":${node.id}")
                append(",\"parentId\":${node.parentId ?: -1}")
                append(",\"depth\":${node.depth}")
                append(",\"className\":${JsonUtil.quote(node.className)}")
                append(",\"packageName\":${JsonUtil.quote(node.packageName)}")
                append(",\"viewIdResourceName\":${JsonUtil.quote(node.viewIdResourceName)}")
                append(",\"text\":${JsonUtil.quote(node.text)}")
                append(",\"textIsMasked\":${node.textIsMasked}")
                append(",\"textLength\":${node.textLength}")
                append(",\"contentDescription\":${JsonUtil.quote(node.contentDescription)}")
                append(",\"paneTitle\":${JsonUtil.quote(node.paneTitle)}")
                append(",\"stateDescription\":${JsonUtil.quote(node.stateDescription)}")
                append(",\"hintText\":${JsonUtil.quote(node.hintText)}")
                append(",\"error\":${JsonUtil.quote(node.error)}")
                append(",\"boundsInScreen\":${JsonUtil.rectToJson(node.boundsInScreen)}")
                append(",\"isClickable\":${node.isClickable}")
                append(",\"isLongClickable\":${node.isLongClickable}")
                append(",\"isScrollable\":${node.isScrollable}")
                append(",\"isCheckable\":${node.isCheckable}")
                append(",\"isChecked\":${node.isChecked}")
                append(",\"isEditable\":${node.isEditable}")
                append(",\"isEnabled\":${node.isEnabled}")
                append(",\"isFocusable\":${node.isFocusable}")
                append(",\"isFocused\":${node.isFocused}")
                append(",\"isSelected\":${node.isSelected}")
                append(",\"isVisibleToUser\":${node.isVisibleToUser}")
                append(",\"childCount\":${node.childCount}")
                append(",\"collectionInfo\":${JsonUtil.quote(node.collectionInfo)}")
                append(",\"collectionItemInfo\":${JsonUtil.quote(node.collectionItemInfo)}")
                append(",\"rangeInfo\":${JsonUtil.quote(node.rangeInfo)}")
                append(",\"availableActions\":[")
                node.availableActions.forEachIndexed { index, action ->
                    if (index > 0) append(',')
                    append(JsonUtil.quote(action))
                }
                append(']')
                append('}')
            }
        }

        fun buildSnapshotEndLine(snapshotId: Long, timestamp: Long, nodeCount: Int): String {
            return "{\"type\":\"snapshot_end\",\"snapshotId\":$snapshotId,\"timestamp\":$timestamp,\"nodeCount\":$nodeCount}"
        }

        fun buildErrorLine(timestamp: Long, message: String, throwable: Throwable? = null): String {
            return buildString {
                append("{\"type\":\"error\"")
                append(",\"timestamp\":$timestamp")
                append(",\"message\":${JsonUtil.quote(message)}")
                if (throwable != null) {
                    append(",\"stack\":${JsonUtil.quote(throwable.stackTraceToString())}")
                }
                append('}')
            }
        }
    }
}
