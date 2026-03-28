package com.example.littlebrotherpuppetandroid

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

@Composable
fun LittleBrotherPuppetApp(
    settings: AppSettings,
    stats: StatsState,
    onOpenAccessibilitySettings: () -> Unit,
    onUpdateScriptSettings: (ScriptId, (ScriptSettings) -> ScriptSettings) -> Unit,
) {
    val tabs = listOf<Any>("main") + ScriptCatalog.definitions
    var selectedTabIndex by rememberSaveable { mutableIntStateOf(0) }

    Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding(),
        ) {
            ScrollableTabRow(selectedTabIndex = selectedTabIndex) {
                Tab(
                    selected = selectedTabIndex == 0,
                    onClick = { selectedTabIndex = 0 },
                    text = { Text(stringResource(R.string.main_tab_title)) },
                )
                ScriptCatalog.definitions.forEachIndexed { index, definition ->
                    Tab(
                        selected = selectedTabIndex == index + 1,
                        onClick = { selectedTabIndex = index + 1 },
                        text = { Text(stringResource(definition.titleRes)) },
                    )
                }
            }

            when (val tab = tabs[selectedTabIndex]) {
                "main" -> HomeScreen(
                    settings = settings,
                    stats = stats,
                    onOpenAccessibilitySettings = onOpenAccessibilitySettings,
                )

                is ScriptDefinition -> ScriptScreen(
                    definition = tab,
                    settings = settings.scriptSettings(tab.id),
                    onOpenAccessibilitySettings = onOpenAccessibilitySettings,
                    onUpdateScriptSettings = { updated ->
                        onUpdateScriptSettings(tab.id) { updated }
                    },
                )
            }
        }
    }
}

@Composable
private fun HomeScreen(
    settings: AppSettings,
    stats: StatsState,
    onOpenAccessibilitySettings: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(text = stringResource(id = R.string.app_name), style = MaterialTheme.typography.headlineSmall)
        Text(text = stringResource(id = R.string.home_description), style = MaterialTheme.typography.bodyMedium)

        Button(onClick = onOpenAccessibilitySettings, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(id = R.string.open_accessibility_settings))
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(text = stringResource(id = R.string.stats_title), style = MaterialTheme.typography.titleMedium)
                StatRow(label = stringResource(id = R.string.stats_events), value = stats.observedEventsCount.toString())
                StatRow(label = stringResource(id = R.string.stats_actions), value = stats.actionsCount.toString())
                StatRow(label = stringResource(id = R.string.stats_last_package), value = stats.lastEventPackage.ifBlank { "-" })
                StatRow(label = stringResource(id = R.string.stats_last_event_type), value = stats.lastEventType.ifBlank { "-" })
                StatRow(label = stringResource(id = R.string.stats_last_action), value = stats.lastAction.ifBlank { "-" })
                StatRow(label = stringResource(id = R.string.stats_last_log), value = stats.lastLogMessage.ifBlank { "-" })
                StatRow(label = stringResource(id = R.string.stats_last_error), value = stats.lastError.ifBlank { "-" })
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = stringResource(id = R.string.enabled_scripts_title),
                    style = MaterialTheme.typography.titleMedium,
                )
                ScriptCatalog.definitions.forEach { definition ->
                    val scriptSettings = settings.scriptSettings(definition.id)
                    val stateLabel = if (scriptSettings.enabled) {
                        stringResource(id = R.string.script_enabled)
                    } else {
                        stringResource(id = R.string.script_disabled)
                    }
                    Text(
                        text = "${stringResource(definition.titleRes)}: $stateLabel (${scriptSettings.packageName})",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(text = stringResource(id = R.string.logcat_title), style = MaterialTheme.typography.titleMedium)
                Text(text = stringResource(id = R.string.logcat_description), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun ScriptScreen(
    definition: ScriptDefinition,
    settings: ScriptSettings,
    onOpenAccessibilitySettings: () -> Unit,
    onUpdateScriptSettings: (ScriptSettings) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(text = stringResource(id = definition.titleRes), style = MaterialTheme.typography.headlineSmall)
        Text(text = stringResource(id = definition.descriptionRes), style = MaterialTheme.typography.bodyMedium)

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(id = R.string.script_enabled_label),
                        modifier = Modifier.weight(1f),
                    )
                    Switch(
                        checked = settings.enabled,
                        onCheckedChange = { enabled ->
                            onUpdateScriptSettings(settings.copy(enabled = enabled))
                        },
                    )
                }

                OutlinedTextField(
                    value = settings.packageName,
                    onValueChange = { packageName ->
                        onUpdateScriptSettings(settings.copy(packageName = packageName.trim()))
                    },
                    label = { Text(stringResource(id = R.string.package_name_label)) },
                    modifier = Modifier.fillMaxWidth(),
                )

                Text(
                    text = stringResource(
                        id = R.string.default_package_template,
                        stringResource(id = definition.titleRes),
                        definition.defaultPackageName,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                )

                definition.toggleOptions.forEach { option ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = stringResource(id = option.titleRes),
                                    modifier = Modifier.weight(1f),
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                                Switch(
                                    checked = settings.option(option.key),
                                    onCheckedChange = { enabled ->
                                        onUpdateScriptSettings(settings.updateOption(option.key, enabled))
                                    },
                                )
                            }
                            Text(
                                text = stringResource(id = option.descriptionRes),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }

                if (!definition.isImplemented && definition.toggleOptions.isEmpty()) {
                    Text(
                        text = stringResource(id = R.string.script_placeholder_note),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }

        Button(onClick = onOpenAccessibilitySettings, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(id = R.string.open_accessibility_settings))
        }
    }
}

@Composable
private fun StatRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}
