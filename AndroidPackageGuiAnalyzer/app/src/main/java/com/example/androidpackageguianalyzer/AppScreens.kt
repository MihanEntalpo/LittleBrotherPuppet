package com.example.androidpackageguianalyzer

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Divider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

@Composable
fun SettingsScreen(
    settings: SettingsStore.Settings,
    apps: List<AppEntry>,
    onSettingsChanged: (SettingsStore.Settings) -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenInspector: () -> Unit,
    onOpenDebug: () -> Unit,
    onExportLogs: () -> Unit,
    onClearLogs: () -> Unit,
    onLoadApps: () -> Unit,
) {
    var showPicker by remember { mutableStateOf(false) }
    var appSearch by remember { mutableStateOf("") }

    LaunchedEffect(showPicker) {
        if (showPicker) {
            appSearch = ""
            onLoadApps()
        }
    }

    if (showPicker) {
        AppPickerDialog(
            apps = apps,
            searchQuery = appSearch,
            onSearchChange = { appSearch = it },
            onDismiss = { showPicker = false },
            onSelect = { selected ->
                onSettingsChanged(settings.copy(targetPackage = selected.packageName))
                showPicker = false
            },
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(text = stringResource(id = R.string.settings_title), style = MaterialTheme.typography.headlineSmall)

        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = settings.targetPackage,
                onValueChange = { onSettingsChanged(settings.copy(targetPackage = it.trim())) },
                label = { Text(stringResource(id = R.string.target_package_hint)) },
                modifier = Modifier.weight(1f),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Button(onClick = { showPicker = true }) {
                Text(stringResource(id = R.string.pick_app))
            }
        }

        ToggleRow(
            label = stringResource(id = R.string.enable_logging),
            checked = settings.enableLogging,
            onCheckedChange = { onSettingsChanged(settings.copy(enableLogging = it)) },
        )
        ToggleRow(
            label = stringResource(id = R.string.mask_text),
            checked = settings.maskText,
            onCheckedChange = { onSettingsChanged(settings.copy(maskText = it)) },
        )
        ToggleRow(
            label = stringResource(id = R.string.write_jsonl),
            checked = settings.writeJsonl,
            onCheckedChange = { onSettingsChanged(settings.copy(writeJsonl = it)) },
        )
        ToggleRow(
            label = stringResource(id = R.string.write_logcat),
            checked = settings.writeLogcat,
            onCheckedChange = { onSettingsChanged(settings.copy(writeLogcat = it)) },
        )
        ToggleRow(
            label = stringResource(id = R.string.capture_foreground_only),
            checked = settings.foregroundOnly,
            onCheckedChange = { onSettingsChanged(settings.copy(foregroundOnly = it)) },
        )
        ToggleRow(
            label = stringResource(id = R.string.capture_full_tree),
            checked = settings.captureFullTree,
            onCheckedChange = { onSettingsChanged(settings.copy(captureFullTree = it)) },
        )
        ToggleRow(
            label = stringResource(id = R.string.mock_mode),
            checked = settings.mockMode,
            onCheckedChange = { onSettingsChanged(settings.copy(mockMode = it)) },
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(text = stringResource(id = R.string.scripts_title), style = MaterialTheme.typography.titleMedium)
        ToggleRow(
            label = stringResource(id = R.string.script_skip_max_channels),
            checked = settings.scriptSkipMaxChannels,
            onCheckedChange = { onSettingsChanged(settings.copy(scriptSkipMaxChannels = it)) },
        )

        Button(onClick = onOpenAccessibilitySettings, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(id = R.string.open_accessibility_settings))
        }
        Button(onClick = onOpenInspector, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(id = R.string.open_inspector))
        }
        Button(onClick = onOpenDebug, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(id = R.string.debug_title))
        }
        Button(onClick = onExportLogs, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(id = R.string.export_logs))
        }
        Button(onClick = onClearLogs, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(id = R.string.clear_logs))
        }
    }
}

@Composable
private fun AppPickerDialog(
    apps: List<AppEntry>,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onSelect: (AppEntry) -> Unit,
) {
    val filtered = if (searchQuery.isBlank()) {
        apps
    } else {
        val query = searchQuery.lowercase()
        apps.filter { entry ->
            entry.label.lowercase().contains(query) || entry.packageName.lowercase().contains(query)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {},
        title = { Text(text = stringResource(id = R.string.app_picker_title)) },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchChange,
                    label = { Text(stringResource(id = R.string.search_app_hint)) },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(8.dp))
                LazyColumn(modifier = Modifier.height(320.dp)) {
                    items(filtered) { entry ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(entry) }
                                .padding(vertical = 8.dp),
                        ) {
                            Column {
                                Text(text = entry.label)
                                Text(text = entry.packageName, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        Divider()
                    }
                }
            }
        },
    )
}

