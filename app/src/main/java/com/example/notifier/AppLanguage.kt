package com.example.notifier

import android.app.Activity
import android.app.AlertDialog
import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import java.util.Locale

object AppLanguage {
    private val tags = listOf("", "ru", "en")

    fun wrap(base: Context): Context {
        // Android 13+ applies and persists per-app locales for all components itself.
        if (Build.VERSION.SDK_INT >= 33) return base
        val tag = base.getSharedPreferences("vib_prefs", Context.MODE_PRIVATE).getString("app_language", "") ?: ""
        if (tag !in tags || tag.isEmpty()) return base
        val configuration = Configuration(base.resources.configuration)
        configuration.setLocale(Locale.forLanguageTag(tag))
        return base.createConfigurationContext(configuration)
    }

    fun choose(activity: Activity) {
        val selected = if (Build.VERSION.SDK_INT >= 33) {
            val locales = activity.getSystemService(LocaleManager::class.java).applicationLocales
            if (locales.isEmpty) "" else locales[0].language
        } else activity.getSharedPreferences("vib_prefs", Context.MODE_PRIVATE).getString("app_language", "") ?: ""
        val names = arrayOf(activity.getString(R.string.language_system), "Русский", "English")
        AlertDialog.Builder(activity).setTitle(R.string.language_title)
            .setSingleChoiceItems(names, tags.indexOf(selected).coerceAtLeast(0)) { dialog, index ->
                dialog.dismiss()
                val tag = tags[index]
                if (tag == selected) return@setSingleChoiceItems
                if (Build.VERSION.SDK_INT >= 33) {
                    activity.getSystemService(LocaleManager::class.java).applicationLocales = LocaleList.forLanguageTags(tag)
                } else {
                    activity.getSharedPreferences("vib_prefs", Context.MODE_PRIVATE)
                        .edit().putString("app_language", tag).apply()
                    activity.recreate()
                }
            }.setNegativeButton(R.string.cancel, null).show()
    }

    fun error(context: Context, message: String?): String {
        val code = legacyMessages[message] ?: message
        val id = when (code) {
            "error_repeat" -> R.string.error_repeat
            "error_strength" -> R.string.error_strength
            "error_segments" -> R.string.error_segments
            "error_duration" -> R.string.error_duration
            "error_pulse" -> R.string.error_pulse
            "error_total" -> R.string.error_total
            else -> R.string.error_pattern
        }
        return context.getString(id)
    }

    fun result(context: Context, message: String?): String {
        if (message?.startsWith("invalid:") == true) {
            return context.getString(R.string.invalid_settings, error(context, message.removePrefix("invalid:")))
        }
        if (message?.startsWith("Ошибка настройки: ") == true) {
            return context.getString(R.string.invalid_settings, error(context, message.removePrefix("Ошибка настройки: ")))
        }
        val id = when (legacyMessages[message] ?: message) {
            "sent" -> R.string.sent
            "no_motor" -> R.string.no_motor
            "silent" -> R.string.silent
            "dnd" -> R.string.dnd
            "listener_ready" -> R.string.listener_ready
            "disabled" -> R.string.disabled
            "duplicate" -> R.string.duplicate
            "summary" -> R.string.summary
            "ongoing" -> R.string.ongoing
            "not_selected" -> R.string.not_selected
            "blocked" -> R.string.blocked
            "burst" -> R.string.burst
            "denied_permission" -> R.string.denied_permission
            null, "waiting" -> R.string.waiting
            else -> R.string.old_result
        }
        return context.getString(id)
    }
}
