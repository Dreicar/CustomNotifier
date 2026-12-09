package com.example.notifier

import android.app.Activity
import android.app.AlertDialog
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.View
import android.widget.*
import java.text.DateFormat
import java.util.Date

class MainActivity : Activity() {
    private val prefs by lazy { getSharedPreferences("vib_prefs", Context.MODE_PRIVATE) }
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var status: TextView
    private val profiles by lazy { ProfileStore(prefs) }
    private lateinit var editor: ProfileEditor
    private lateinit var appsSummary: TextView
    private val refresh = object : Runnable {
        override fun run() { updateStatus(); handler.postDelayed(this, 1000) }
    }
    private var pendingTest: Runnable? = null

    override fun attachBaseContext(newBase: Context) { super.attachBaseContext(AppLanguage.wrap(newBase)) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val scroll = ScrollView(this)
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(16), dp(20), dp(24))
        }
        scroll.addView(content)
        setContentView(scroll)
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or
            View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        // Target 36 enforces edge-to-edge. Keep all controls outside system bars and cutouts.
        scroll.setOnApplyWindowInsetsListener { view, insets ->
            if (Build.VERSION.SDK_INT >= 30) {
                val safe = insets.getInsets(android.view.WindowInsets.Type.systemBars() or
                    android.view.WindowInsets.Type.displayCutout() or android.view.WindowInsets.Type.ime())
                view.setPadding(safe.left, safe.top, safe.right, safe.bottom)
            } else {
                @Suppress("DEPRECATION")
                view.setPadding(insets.systemWindowInsetLeft, insets.systemWindowInsetTop,
                    insets.systemWindowInsetRight, insets.systemWindowInsetBottom)
            }
            insets
        }
        scroll.requestApplyInsets()
        fun label(text: String, size: Float = 16f): TextView = TextView(this).apply {
            this.text = text; textSize = size
            setPadding(0, dp(10), 0, dp(6)); content.addView(this)
        }
        fun button(text: String, action: () -> Unit) = Button(this).apply {
            this.text = text; content.addView(this)
            setOnClickListener { action() }
        }
        label(getString(R.string.app_name), 26f)
        button(getString(R.string.language)) { AppLanguage.choose(this) }
        label(getString(R.string.language_help))
        label(getString(R.string.intro))
        status = label(getString(R.string.checking))
        button(getString(R.string.notification_access)) {
            val detail = Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
                .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME,
                    ComponentName(this, MyNotificationListener::class.java).flattenToString())
            open(detail, Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }
        button(getString(R.string.reconnect)) {
            if (hasAccess()) {
                if (MyNotificationListener.reconnect(this)) {
                    toast(getString(R.string.reconnect_requested))
                } else toast(getString(R.string.reconnect_denied))
            } else toast(getString(R.string.access_first))
        }
        label(getString(R.string.restricted_help))
        button(getString(R.string.app_info)) {
            open(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
        }
        Switch(this).apply {
            text = getString(R.string.enabled)
            isChecked = prefs.getBoolean("enabled", true)
            content.addView(this)
            setOnCheckedChangeListener { _, checked ->
                prefs.edit().putBoolean("enabled", checked).apply()
                if (!checked) VibrationPlayer.stop(this@MainActivity)
            }
        }
        label(getString(R.string.global_profile), 22f)
        editor = ProfileEditor(this, profiles.global())
        savedInstanceState?.getBundle("profile_draft")?.let { editor.restoreDraft(it) }
        content.addView(editor)
        label(getString(R.string.strength_help) + " " +
            if (VibrationPlayer.vibrator(this).hasAmplitudeControl()) getString(R.string.amplitude_supported)
            else getString(R.string.amplitude_unsupported))
        label(getString(R.string.pattern_help))
        button(getString(R.string.save_global)) { readProfile()?.let { profiles.save(null, it); toast(getString(R.string.global_saved)) } }
        button(getString(R.string.test_vibration)) { readPattern()?.let { play(it) } }
        button(getString(R.string.test_delayed)) {
            readPattern()?.let { config ->
                pendingTest?.let { handler.removeCallbacks(it) }
                pendingTest = Runnable { play(config); pendingTest = null }
                handler.postDelayed(pendingTest!!, 5000)
                toast(getString(R.string.test_scheduled))
            }
        }
        button(getString(R.string.stop)) {
            pendingTest?.let { handler.removeCallbacks(it) }; pendingTest = null
            VibrationPlayer.stop(this)
        }
        label(getString(R.string.apps), 22f)
        appsSummary = label("")
        updateAppsSummary()
        button(getString(R.string.choose_apps)) { AppPicker(this, profiles).show(true, { updateAppsSummary() }) }
        button(getString(R.string.app_profile)) {
            AppPicker(this, profiles).show(false, onProfile = { showAppProfile(it) })
        }
        label(getString(R.string.profiles_help))
        label(getString(R.string.test_help))
        label(getString(R.string.system_help))
        button(getString(R.string.sound_settings)) { open(Intent(Settings.ACTION_SOUND_SETTINGS)) }
    }

    override fun onResume() { super.onResume(); handler.post(refresh) }
    override fun onSaveInstanceState(outState: Bundle) {
        if (::editor.isInitialized) outState.putBundle("profile_draft", editor.saveDraft())
        super.onSaveInstanceState(outState)
    }
    override fun onPause() { handler.removeCallbacks(refresh); super.onPause() }
    override fun onDestroy() {
        pendingTest?.let { handler.removeCallbacks(it) }
        super.onDestroy()
    }

    private fun hasAccess(): Boolean {
        val component = ComponentName(this, MyNotificationListener::class.java)
        return if (Build.VERSION.SDK_INT >= 27) {
            getSystemService(NotificationManager::class.java).isNotificationListenerAccessGranted(component)
        } else {
            Settings.Secure.getString(contentResolver, "enabled_notification_listeners")
                ?.split(':')?.contains(component.flattenToString()) == true
        }
    }

    private fun updateStatus() {
        val time = prefs.getLong("last_event_time", 0)
        val locale = resources.configuration.locales[0]
        status.text = listOf(
            getString(R.string.status_access, getString(if (hasAccess()) R.string.allowed else R.string.not_allowed)),
            getString(R.string.status_listener, getString(if (MyNotificationListener.connected) R.string.connected else R.string.disconnected)),
            getString(R.string.status_motor, getString(if (VibrationPlayer.vibrator(this).hasVibrator()) R.string.found else R.string.not_found)),
            getString(R.string.status_events, prefs.getInt("event_count", 0)),
            if (time == 0L) getString(R.string.status_none) else getString(R.string.status_last,
                DateFormat.getDateTimeInstance(DateFormat.DEFAULT, DateFormat.DEFAULT, locale).format(Date(time)),
                prefs.getString("last_package", "")),
            AppLanguage.result(this, prefs.getString("last_result", null))
        ).joinToString("\n")
    }

    private fun readProfile(): VibrationProfile? = try {
        editor.read()
    } catch (e: IllegalArgumentException) { toast(AppLanguage.error(this, e.message)); null }

    private fun readPattern() = readProfile()?.waveform()

    private fun updateAppsSummary() {
        val selection = profiles.selection()
        appsSummary.text = (if (selection.all) getString(R.string.processing_all) else getString(R.string.processing_selected, selection.packages.size)) +
            "\n" + getString(R.string.custom_count, profiles.customPackages().size)
    }

    private fun showAppProfile(app: AppEntry) {
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(8), dp(16), dp(8)) }
        content.addView(TextView(this).apply { text = app.packageName })
        val custom = Switch(this).apply {
            text = getString(R.string.custom_profile)
            isChecked = profiles.custom(app.packageName) != null
        }
        content.addView(custom)
        val appEditor = ProfileEditor(this, profiles.effective(app.packageName))
        content.addView(appEditor)
        appEditor.editable(custom.isChecked)
        custom.setOnCheckedChangeListener { _, checked -> appEditor.editable(checked) }
        content.addView(TextView(this).apply { text = getString(R.string.inherit_help) })
        val scroll = ScrollView(this).apply { addView(content) }
        val dialog = AlertDialog.Builder(this).setTitle(app.label).setView(scroll)
            .setPositiveButton(getString(R.string.save), null).setNeutralButton(getString(R.string.test), null)
            .setNegativeButton(getString(R.string.cancel), null).create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                try {
                    if (custom.isChecked) profiles.save(app.packageName, appEditor.read()) else profiles.reset(app.packageName)
                    updateAppsSummary(); toast(getString(R.string.app_saved)); dialog.dismiss()
                } catch (e: IllegalArgumentException) { toast(AppLanguage.error(this, e.message)) }
            }
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener {
                try { play((if (custom.isChecked) appEditor.read() else profiles.global()).waveform()) }
                catch (e: IllegalArgumentException) { toast(AppLanguage.error(this, e.message)) }
            }
        }
        dialog.show()
    }

    private fun play(config: PatternConfig) {
        try { toast(AppLanguage.result(this, VibrationPlayer.play(this, config))) }
        catch (_: SecurityException) { toast(getString(R.string.denied_settings)) }
    }

    private fun open(intent: Intent, fallback: Intent? = null) {
        try { startActivity(intent) }
        catch (_: android.content.ActivityNotFoundException) {
            if (fallback != null) open(fallback) else toast(getString(R.string.settings_unavailable))
        }
    }
    private fun toast(message: String) { Toast.makeText(this, message, Toast.LENGTH_LONG).show() }
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
}
