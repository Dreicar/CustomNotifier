package com.example.notifier

import android.content.SharedPreferences
import java.lang.reflect.Proxy
import org.junit.Assert.*
import org.junit.Test

class ProfilesTest {
    @Test fun legacyFilterMigratesWithoutExpandingAccess() {
        val prefs = memoryPreferences(mutableMapOf("allowed_apps" to setOf("chat.app")))
        val store = ProfileStore(prefs)
        assertFalse(store.selection().all)
        assertTrue(store.selection().includes("chat.app"))
        assertFalse(store.selection().includes("other.app"))
        store.saveSelection(AppSelection(false, emptySet()))
        assertFalse(store.selection().includes("chat.app"))
        assertFalse(store.selection().includes("other.app"))
        store.saveSelection(AppSelection(true, emptySet()))
        assertTrue(store.selection().includes("other.app"))
    }

    @Test fun legacyEmptyFilterStillMeansAll() {
        assertTrue(ProfileStore(memoryPreferences()).selection().includes("chat.app"))
    }

    @Test fun customProfileIsIsolatedAndResetInheritsLatestDefaults() {
        val store = ProfileStore(memoryPreferences())
        val custom = VibrationProfile("0,700,180", 2, 255)
        store.save("chat.app", custom)
        val changedDefault = VibrationProfile("0,180", 1, 100)
        store.save(null, changedDefault)
        assertEquals(custom, store.effective("chat.app"))
        assertEquals(changedDefault, store.effective("other.app"))
        assertEquals(setOf("chat.app"), store.customPackages())
        store.reset("chat.app")
        assertEquals(changedDefault, store.effective("chat.app"))
        assertTrue(store.customPackages().isEmpty())
    }

    @Test fun invalidProfileDoesNotOverwriteSavedValues() {
        val store = ProfileStore(memoryPreferences())
        val valid = VibrationProfile("0,200", 1, 255)
        store.save("chat.app", valid)
        assertThrows(IllegalArgumentException::class.java) {
            store.save("chat.app", valid.copy(pattern = "0,-100"))
        }
        assertEquals(valid, store.effective("chat.app"))
    }

    @Test fun everyPresetHasFiniteValidWaveformAtBothStrengthModes() {
        for (preset in Presets.all) {
            for (strength in listOf(0, 1, 255)) {
                val config = preset.profile.copy(strength = strength).waveform()
                assertTrue(config.timings.sum() in 1L..30_000L)
                assertTrue(config.amplitudes.any { it != 0 })
            }
        }
    }

    /** Small in-memory preference implementation exercising the production persistence path. */
    private fun memoryPreferences(values: MutableMap<String, Any> = mutableMapOf()): SharedPreferences {
        return Proxy.newProxyInstance(SharedPreferences::class.java.classLoader,
            arrayOf(SharedPreferences::class.java)) { _, method, args ->
            when (method.name) {
                "contains" -> values.containsKey(args!![0])
                "getString", "getInt", "getBoolean", "getStringSet" -> values[args!![0]] ?: args[1]
                "edit" -> {
                    val pending = mutableMapOf<String, Any?>()
                    Proxy.newProxyInstance(SharedPreferences.Editor::class.java.classLoader,
                        arrayOf(SharedPreferences.Editor::class.java)) { editor, edit, arguments ->
                        when {
                            edit.name.startsWith("put") -> { pending[arguments!![0] as String] = arguments[1]; editor }
                            edit.name == "remove" -> { pending[arguments!![0] as String] = null; editor }
                            edit.name == "apply" || edit.name == "commit" -> {
                                pending.forEach { (key, value) -> if (value == null) values.remove(key) else values[key] = value }
                                pending.clear()
                                if (edit.name == "commit") true else null
                            }
                            else -> throw UnsupportedOperationException(edit.name)
                        }
                    }
                }
                else -> throw UnsupportedOperationException(method.name)
            }
        } as SharedPreferences
    }
}
