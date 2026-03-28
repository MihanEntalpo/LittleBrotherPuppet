package com.example.littlebrotherpuppetandroid

import android.content.Context
import android.content.SharedPreferences

object SettingsStore {
    private const val PREFS_NAME = "little_brother_puppet_settings"

    fun load(context: Context): AppSettings {
        val prefs = prefs(context)
        return AppSettings(
            scripts = ScriptCatalog.definitions.associate { definition ->
                definition.id to ScriptSettings(
                    packageName = prefs.getString(packageKey(definition.id), definition.defaultPackageName)
                        ?: definition.defaultPackageName,
                    enabled = prefs.getBoolean(enabledKey(definition.id), false),
                    options = definition.toggleOptions.associate { option ->
                        option.key to prefs.getBoolean(optionKey(definition.id, option.key), false)
                    },
                )
            },
        )
    }

    fun save(context: Context, settings: AppSettings) {
        val editor = prefs(context).edit()
        for (definition in ScriptCatalog.definitions) {
            val scriptSettings = settings.scriptSettings(definition.id)
            editor.putString(packageKey(definition.id), scriptSettings.packageName)
            editor.putBoolean(enabledKey(definition.id), scriptSettings.enabled)
            for (option in definition.toggleOptions) {
                editor.putBoolean(optionKey(definition.id, option.key), scriptSettings.option(option.key))
            }
        }
        editor.apply()
    }

    fun registerListener(context: Context, listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        prefs(context).registerOnSharedPreferenceChangeListener(listener)
    }

    fun unregisterListener(context: Context, listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        prefs(context).unregisterOnSharedPreferenceChangeListener(listener)
    }

    private fun prefs(context: Context): SharedPreferences {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    private fun packageKey(scriptId: ScriptId): String {
        return "script_${scriptId.name.lowercase()}_package"
    }

    private fun enabledKey(scriptId: ScriptId): String {
        return "script_${scriptId.name.lowercase()}_enabled"
    }

    private fun optionKey(scriptId: ScriptId, optionKey: String): String {
        return "script_${scriptId.name.lowercase()}_option_$optionKey"
    }
}
