package com.example.littlebrotherpuppetandroid

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.SharedPreferences
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class AccessTreeService : AccessibilityService(), SharedPreferences.OnSharedPreferenceChangeListener {
    companion object {
        private const val MAX_TOOLBAR_SUBTITLE_ID = "ru.oneme.app:id/oneme_toolbar_subtitle"
        private const val MAX_MESSAGE_INPUT_ID = "ru.oneme.app:id/oneme_message_input_edit_text"
        private const val MAX_LEFT_BUTTON_ID = "ru.oneme.app:id/oneme_left_icon_button"
        private val MAX_CHANNEL_SUBTITLE_REGEX = Regex("""\d+(?: \d+)* подписчик.*""", RegexOption.IGNORE_CASE)

        private const val INSTAGRAM_FEED_TAB_ID = "com.instagram.android:id/feed_tab"
        private const val INSTAGRAM_CLIPS_TAB_ID = "com.instagram.android:id/clips_tab"
        private const val INSTAGRAM_CLIPS_VIEW_PAGER_ID = "com.instagram.android:id/clips_viewer_view_pager"
        private const val INSTAGRAM_CLIPS_MEDIA_COMPONENT_ID = "com.instagram.android:id/clips_media_component"
        private const val INSTAGRAM_CLIPS_VIDEO_CONTAINER_ID = "com.instagram.android:id/clips_video_container"
        private const val INSTAGRAM_COMMENT_COMPOSER_ID = "com.instagram.android:id/comment_composer_text_view"
    }

    private lateinit var backgroundThread: HandlerThread
    private lateinit var backgroundHandler: Handler

    private var settings: AppSettings = AppSettings.defaults()
    private val lastScriptRunAt = mutableMapOf<ScriptId, Long>()
    private var instagramAwaitingHomeAfterBack = false
    private var lastInstagramWaitLogAt = 0L

    override fun onServiceConnected() {
        super.onServiceConnected()
        backgroundThread = HandlerThread("little-brother-puppet-worker")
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
        logInfo("Service connected")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return

        val eventPackage = event.packageName?.toString() ?: ""
        if (eventPackage.isBlank()) return

        val relevantScripts = enabledScriptsForPackage(eventPackage)
        if (relevantScripts.isEmpty()) return

        val eventCopy = AccessibilityEvent.obtain(event)
        backgroundHandler.post {
            try {
                handleEvent(eventCopy, relevantScripts)
            } finally {
                eventCopy.recycle()
            }
        }
    }

    override fun onInterrupt() {
        logInfo("Service interrupted")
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
        val instagramSettings = settings.scriptSettings(ScriptId.INSTAGRAM_NO_VIDEO)
        if (!instagramSettings.enabled ||
            !instagramSettings.option(InstagramScriptOptionKeys.RETURN_FROM_EXPANDED_REELS)
        ) {
            instagramAwaitingHomeAfterBack = false
        }
        logInfo("Settings changed")
    }

    private fun handleEvent(event: AccessibilityEvent, relevantScripts: List<ScriptDefinition>) {
        val packageName = event.packageName?.toString() ?: return
        val eventTypeName = AccessibilityEvent.eventTypeToString(event.eventType)
        val scriptsSummary = relevantScripts.joinToString { it.id.name }
        val eventLog = "Event received: package=$packageName type=$eventTypeName scripts=$scriptsSummary"
        logInfo(eventLog)
        LogRepository.recordObservedEvent(packageName, eventTypeName, eventLog)

        for (script in relevantScripts) {
            val now = SystemClock.uptimeMillis()
            val lastRun = lastScriptRunAt[script.id] ?: 0L
            if (now - lastRun < script.checkIntervalMs) {
                continue
            }
            lastScriptRunAt[script.id] = now
            try {
                runScript(script, eventTypeName)
            } catch (throwable: Throwable) {
                logError("${script.id.name}: script execution error", throwable)
            }
        }
    }

    private fun enabledScriptsForPackage(packageName: String): List<ScriptDefinition> {
        return ScriptCatalog.definitions.filter { definition ->
            val scriptSettings = settings.scriptSettings(definition.id)
            scriptSettings.enabled && scriptSettings.packageName.isNotBlank() && scriptSettings.packageName == packageName
        }
    }

    private fun runScript(definition: ScriptDefinition, eventTypeName: String) {
        when (definition.id) {
            ScriptId.MAX_NO_CHANNELS -> maybeExitMaxChannel(eventTypeName)
            ScriptId.INSTAGRAM_NO_VIDEO -> maybeHandleInstagramReels(eventTypeName)
        }
    }

    private fun maybeExitMaxChannel(eventTypeName: String) {
        val root = rootInActiveWindow
        if (root == null) {
            logInfo("MaxNoChannels: event=$eventTypeName, rootInActiveWindow недоступен")
            return
        }

        var subtitleNodes: List<AccessibilityNodeInfo> = emptyList()
        var messageInputNodes: List<AccessibilityNodeInfo> = emptyList()
        var backButtonNodes: List<AccessibilityNodeInfo> = emptyList()

        try {
            subtitleNodes = root.findAccessibilityNodeInfosByViewId(MAX_TOOLBAR_SUBTITLE_ID)
            messageInputNodes = root.findAccessibilityNodeInfosByViewId(MAX_MESSAGE_INPUT_ID)
            backButtonNodes = root.findAccessibilityNodeInfosByViewId(MAX_LEFT_BUTTON_ID)

            val matchedSubtitle = subtitleNodes
                .mapNotNull { node -> node.text?.toString()?.trim() }
                .firstOrNull { subtitle -> MAX_CHANNEL_SUBTITLE_REGEX.matches(subtitle) }

            if (matchedSubtitle == null) {
                logInfo("MaxNoChannels: event=$eventTypeName, канал не определён")
                return
            }

            if (messageInputNodes.isNotEmpty()) {
                logInfo("MaxNoChannels: subtitle=\"$matchedSubtitle\", но найдено поле ввода сообщения, остаёмся в чате")
                return
            }

            val backButton = backButtonNodes.firstOrNull()
            if (backButton == null) {
                logInfo("MaxNoChannels: вижу канал \"$matchedSubtitle\", но кнопка назад не найдена")
                return
            }

            val clicked = backButton.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            if (clicked) {
                val message = "MaxNoChannels: вижу нужные элементы, определён канал \"$matchedSubtitle\", нажимаю назад"
                logInfo(message)
                LogRepository.recordAction(message)
            } else {
                logInfo("MaxNoChannels: вижу канал \"$matchedSubtitle\", но нажатие назад не удалось")
            }
        } finally {
            recycleNodes(subtitleNodes)
            recycleNodes(messageInputNodes)
            recycleNodes(backButtonNodes)
            root.recycle()
        }
    }

    private fun maybeHandleInstagramReels(eventTypeName: String) {
        val instagramSettings = settings.scriptSettings(ScriptId.INSTAGRAM_NO_VIDEO)
        val shouldReturnFromReels = instagramSettings.option(InstagramScriptOptionKeys.RETURN_FROM_REELS_TO_HOME)
        val shouldReturnFromExpanded = instagramSettings.option(InstagramScriptOptionKeys.RETURN_FROM_EXPANDED_REELS)
        if (!shouldReturnFromReels && !shouldReturnFromExpanded && !instagramAwaitingHomeAfterBack) {
            return
        }

        val root = rootInActiveWindow
        if (root == null) {
            logInfo("InstagramNoVideo: event=$eventTypeName, rootInActiveWindow недоступен")
            return
        }

        var homeNodes: List<AccessibilityNodeInfo> = emptyList()
        var clipsTabNodes: List<AccessibilityNodeInfo> = emptyList()
        var viewerNodes: List<AccessibilityNodeInfo> = emptyList()
        var mediaNodes: List<AccessibilityNodeInfo> = emptyList()
        var videoNodes: List<AccessibilityNodeInfo> = emptyList()
        var commentComposerNodes: List<AccessibilityNodeInfo> = emptyList()

        try {
            homeNodes = root.findAccessibilityNodeInfosByViewId(INSTAGRAM_FEED_TAB_ID)
            clipsTabNodes = root.findAccessibilityNodeInfosByViewId(INSTAGRAM_CLIPS_TAB_ID)
            viewerNodes = root.findAccessibilityNodeInfosByViewId(INSTAGRAM_CLIPS_VIEW_PAGER_ID)
            mediaNodes = root.findAccessibilityNodeInfosByViewId(INSTAGRAM_CLIPS_MEDIA_COMPONENT_ID)
            videoNodes = root.findAccessibilityNodeInfosByViewId(INSTAGRAM_CLIPS_VIDEO_CONTAINER_ID)
            commentComposerNodes = root.findAccessibilityNodeInfosByViewId(INSTAGRAM_COMMENT_COMPOSER_ID)

            val homeNode = homeNodes.firstOrNull { it.isVisibleToUser && it.isClickable }
            val clipsTabSelected = clipsTabNodes.any { it.isVisibleToUser && it.isSelected }
            val hasVisibleReelsSurface = viewerNodes.any { it.isVisibleToUser } &&
                mediaNodes.any { it.isVisibleToUser } &&
                videoNodes.any { it.isVisibleToUser }
            val hasVisibleCommentComposer = commentComposerNodes.any { it.isVisibleToUser && !it.text.isNullOrBlank() }

            // Expanded Reels is a two-step escape flow. Once Back is sent, we only wait for Home.
            if (instagramAwaitingHomeAfterBack) {
                if (homeNode != null) {
                    val clicked = homeNode.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                    if (clicked) {
                        instagramAwaitingHomeAfterBack = false
                        val message = "InstagramNoVideo: кнопка Дом появилась после Back, нажимаю Дом"
                        logInfo(message)
                        LogRepository.recordAction(message)
                    } else {
                        logInfo("InstagramNoVideo: кнопка Дом появилась после Back, но клик по Дом не удался")
                    }
                } else {
                    maybeLogInstagramWait("InstagramNoVideo: после Back жду появления кнопки Дом")
                }
                return
            }

            if (shouldReturnFromExpanded &&
                hasVisibleReelsSurface &&
                hasVisibleCommentComposer &&
                homeNode == null
            ) {
                val backed = performGlobalAction(GLOBAL_ACTION_BACK)
                if (backed) {
                    instagramAwaitingHomeAfterBack = true
                    lastInstagramWaitLogAt = 0L
                    val message = "InstagramNoVideo: открыт развёрнутый Reels без Дом, нажимаю Android Back и жду кнопку Дом"
                    logInfo(message)
                    LogRepository.recordAction(message)
                } else {
                    logInfo("InstagramNoVideo: открыт развёрнутый Reels без Дом, но Android Back не сработал")
                }
                return
            }

            if (shouldReturnFromReels &&
                hasVisibleReelsSurface &&
                homeNode != null &&
                clipsTabSelected
            ) {
                val clicked = homeNode.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                if (clicked) {
                    val message = "InstagramNoVideo: открыт Reels с видимой кнопкой Дом, нажимаю Дом"
                    logInfo(message)
                    LogRepository.recordAction(message)
                } else {
                    logInfo("InstagramNoVideo: открыт Reels с видимой кнопкой Дом, но клик по Дом не удался")
                }
            }
        } finally {
            recycleNodes(homeNodes)
            recycleNodes(clipsTabNodes)
            recycleNodes(viewerNodes)
            recycleNodes(mediaNodes)
            recycleNodes(videoNodes)
            recycleNodes(commentComposerNodes)
            root.recycle()
        }
    }

    private fun maybeLogInstagramWait(message: String) {
        val now = SystemClock.uptimeMillis()
        if (now - lastInstagramWaitLogAt < 1_000L) {
            return
        }
        lastInstagramWaitLogAt = now
        logInfo(message)
    }

    private fun recycleNodes(nodes: List<AccessibilityNodeInfo>) {
        nodes.forEach { node -> node.recycle() }
    }

    private fun logInfo(message: String) {
        AccessTreeLog.i(message)
        LogRepository.recordMessage(message)
    }

    private fun logError(message: String, throwable: Throwable) {
        AccessTreeLog.e(message, throwable)
        LogRepository.recordError(message)
    }
}
