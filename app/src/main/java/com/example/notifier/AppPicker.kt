package com.example.notifier

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.drawable.Drawable
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.view.ViewGroup
import android.widget.*
import java.text.Collator

data class AppEntry(val packageName: String, val label: String, val icon: Drawable?)

/** Launcher apps plus previously selected/observed packages, without QUERY_ALL_PACKAGES. */
class AppPicker(private val activity: Activity, private val store: ProfileStore) {
    private val prefs = activity.getSharedPreferences("vib_prefs", Activity.MODE_PRIVATE)

    fun show(select: Boolean, onSelectionChanged: () -> Unit = {}, onProfile: (AppEntry) -> Unit = {}) {
        val selection = store.selection()
        val selected = selection.packages.toMutableSet()
        val content = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), 0, dp(16), 0) }
        val all = Switch(activity).apply { text = activity.getString(R.string.all_apps); isChecked = selection.all }
        if (select) content.addView(all)
        val search = EditText(activity).apply { hint = activity.getString(R.string.app_search); setSingleLine(true) }
        content.addView(search)
        val hint = TextView(activity).apply { text = activity.getString(R.string.apps_loading) }
        content.addView(hint)
        val list = ListView(activity)
        content.addView(list, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(340)))
        val builder = AlertDialog.Builder(activity).setTitle(if (select) activity.getString(R.string.app_selection) else activity.getString(R.string.app_settings))
            .setView(content).setNegativeButton(activity.getString(R.string.close), null)
        if (select) builder.setPositiveButton(activity.getString(R.string.save)) { _, _ ->
            store.saveSelection(AppSelection(all.isChecked, selected.toSet()))
            onSelectionChanged()
        }
        val dialog = builder.create()
        var adapter: AppAdapter? = null
        all.setOnCheckedChangeListener { _, checked ->
            list.isEnabled = !checked
            list.alpha = if (checked) 0.5f else 1f
            hint.text = if (checked) activity.getString(R.string.all_apps_hint) else activity.getString(R.string.selected_count, selected.size)
            adapter?.notifyDataSetChanged()
        }
        list.isEnabled = !select || !all.isChecked
        list.alpha = if (list.isEnabled) 1f else 0.5f
        list.setOnItemClickListener { _, _, position, _ ->
            val entry = adapter?.getItem(position) ?: return@setOnItemClickListener
            if (select) {
                if (!selected.add(entry.packageName)) selected.remove(entry.packageName)
                hint.text = activity.getString(R.string.selected_count, selected.size)
                adapter?.notifyDataSetChanged()
            } else {
                dialog.dismiss()
                onProfile(entry)
            }
        }
        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(text: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(text: CharSequence?, start: Int, before: Int, count: Int) { adapter?.search(text.toString()) }
            override fun afterTextChanged(text: Editable?) {}
        })
        dialog.show()
        Thread {
            val entries = try { loadApps() } catch (_: RuntimeException) { emptyList() }
            activity.runOnUiThread {
                if (!dialog.isShowing || activity.isDestroyed) return@runOnUiThread
                adapter = AppAdapter(entries, selected, select, { all.isChecked })
                list.adapter = adapter
                adapter?.search(search.text.toString())
                hint.text = if (entries.isEmpty()) activity.getString(R.string.apps_load_failed)
                    else if (select && all.isChecked) activity.getString(R.string.all_apps_hint)
                    else if (select) activity.getString(R.string.selected_count, selected.size)
                    else activity.getString(R.string.choose_profile_hint)
                // Never replace a saved selection with an empty list after a loading failure.
                if (select && entries.isEmpty()) dialog.getButton(AlertDialog.BUTTON_POSITIVE).isEnabled = false
            }
        }.start()
    }

    @Suppress("DEPRECATION")
    private fun loadApps(): List<AppEntry> {
        val pm = activity.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val entries = pm.queryIntentActivities(intent, 0).map { info ->
            AppEntry(info.activityInfo.packageName, info.loadLabel(pm).toString(), info.loadIcon(pm))
        }.associateBy { it.packageName }.toMutableMap()
        val known = store.selection().packages + store.customPackages() +
            (prefs.getStringSet("observed_apps", emptySet())?.toSet() ?: emptySet())
        for (pkg in known) {
            if (pkg in entries) continue
            entries[pkg] = try {
                val info = pm.getApplicationInfo(pkg, 0)
                AppEntry(pkg, pm.getApplicationLabel(info).toString(), pm.getApplicationIcon(info))
            } catch (_: android.content.pm.PackageManager.NameNotFoundException) { AppEntry(pkg, pkg, null) }
        }
        entries.remove(activity.packageName)
        val collator = Collator.getInstance(activity.resources.configuration.locales[0])
        return entries.values.sortedWith { a, b -> collator.compare(a.label, b.label) }
    }

    private inner class AppAdapter(
        private val entries: List<AppEntry>, private val selected: Set<String>,
        private val selecting: Boolean, private val all: () -> Boolean
    ) : BaseAdapter() {
        private var visible = entries
        fun search(query: String) {
            visible = entries.filter { it.label.contains(query, true) || it.packageName.contains(query, true) }
            notifyDataSetChanged()
        }
        override fun getCount() = visible.size
        override fun getItem(position: Int) = visible[position]
        override fun getItemId(position: Int) = position.toLong()
        override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
            val entry = getItem(position)
            return LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = android.view.Gravity.CENTER_VERTICAL
                setPadding(dp(4), dp(8), dp(4), dp(8))
                addView(ImageView(activity).apply {
                    setImageDrawable(entry.icon ?: activity.packageManager.defaultActivityIcon)
                    importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                }, LinearLayout.LayoutParams(dp(40), dp(40)))
                addView(TextView(activity).apply {
                    text = "${entry.label}\n${entry.packageName}" +
                        if (!selecting && store.custom(entry.packageName) != null) "\n" + activity.getString(R.string.custom_badge) else ""
                    setPadding(dp(10), 0, dp(6), 0)
                }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
                if (selecting) addView(CheckBox(activity).apply {
                    isChecked = all() || entry.packageName in selected
                    isClickable = false; isFocusable = false
                    importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                })
            }
        }
    }

    private fun dp(value: Int) = (value * activity.resources.displayMetrics.density).toInt()
}
