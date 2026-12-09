package com.example.notifier

import android.content.SharedPreferences

data class VibrationProfile(
    val pattern: String = PatternConfig.DEFAULT_PATTERN,
    val repeats: Int = PatternConfig.DEFAULT_REPEATS,
    val strength: Int = PatternConfig.DEFAULT_STRENGTH
) {
    fun waveform() = PatternConfig.parse(pattern, repeats, strength)
}

data class AppSelection(val all: Boolean, val packages: Set<String>) {
    fun includes(packageName: String) = all || packageName in packages
}

data class VibrationPreset(val nameRes: Int, val profile: VibrationProfile)

object Presets {
    // Preserve the user's strength when selecting a rhythm in the UI.
    val all = listOf(
        VibrationPreset(R.string.preset_short, VibrationProfile("0,180", 1)),
        VibrationPreset(R.string.preset_double, VibrationProfile("0,250,150,250", 1)),
        VibrationPreset(R.string.preset_triple, VibrationProfile("0,300,150,300,150,300", 1)),
        VibrationPreset(R.string.preset_noticeable, VibrationProfile("0,700,180,700,180,700", 1)),
        VibrationPreset(R.string.preset_long, VibrationProfile("0,1200", 1)),
        VibrationPreset(R.string.preset_original, VibrationProfile())
    )
}

class ProfileStore(private val prefs: SharedPreferences) {
    fun global() = VibrationProfile(
        prefs.getString("vib_pattern", PatternConfig.DEFAULT_PATTERN) ?: PatternConfig.DEFAULT_PATTERN,
        prefs.getInt("vib_repeat", PatternConfig.DEFAULT_REPEATS),
        prefs.getInt("vib_strength", PatternConfig.DEFAULT_STRENGTH))

    fun selection(): AppSelection {
        val packages = prefs.getStringSet("allowed_apps", emptySet())?.toSet() ?: emptySet()
        // Versions 1.1/1.2 used an empty list to mean all apps.
        val all = if (prefs.contains("filter_apps")) !prefs.getBoolean("filter_apps", false)
            else packages.isEmpty()
        return AppSelection(all, packages)
    }

    fun saveSelection(selection: AppSelection) {
        prefs.edit().putBoolean("filter_apps", !selection.all)
            .putStringSet("allowed_apps", selection.packages).apply()
    }

    fun custom(packageName: String): VibrationProfile? {
        val prefix = "profile.$packageName."
        if (!prefs.getBoolean(prefix + "custom", false)) return null
        val base = global()
        return VibrationProfile(prefs.getString(prefix + "pattern", base.pattern) ?: base.pattern,
            prefs.getInt(prefix + "repeats", base.repeats), prefs.getInt(prefix + "strength", base.strength))
    }

    fun effective(packageName: String) = custom(packageName) ?: global()

    fun save(packageName: String?, profile: VibrationProfile) {
        profile.waveform() // Never persist a partial or invalid profile.
        val edit = prefs.edit()
        if (packageName == null) {
            edit.putString("vib_pattern", profile.pattern).putInt("vib_repeat", profile.repeats)
                .putInt("vib_strength", profile.strength)
        } else {
            val prefix = "profile.$packageName."
            edit.putBoolean(prefix + "custom", true).putString(prefix + "pattern", profile.pattern)
                .putInt(prefix + "repeats", profile.repeats).putInt(prefix + "strength", profile.strength)
            edit.putStringSet("custom_apps", customPackages() + packageName)
        }
        edit.apply()
    }

    fun reset(packageName: String) {
        val prefix = "profile.$packageName."
        prefs.edit().remove(prefix + "custom").remove(prefix + "pattern")
            .remove(prefix + "repeats").remove(prefix + "strength")
            .putStringSet("custom_apps", customPackages() - packageName).apply()
    }

    fun customPackages() = prefs.getStringSet("custom_apps", emptySet())?.toSet() ?: emptySet()
}
