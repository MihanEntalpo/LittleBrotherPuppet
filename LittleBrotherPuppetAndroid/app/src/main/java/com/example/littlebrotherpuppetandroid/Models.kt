package com.example.littlebrotherpuppetandroid

import androidx.annotation.StringRes

enum class ScriptId {
    MAX_NO_CHANNELS,
    INSTAGRAM_NO_VIDEO,
}

data class ScriptToggleDefinition(
    val key: String,
    @StringRes val titleRes: Int,
    @StringRes val descriptionRes: Int,
)

object InstagramScriptOptionKeys {
    const val RETURN_FROM_REELS_TO_HOME = "return_from_reels_to_home"
    const val RETURN_FROM_EXPANDED_REELS = "return_from_expanded_reels"
}

data class ScriptDefinition(
    val id: ScriptId,
    @StringRes val titleRes: Int,
    @StringRes val descriptionRes: Int,
    val defaultPackageName: String,
    val checkIntervalMs: Long,
    val isImplemented: Boolean,
    val toggleOptions: List<ScriptToggleDefinition> = emptyList(),
)

object ScriptCatalog {
    val definitions: List<ScriptDefinition> = listOf(
        ScriptDefinition(
            id = ScriptId.MAX_NO_CHANNELS,
            titleRes = R.string.script_max_title,
            descriptionRes = R.string.script_max_description,
            defaultPackageName = "ru.oneme.app",
            checkIntervalMs = 100L,
            isImplemented = true,
        ),
        ScriptDefinition(
            id = ScriptId.INSTAGRAM_NO_VIDEO,
            titleRes = R.string.script_instagram_title,
            descriptionRes = R.string.script_instagram_description,
            defaultPackageName = "com.instagram.android",
            checkIntervalMs = 100L,
            isImplemented = true,
            toggleOptions = listOf(
                ScriptToggleDefinition(
                    key = InstagramScriptOptionKeys.RETURN_FROM_REELS_TO_HOME,
                    titleRes = R.string.instagram_option_return_from_reels_title,
                    descriptionRes = R.string.instagram_option_return_from_reels_description,
                ),
                ScriptToggleDefinition(
                    key = InstagramScriptOptionKeys.RETURN_FROM_EXPANDED_REELS,
                    titleRes = R.string.instagram_option_return_from_expanded_title,
                    descriptionRes = R.string.instagram_option_return_from_expanded_description,
                ),
            ),
        ),
    )

    fun definition(id: ScriptId): ScriptDefinition {
        return definitions.first { it.id == id }
    }
}

data class ScriptSettings(
    val packageName: String,
    val enabled: Boolean,
    val options: Map<String, Boolean> = emptyMap(),
) {
    fun option(key: String): Boolean {
        return options[key] ?: false
    }

    fun updateOption(key: String, enabled: Boolean): ScriptSettings {
        return copy(options = options + (key to enabled))
    }
}

data class AppSettings(
    val scripts: Map<ScriptId, ScriptSettings>,
) {
    fun scriptSettings(id: ScriptId): ScriptSettings {
        return scripts[id] ?: ScriptSettings(
            packageName = ScriptCatalog.definition(id).defaultPackageName,
            enabled = false,
            options = ScriptCatalog.definition(id).toggleOptions.associate { option -> option.key to false },
        )
    }

    fun updateScript(id: ScriptId, settings: ScriptSettings): AppSettings {
        return copy(scripts = scripts + (id to settings))
    }

    companion object {
        fun defaults(): AppSettings {
            return AppSettings(
                scripts = ScriptCatalog.definitions.associate { definition ->
                    definition.id to ScriptSettings(
                        packageName = definition.defaultPackageName,
                        enabled = false,
                        options = definition.toggleOptions.associate { option -> option.key to false },
                    )
                },
            )
        }
    }
}

data class StatsState(
    val observedEventsCount: Int = 0,
    val actionsCount: Int = 0,
    val lastEventPackage: String = "",
    val lastEventType: String = "",
    val lastAction: String = "",
    val lastLogMessage: String = "",
    val lastError: String = "",
)
