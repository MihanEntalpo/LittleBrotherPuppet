package com.example.androidpackageguianalyzer

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.SharedPreferences
import android.graphics.Rect
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class AccessTreeService : AccessibilityService(), SharedPreferences.OnSharedPreferenceChangeListener {
    companion object {
        private const val SCRIPT_CHECK_INTERVAL_MS = 100L
        private const val MAX_TOOLBAR_SUBTITLE_ID = "ru.oneme.app:id/oneme_toolbar_subtitle"
        private const val MAX_MESSAGE_INPUT_ID = "ru.oneme.app:id/oneme_message_input_edit_text"
        private const val MAX_LEFT_BUTTON_ID = "ru.oneme.app:id/oneme_left_icon_button"
        private val MAX_CHANNEL_SUBTITLE_REGEX = Regex("""\d+(?: \d+)* подписчик.*""", RegexOption.IGNORE_CASE)
    }

    private lateinit var backgroundThread: HandlerThread
    private lateinit var backgroundHandler: Handler
    private lateinit var jsonlLogger: JsonlLogger

    private var settings: SettingsStore.Settings = SettingsStore.Settings(
        targetPackage = "",
        enableLogging = true,
        maskText = true,
        writeJsonl = true,
        writeLogcat = true,
        foregroundOnly = true,
        captureFullTree = true,
        mockMode = false,
        scriptSkipMaxChannels = false,
    )

    private var lastContentChangeAt = 0L
    private var lastForegroundPackage: String = ""
    private var lastScriptCheckAt = 0L

    override fun onServiceConnected() {
        super.onServiceConnected()
        jsonlLogger = JsonlLogger(applicationContext)
        backgroundThread = HandlerThread("access-tree-worker")
        backgroundThread.start()
        backgroundHandler = Handler(backgroundThread.looper)

        serviceInfo = serviceInfo.apply {
            eventTypes = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED or
                AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED or
                AccessibilityEvent.TYPE_VIEW_CLICKED or
                AccessibilityEvent.TYPE_VIEW_SCROLLED or
                AccessibilityEvent.TYPE_VIEW_FOCUSED
            feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC
            notificationTimeout = 100
            flags = AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS
        }

        settings = SettingsStore.load(applicationContext)
        SettingsStore.registerListener(applicationContext, this)
        logToLogcat("Service connected")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        if (!settings.enableLogging && !settings.scriptSkipMaxChannels) return

        val eventPackage = event.packageName?.toString() ?: ""
        if (eventPackage.isNotBlank()) {
            lastForegroundPackage = eventPackage
        }

        if (settings.targetPackage.isBlank() || eventPackage != settings.targetPackage) {
            return
        }

        if (settings.foregroundOnly && lastForegroundPackage != settings.targetPackage) {
            return
        }

        val eventCopy = AccessibilityEvent.obtain(event)
        backgroundHandler.post {
            try {
                handleEvent(eventCopy)
            } finally {
                eventCopy.recycle()
            }
        }
    }

    override fun onInterrupt() {
        logToLogcat("Service interrupted")
    }

    override fun onDestroy() {
        SettingsStore.unregisterListener(applicationContext, this)
        if (::backgroundThread.isInitialized) {
            backgroundThread.quitSafely()
        }
        super.onDestroy()
    }

    override fun onSharedPreferenceChanged(sharedPreferences: SharedPreferences?, key: String?) {
        settings = SettingsStore.load(applicationContext)
        logToLogcat("Settings changed; target=${settings.targetPackage}")
    }

    private fun handleEvent(event: AccessibilityEvent) {
        val now = System.currentTimeMillis()
        val eventTypeName = AccessibilityEvent.eventTypeToString(event.eventType)
        val isPassword = event.isPassword
        maybeRunScripts()

        if (!settings.enableLogging) {
            return
        }

        // Debounce content-change storms to avoid excessive tree captures.
        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED) {
            val elapsed = SystemClock.uptimeMillis() - lastContentChangeAt
            if (elapsed < 300) {
                logToLogcat("Snapshot skipped due to debounce: $eventTypeName")
                return
            }
            lastContentChangeAt = SystemClock.uptimeMillis()
        }

        val sourceSummary = buildSourceSummary(event)
        val textList = if (isPassword) {
            emptyList()
        } else {
            event.text?.mapNotNull { sanitizeText(it?.toString(), settings.maskText, isPassword) } ?: emptyList()
        }

        val eventId = LogRepository.nextEventId()
        var snapshotId: Long? = null
        var snapshotNodes: List<NodeRecord> = emptyList()
        var rootClassName: String? = null
        var packageName: String? = event.packageName?.toString()

        val shouldCaptureSnapshot = settings.captureFullTree || isSignificantEvent(event.eventType)

        // Serialize the tree only when we decide the event is significant.
        if (shouldCaptureSnapshot) {
            val root = rootInActiveWindow
            if (root != null) {
                snapshotId = LogRepository.nextSnapshotId()
                rootClassName = root.className?.toString()
                val snapshot = SnapshotRecord(
                    id = snapshotId,
                    timestamp = now,
                    eventId = eventId,
                    packageName = packageName,
                    rootClassName = rootClassName,
                    nodeCount = 0,
                )
                try {
                    snapshotNodes = serializeTree(root, snapshotId, settings)
                    val finalized = snapshot.copy(nodeCount = snapshotNodes.size)
                    LogRepository.addSnapshot(finalized, snapshotNodes)
                    logSnapshot(finalized, snapshotNodes)
                    logToLogcat("Root snapshot captured; nodes=${snapshotNodes.size}")
                } catch (e: Exception) {
                    LogRepository.updateLastError(e.message ?: "Snapshot serialization error")
                    logError("Serialization error", e)
                }
            } else {
                logToLogcat("rootInActiveWindow is null")
            }
        }

        val eventRecord = EventRecord(
            id = eventId,
            timestamp = now,
            packageName = packageName,
            className = event.className?.toString(),
            eventType = event.eventType,
            eventTypeName = eventTypeName,
            text = textList,
            contentDescription = sanitizeText(event.contentDescription?.toString(), settings.maskText, isPassword),
            sourceNodeSummary = sourceSummary,
            windowId = event.windowId,
            isPassword = isPassword,
            snapshotId = snapshotId,
        )

        LogRepository.addEvent(eventRecord)
        LogRepository.updateLastTargetPackage(packageName ?: "")
        logEvent(eventRecord)
    }

    private fun maybeRunScripts() {
        if (!settings.scriptSkipMaxChannels) {
            return
        }

        val now = SystemClock.uptimeMillis()
        if (now - lastScriptCheckAt < SCRIPT_CHECK_INTERVAL_MS) {
            return
        }
        lastScriptCheckAt = now

        try {
            maybeExitMaxChannel()
        } catch (e: Exception) {
            logError("Script execution error", e)
        }
    }

    private fun maybeExitMaxChannel() {
        val root = rootInActiveWindow ?: return
        val stack = ArrayDeque<AccessibilityNodeInfo>()
        stack.add(root)

        var hasChannelSubtitle = false
        var hasMessageInput = false
        var backButtonNode: AccessibilityNodeInfo? = null

        while (stack.isNotEmpty()) {
            val node = stack.removeLast()
            try {
                when (node.viewIdResourceName) {
                    MAX_TOOLBAR_SUBTITLE_ID -> {
                        val subtitle = node.text?.toString()?.trim()
                        if (!subtitle.isNullOrBlank() && MAX_CHANNEL_SUBTITLE_REGEX.matches(subtitle)) {
                            hasChannelSubtitle = true
                        }
                    }

                    MAX_MESSAGE_INPUT_ID -> {
                        hasMessageInput = true
                    }

                    MAX_LEFT_BUTTON_ID -> {
                        if (backButtonNode == null) {
                            backButtonNode = AccessibilityNodeInfo.obtain(node)
                        }
                    }
                }

                for (index in node.childCount - 1 downTo 0) {
                    val child = node.getChild(index) ?: continue
                    stack.add(child)
                }
            } finally {
                node.recycle()
            }
        }

        val shouldLeaveChannel = hasChannelSubtitle && !hasMessageInput
        if (!shouldLeaveChannel) {
            backButtonNode?.recycle()
            return
        }

        val clicked = try {
            backButtonNode?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true
        } finally {
            backButtonNode?.recycle()
        }

        if (clicked) {
            logToLogcat("Script executed: skip Max channel; clicked oneme_left_icon_button")
        } else {
            logToLogcat("Script skipped: channel detected but click failed")
        }
    }

    private fun isSignificantEvent(eventType: Int): Boolean {
        return eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED ||
            eventType == AccessibilityEvent.TYPE_VIEW_CLICKED ||
            eventType == AccessibilityEvent.TYPE_VIEW_SCROLLED ||
            eventType == AccessibilityEvent.TYPE_VIEW_FOCUSED
    }

    private fun logEvent(event: EventRecord) {
        if (settings.writeLogcat) {
            AccessTreeLog.i(JsonlLogger.buildEventLine(event))
        }
        if (settings.writeJsonl) {
            jsonlLogger.writeEvent(event)
        }
    }

    private fun logSnapshot(snapshot: SnapshotRecord, nodes: List<NodeRecord>) {
        if (settings.writeLogcat) {
            AccessTreeLog.i(JsonlLogger.buildSnapshotStartLine(snapshot))
            for (node in nodes) {
                AccessTreeLog.i(JsonlLogger.buildNodeLine(node))
            }
            AccessTreeLog.i(JsonlLogger.buildSnapshotEndLine(snapshot.id, System.currentTimeMillis(), nodes.size))
        }
        if (settings.writeJsonl) {
            jsonlLogger.writeSnapshotStart(snapshot)
            for (node in nodes) {
                jsonlLogger.writeNode(node)
            }
            jsonlLogger.writeSnapshotEnd(snapshot.id, System.currentTimeMillis(), nodes.size)
        }
    }

    private fun logError(message: String, throwable: Throwable) {
        if (settings.writeLogcat) {
            AccessTreeLog.i(JsonlLogger.buildErrorLine(System.currentTimeMillis(), message, throwable))
            AccessTreeLog.e(message, throwable)
        }
        if (settings.writeJsonl) {
            jsonlLogger.writeError(System.currentTimeMillis(), message, throwable)
        }
    }

    private fun logToLogcat(message: String) {
        if (settings.writeLogcat) {
            AccessTreeLog.i(message)
        }
    }

    private fun buildSourceSummary(event: AccessibilityEvent): String? {
        val source = event.source ?: return null
        return try {
            val className = source.className?.toString()
            val viewId = source.viewIdResourceName
            val summary = if (viewId.isNullOrBlank()) className else "$className#$viewId"
            summary
        } finally {
            source.recycle()
        }
    }

    private fun sanitizeText(text: String?, mask: Boolean, isPassword: Boolean): String? {
        if (text.isNullOrBlank()) return null
        if (isPassword) return null
        return if (mask) {
            text.take(16)
        } else {
            text
        }
    }

    private fun serializeTree(
        root: AccessibilityNodeInfo,
        snapshotId: Long,
        settings: SettingsStore.Settings,
    ): List<NodeRecord> {
        val nodes = ArrayList<NodeRecord>()
        val stack = ArrayDeque<TraversalFrame>()
        stack.add(TraversalFrame(root, null, 0))
        var nextId = 1

        while (stack.isNotEmpty()) {
            val frame = stack.removeLast()
            val node = frame.node
            val id = nextId++
            val bounds = Rect()
            node.getBoundsInScreen(bounds)

            val isPassword = node.isPassword
            val text = node.text?.toString()
            val serializedText = sanitizeText(text, settings.maskText, isPassword)
            val textLength = if (text.isNullOrEmpty()) 0 else text.length

            val paneTitle = if (Build.VERSION.SDK_INT >= 28) {
                sanitizeText(node.paneTitle?.toString(), settings.maskText, isPassword)
            } else {
                null
            }
            val stateDescription = if (Build.VERSION.SDK_INT >= 30) {
                sanitizeText(node.stateDescription?.toString(), settings.maskText, isPassword)
            } else {
                null
            }

            val contentDescription = sanitizeText(node.contentDescription?.toString(), settings.maskText, isPassword)
            val hintText = sanitizeText(node.hintText?.toString(), settings.maskText, isPassword)
            val errorText = sanitizeText(node.error?.toString(), settings.maskText, isPassword)

            val nodeRecord = NodeRecord(
                snapshotId = snapshotId,
                id = id,
                parentId = frame.parentId,
                depth = frame.depth,
                className = node.className?.toString(),
                packageName = node.packageName?.toString(),
                viewIdResourceName = node.viewIdResourceName,
                text = serializedText,
                textIsMasked = settings.maskText && !serializedText.isNullOrBlank(),
                textLength = textLength,
                contentDescription = contentDescription,
                paneTitle = paneTitle,
                stateDescription = stateDescription,
                hintText = hintText,
                error = errorText,
                boundsInScreen = bounds,
                isClickable = node.isClickable,
                isLongClickable = node.isLongClickable,
                isScrollable = node.isScrollable,
                isCheckable = node.isCheckable,
                isChecked = node.isChecked,
                isEditable = node.isEditable,
                isEnabled = node.isEnabled,
                isFocusable = node.isFocusable,
                isFocused = node.isFocused,
                isSelected = node.isSelected,
                isVisibleToUser = node.isVisibleToUser,
                childCount = node.childCount,
                collectionInfo = node.collectionInfo?.toString(),
                collectionItemInfo = node.collectionItemInfo?.toString(),
                rangeInfo = node.rangeInfo?.toString(),
                availableActions = node.actionList.map { action ->
                    val label = action.label?.toString() ?: ""
                    if (label.isBlank()) {
                        "${action.id}"
                    } else {
                        "${action.id}:$label"
                    }
                },
            )
            nodes.add(nodeRecord)

            for (i in node.childCount - 1 downTo 0) {
                val child = node.getChild(i) ?: continue
                stack.add(TraversalFrame(child, id, frame.depth + 1))
            }
            // Recycle nodes immediately after serialization to avoid holding onto view state.
            node.recycle()
        }

        return nodes
    }

    private data class TraversalFrame(
        val node: AccessibilityNodeInfo,
        val parentId: Int?,
        val depth: Int,
    )
}
