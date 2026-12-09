package com.example.notifier

import android.app.AlertDialog
import android.content.Context
import android.os.Bundle
import android.text.InputType
import android.view.View
import android.widget.*

/** Shared editor for the default profile and per-application overrides. */
class ProfileEditor(context: Context, initial: VibrationProfile) : LinearLayout(context) {
    private val pattern = EditText(context)
    private val repeats = EditText(context)
    private val systemStrength = Switch(context)
    private val strength = SeekBar(context)
    private val strengthLabel = TextView(context)

    init {
        orientation = VERTICAL
        heading(context.getString(R.string.pattern_label), pattern)
        pattern.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        pattern.setText(initial.pattern)
        heading(context.getString(R.string.repeats_label), repeats)
        repeats.inputType = InputType.TYPE_CLASS_NUMBER
        repeats.setText(initial.repeats.toString())
        systemStrength.text = context.getString(R.string.system_strength)
        systemStrength.isChecked = initial.strength == 0
        addView(systemStrength)
        addView(strengthLabel)
        strength.max = 254
        strength.progress = (if (initial.strength == 0) 255 else initial.strength).coerceIn(1, 255) - 1
        strength.contentDescription = context.getString(R.string.strength_accessibility)
        addView(strength)
        strength.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(bar: SeekBar?, value: Int, fromUser: Boolean) { updateStrength() }
            override fun onStartTrackingTouch(bar: SeekBar?) {}
            override fun onStopTrackingTouch(bar: SeekBar?) {}
        })
        systemStrength.setOnCheckedChangeListener { _, _ -> updateStrength() }
        updateStrength()
        addView(Button(context).apply {
            text = context.getString(R.string.choose_preset)
            setOnClickListener { choosePreset() }
        })
    }

    private fun heading(text: String, field: EditText) {
        field.id = View.generateViewId()
        addView(TextView(context).apply { this.text = text; labelFor = field.id })
        addView(field)
    }

    private fun selectedStrength() = if (systemStrength.isChecked) 0 else strength.progress + 1

    private fun updateStrength() {
        strength.isEnabled = !systemStrength.isChecked && isEnabled
        strengthLabel.text = if (systemStrength.isChecked) context.getString(R.string.strength_system_label) else context.getString(R.string.strength_value, strength.progress + 1)
    }

    fun read(): VibrationProfile {
        val count = repeats.text.toString().toIntOrNull()
        require(count != null && count in 1..10) { "error_repeat" }
        return VibrationProfile(pattern.text.toString(), count, selectedStrength()).also { it.waveform() }
    }

    fun saveDraft() = Bundle().apply {
        putString("pattern", pattern.text.toString())
        putString("repeats", repeats.text.toString())
        putBoolean("system", systemStrength.isChecked)
        putInt("strength", strength.progress)
    }

    fun restoreDraft(draft: Bundle) {
        draft.getString("pattern")?.let { pattern.setText(it) }
        draft.getString("repeats")?.let { repeats.setText(it) }
        strength.progress = draft.getInt("strength", strength.progress).coerceIn(0, 254)
        systemStrength.isChecked = draft.getBoolean("system", systemStrength.isChecked)
        updateStrength()
    }

    fun editable(editable: Boolean) {
        isEnabled = editable
        for (index in 0 until childCount) getChildAt(index).isEnabled = editable
        alpha = if (editable) 1f else 0.5f
        updateStrength()
    }

    private fun choosePreset() {
        var selected = 0
        val dialog = AlertDialog.Builder(context).setTitle(context.getString(R.string.presets))
            .setSingleChoiceItems(Presets.all.map { context.getString(it.nameRes) }.toTypedArray(), selected) { _, index -> selected = index }
            .setPositiveButton(context.getString(R.string.apply)) { _, _ ->
                val profile = Presets.all[selected].profile
                pattern.setText(profile.pattern)
                repeats.setText(profile.repeats.toString())
                Toast.makeText(context, context.getString(R.string.preset_applied), Toast.LENGTH_SHORT).show()
            }
            .setNeutralButton(context.getString(R.string.test), null).setNegativeButton(context.getString(R.string.cancel), null).create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener {
                try {
                    val config = Presets.all[selected].profile.copy(strength = selectedStrength()).waveform()
                    Toast.makeText(context, AppLanguage.result(context, VibrationPlayer.play(context, config)), Toast.LENGTH_SHORT).show()
                } catch (_: SecurityException) {
                    Toast.makeText(context, context.getString(R.string.vibration_denied), Toast.LENGTH_SHORT).show()
                }
            }
        }
        dialog.show()
    }
}