@Composable
fun InspectorScreen(
    settings: SettingsStore.Settings,
    inspectorData: InspectorData,
    onBack: () -> Unit,
    onReloadRequested: (Boolean) -> Unit,
) {
    var searchQuery by remember { mutableStateOf("") }
    var onlyClickable by remember { mutableStateOf(false) }
    var onlyScrollable by remember { mutableStateOf(false) }
    var onlyWithText by remember { mutableStateOf(false) }
    var onlyWithContentDesc by remember { mutableStateOf(false) }

    var selectedEvent by remember { mutableStateOf<EventRecord?>(null) }
    var selectedNode by remember { mutableStateOf<NodeRecord?>(null) }

    LaunchedEffect(settings.mockMode) {
        while (true) {
            onReloadRequested(settings.mockMode)
            delay(1000)
        }
    }

    val events = inspectorData.events
    val snapshotNodes = selectedEvent?.snapshotId?.let { inspectorData.snapshots[it] } ?: emptyList()

    val filteredNodes = snapshotNodes.filter { node ->
        if (onlyClickable && !node.isClickable) return@filter false
        if (onlyScrollable && !node.isScrollable) return@filter false
        if (onlyWithText && (node.text.isNullOrBlank() && node.textLength == 0)) return@filter false
        if (onlyWithContentDesc && node.contentDescription.isNullOrBlank()) return@filter false
        if (searchQuery.isNotBlank()) {
            val query = searchQuery.lowercase()
            val haystack = listOfNotNull(
                node.text,
                node.contentDescription,
                node.viewIdResourceName,
                node.className,
            ).joinToString(" ").lowercase()
            if (!haystack.contains(query)) return@filter false
        }
        true
    }

    Column(modifier = Modifier.fillMaxSize().padding(12.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Button(onClick = onBack) { Text(text = stringResource(id = R.string.settings_title)) }
            Spacer(modifier = Modifier.width(8.dp))
            Text(text = stringResource(id = R.string.inspector_title), style = MaterialTheme.typography.headlineSmall)
        }
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            label = { Text(stringResource(id = R.string.search_hint)) },
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterToggle(label = stringResource(id = R.string.filter_clickable), state = onlyClickable) { onlyClickable = it }
            FilterToggle(label = stringResource(id = R.string.filter_scrollable), state = onlyScrollable) { onlyScrollable = it }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterToggle(label = stringResource(id = R.string.filter_with_text), state = onlyWithText) { onlyWithText = it }
            FilterToggle(label = stringResource(id = R.string.filter_with_content_desc), state = onlyWithContentDesc) { onlyWithContentDesc = it }
        }
        Spacer(modifier = Modifier.height(8.dp))

        Text(text = stringResource(id = R.string.events), style = MaterialTheme.typography.titleMedium)
        if (events.isEmpty()) {
            Text(text = stringResource(id = R.string.no_data))
        } else {
            LazyColumn(modifier = Modifier.height(200.dp)) {
                items(events) { event ->
                    val isSelected = selectedEvent?.id == event.id
                    EventRow(event = event, isSelected = isSelected) {
                        selectedEvent = event
                        selectedNode = null
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        Divider()
        Spacer(modifier = Modifier.height(8.dp))

        Text(text = stringResource(id = R.string.snapshot), style = MaterialTheme.typography.titleMedium)
        if (snapshotNodes.isEmpty()) {
            Text(text = stringResource(id = R.string.no_data))
        } else {
            LazyColumn(modifier = Modifier.height(260.dp)) {
                items(filteredNodes) { node ->
                    val isSelected = selectedNode?.id == node.id
                    NodeRow(node = node, isSelected = isSelected) { selectedNode = node }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        Divider()
        Spacer(modifier = Modifier.height(8.dp))

        Text(text = stringResource(id = R.string.details), style = MaterialTheme.typography.titleMedium)
        if (selectedNode == null) {
            Text(text = stringResource(id = R.string.no_data))
        } else {
            NodeDetails(node = selectedNode, nodes = snapshotNodes)
        }
    }
}

@Composable
fun DebugScreen(stats: StatsState, onBack: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Button(onClick = onBack) { Text(text = stringResource(id = R.string.settings_title)) }
            Spacer(modifier = Modifier.width(8.dp))
            Text(text = stringResource(id = R.string.debug_title), style = MaterialTheme.typography.headlineSmall)
        }
        StatRow(label = stringResource(id = R.string.stats_events), value = stats.eventsCount.toString())
        StatRow(label = stringResource(id = R.string.stats_snapshots), value = stats.snapshotsCount.toString())
        StatRow(label = stringResource(id = R.string.stats_avg_nodes), value = String.format("%.2f", stats.averageNodesPerSnapshot))
        StatRow(label = stringResource(id = R.string.stats_last_target), value = stats.lastTargetPackage)
        StatRow(label = stringResource(id = R.string.stats_last_error), value = stats.lastError.ifBlank { "-" })
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(text = label, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun FilterToggle(label: String, state: Boolean, onToggle: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Switch(checked = state, onCheckedChange = onToggle)
        Spacer(modifier = Modifier.width(4.dp))
        Text(text = label)
    }
}

@Composable
private fun EventRow(event: EventRecord, isSelected: Boolean, onClick: () -> Unit) {
    val background = if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.1f) else Color.Transparent
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .background(background)
            .clickable { onClick() },
    ) {
        Column(modifier = Modifier.padding(8.dp)) {
            Text(text = event.eventTypeName)
            Text(text = "${event.packageName} • ${event.className}")
            if (event.text.isNotEmpty()) {
                Text(text = "text: ${event.text.joinToString()}".take(120))
            }
        }
    }
}

@Composable
private fun NodeRow(node: NodeRecord, isSelected: Boolean, onClick: () -> Unit) {
    val background = if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.1f) else Color.Transparent
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .background(background)
            .clickable { onClick() }
            .padding(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Spacer(modifier = Modifier.width((node.depth * 12).dp))
        Column {
            Text(text = node.className ?: "<no class>")
            val summary = buildString {
                if (!node.viewIdResourceName.isNullOrBlank()) append(node.viewIdResourceName)
                if (!node.text.isNullOrBlank()) {
                    if (isNotEmpty()) append(" • ")
                    append(node.text)
                }
                if (!node.contentDescription.isNullOrBlank()) {
                    if (isNotEmpty()) append(" • ")
                    append("cd=${node.contentDescription}")
                }
            }
            if (summary.isNotBlank()) {
                Text(text = summary.take(120), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun NodeDetails(node: NodeRecord?, nodes: List<NodeRecord>) {
    if (node == null) return
    Column(modifier = Modifier.fillMaxWidth()) {
        DetailLine("id", node.id.toString())
        DetailLine("parentId", node.parentId?.toString() ?: "-")
        DetailLine("depth", node.depth.toString())
        DetailLine("class", node.className ?: "-")
        DetailLine("package", node.packageName ?: "-")
        DetailLine("viewId", node.viewIdResourceName ?: "-")
        DetailLine("text", node.text ?: "-")
        DetailLine("textIsMasked", node.textIsMasked.toString())
        DetailLine("textLength", node.textLength.toString())
        DetailLine("contentDescription", node.contentDescription ?: "-")
        DetailLine("paneTitle", node.paneTitle ?: "-")
        DetailLine("stateDescription", node.stateDescription ?: "-")
        DetailLine("hintText", node.hintText ?: "-")
        DetailLine("error", node.error ?: "-")
        DetailLine("bounds", "${node.boundsInScreen}")
        DetailLine("clickable", node.isClickable.toString())
        DetailLine("longClickable", node.isLongClickable.toString())
        DetailLine("scrollable", node.isScrollable.toString())
        DetailLine("checkable", node.isCheckable.toString())
        DetailLine("checked", node.isChecked.toString())
        DetailLine("editable", node.isEditable.toString())
        DetailLine("enabled", node.isEnabled.toString())
        DetailLine("focusable", node.isFocusable.toString())
        DetailLine("focused", node.isFocused.toString())
        DetailLine("selected", node.isSelected.toString())
        DetailLine("visibleToUser", node.isVisibleToUser.toString())
        DetailLine("childCount", node.childCount.toString())
        DetailLine("collectionInfo", node.collectionInfo ?: "-")
        DetailLine("collectionItemInfo", node.collectionItemInfo ?: "-")
        DetailLine("rangeInfo", node.rangeInfo ?: "-")
        DetailLine("actions", node.availableActions.joinToString())
        DetailLine("path", buildNodePath(node, nodes))
    }
}

private fun buildNodePath(node: NodeRecord, nodes: List<NodeRecord>): String {
    val map = nodes.associateBy { it.id }
    val path = ArrayList<String>()
    var current: NodeRecord? = node
    while (current != null) {
        path.add(current.className ?: "<no class>")
        current = current.parentId?.let { map[it] }
    }
    return path.asReversed().joinToString(" > ")
}

@Composable
private fun DetailLine(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Text(text = "$label: ", modifier = Modifier.width(140.dp))
        Text(text = value)
    }
}

@Composable
private fun StatRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth()) {
        Text(text = label, modifier = Modifier.weight(1f))
        Text(text = value)
    }
}
