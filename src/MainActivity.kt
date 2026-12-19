package io.github.xynelio.steady

import android.app.*
import android.content.*
import android.content.pm.ApplicationInfo
import android.content.res.ColorStateList
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.provider.Settings
import android.text.*
import android.view.*
import android.view.ViewGroup.LayoutParams.*
import android.view.inputmethod.EditorInfo
import android.widget.*
import java.time.*
import java.time.format.TextStyle
import java.util.Locale

class MainActivity : Activity() {
    private val store by lazy { Store(this) }
    private lateinit var page: LinearLayout
    private val midnight = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = render()
    }
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        // Also hide tasks created before the upgrade, which retain their old intent flags.
        getSystemService(ActivityManager::class.java).appTasks.forEach { task ->
            runCatching { task.setExcludeFromRecents(true) }
        }
        page = column().apply { setPadding(dp(24), dp(12), dp(24), dp(36)) }
        setContentView(ScrollView(this).apply {
            setBackgroundColor(ink); addView(page)
            setOnApplyWindowInsetsListener { view, insets ->
                val bars = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
                view.setPadding(bars.left, bars.top, bars.right, bars.bottom); insets
            }
        })
    }
    override fun onResume() {
        super.onResume()
        registerReceiver(midnight, IntentFilter(Intent.ACTION_DATE_CHANGED))
        GateService.onConnectionChanged = ::render
        render()
    }
    override fun onPause() {
        GateService.onConnectionChanged = null
        unregisterReceiver(midnight)
        super.onPause()
    }
    private fun row() = LinearLayout(this).also { page.addView(it, MATCH_PARENT, WRAP_CONTENT) }
    private fun View.share() { layoutParams = LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f) }
    private fun section(name: String) {
        page.addView(View(this).apply { setBackgroundColor(line) }, LinearLayout.LayoutParams(MATCH_PARENT, dp(1)).apply { topMargin = dp(20) })
        page.label(name, 12f, muted).apply { letterSpacing = .13f; setPadding(0, dp(22), 0, dp(8)) }
    }
    private fun entry(title: String, value: String, click: () -> Unit) = row().apply {
        gravity = Gravity.CENTER_VERTICAL
        label(title, 17f).share()
        label(value, 17f, if (value == "›") muted else paper).layoutParams.width = WRAP_CONTENT
        tap(click)
    }
    private fun appTitle(pkg: String) = runCatching {
        packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
    }.getOrDefault(pkg)
    private fun xiaomiSetup(configured: Boolean) {
        val security = "com.miui.securitycenter"
        val info = try {
            packageManager.getApplicationInfo(security, 0)
        } catch (_: android.content.pm.PackageManager.NameNotFoundException) {
            return
        }
        if (!showXiaomiHelp(info.flags and ApplicationInfo.FLAG_SYSTEM != 0,
                GateService.connected, configured, store.hasEnabled)) return
        page.label("Keep Steady running", 17f).setPadding(0, dp(18), 0, dp(6))
        page.label("MIUI and HyperOS can stop blocking when you clear recent apps.\n\n" +
            "1. Allow Background autostart for Steady.\n" +
            "2. Set Battery saver to No restrictions.\n" +
            "3. In Security, go to ⚙ → Boost speed → Lock apps and turn on Steady. This is the background lock, not the password lock.", 14f, muted)
        val launch = packageManager.getLaunchIntentForPackage(security) ?: return
        page.label("Open Security", 15f, sage).apply {
            tap {
                try {
                    startActivity(launch)
                } catch (_: ActivityNotFoundException) {
                    Toast.makeText(this@MainActivity, "Open Security from your launcher.", Toast.LENGTH_LONG).show()
                } catch (_: SecurityException) {
                    Toast.makeText(this@MainActivity, "Open Security from your launcher.", Toast.LENGTH_LONG).show()
                }
            }
        }
    }
    private fun render() {
        page.removeAllViews()
        val day = store.day(); val rules = store.rules; val limit = rules.limitFor(day)
        val connected = GateService.connected
        val service = ComponentName(this, GateService::class.java)
        val configured = connected || Settings.Secure.getString(contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES).orEmpty().split(':')
            .any { ComponentName.unflattenFromString(it) == service }
        row().apply {
            gravity = Gravity.CENTER_VERTICAL
            label("Steady", 27f).share()
            label(if (connected) "●" else if (configured) "Reconnect" else "Enable", 15f, if (connected) paper else amber).apply {
                layoutParams.width = WRAP_CONTENT; minWidth = dp(48); gravity = Gravity.END or Gravity.CENTER_VERTICAL
                contentDescription = when {
                    connected -> "Steady connected. Accessibility settings"
                    configured -> "Reconnect Steady in Accessibility"
                    else -> "Enable Steady in Accessibility"
                }
                tap { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
            }
        }
        if (configured) store.markEnabled()
        if (!connected && configured) {
            page.label("Blocking is paused. Accessibility is enabled but Steady isn’t connected. If this persists, tap Reconnect and switch Steady off and back on.", 14f, amber)
        } else if (!configured) {
            page.label("Accessibility lets Steady identify apps. It doesn’t read screen text. All data stays on this device.", 14f, muted)
        }
        if (!connected) xiaomiSetup(configured)
        if (!store.hasEnabled && android.os.Build.VERSION.SDK_INT >= 33) {
            page.label("If Android says “Controlled by Restricted Setting” after you tap Enable, open App info → ⋮ → Allow restricted settings. Only do this if you trust this installation. Then return here and tap Enable again.", 14f, muted)
            page.label("Open App info", 15f, sage).apply {
                tap { startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:$packageName"))) }
            }
        }
        val stats = row().apply { setPadding(0, dp(30), 0, dp(20)) }
        fun stat(value: String, caption: String, color: Int) {
            val box = column(); stats.addView(box); box.share()
            box.label(value, 29f, color).typeface = android.graphics.Typeface.create("sans-serif-light", 0)
            box.label(caption, 14f, muted)
        }
        stat("${day.opens} / $limit", "Opens today", if (day.opens > limit) amber else paper)
        stat("${day.streak} " + if (day.streak == 1L) "day" else "days", if (day.broken) "Streak ended" else "Streak", paper)
        val track = row().apply { setBackgroundColor(line) }
        track.weightSum = limit.toFloat()
        track.addView(View(this).apply { setBackgroundColor(if (day.broken) amber else paper) },
            LinearLayout.LayoutParams(0, dp(3), day.opens.coerceAtMost(limit).toFloat()))
        section("SESSION")
        entry("Opening delay", "${rules.delay} s") {
            editNumber("Opening delay", "seconds", rules.delay, 300) { n, _ -> save(store.rules.copy(delay = n)) }
        }
        entry("Session length", "${rules.minutes} min") {
            editNumber("Session length", "minutes", rules.minutes, 180) { n, _ -> save(store.rules.copy(minutes = n)) }
        }
        section("DAILY LIMITS")
        val week = row()
        for (dayOfWeek in DayOfWeek.values()) {
            val name = dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
            val today = dayOfWeek == LocalDate.ofEpochDay(day.date).dayOfWeek
            val value = rules.limits.getValue(dayOfWeek)
            val cell = column(); week.addView(cell); cell.share()
            cell.label(name.take(1), 13f, if (today) paper else muted).gravity = Gravity.CENTER
            cell.label(value.toString(), 16f).apply {
                gravity = Gravity.CENTER; minHeight = dp(36)
                setAutoSizeTextTypeUniformWithConfiguration(10, 16, 1, android.util.TypedValue.COMPLEX_UNIT_SP)
            }
            if (today) cell.addView(View(this).apply { setBackgroundColor(paper) }, MATCH_PARENT, dp(2))
            cell.contentDescription = "$name, $value opens" + if (today) ", today" else ""
            cell.tap {
                val copy = when (dayOfWeek) {
                    DayOfWeek.MONDAY -> "Apply to all weekdays"
                    DayOfWeek.SATURDAY -> "Apply to Sunday too"
                    else -> null
                }
                editNumber(name, "shared opens", value, 999, copy) { n, all ->
                    val end = if (!all) dayOfWeek.value else if (dayOfWeek == DayOfWeek.MONDAY) 5 else 7
                    val current = store.rules
                    save(current.copy(limits = current.limits.mapValues { (d, old) -> if (d.value in dayOfWeek.value..end) n else old }))
                }
            }
        }
        page.addView(Switch(this).apply {
            text = "Block at daily limit"
            setTextColor(paper); textSize = 16f; minHeight = dp(52)
            isChecked = rules.strict
            setOnCheckedChangeListener { _, checked -> save(store.rules.copy(strict = checked)) }
        }, MATCH_PARENT, WRAP_CONTENT)
        page.label(if (rules.strict) "Active sessions can finish. No new sessions until midnight."
            else "Extra opens are allowed but end your streak.", 14f, muted)
        section("RESTRICTED APPS")
        store.apps.map { it to appTitle(it) }.sortedBy { it.second.lowercase() }.forEach { (pkg, name) ->
            entry(name, "›") {
                AlertDialog.Builder(this).setTitle("Remove $name?").setMessage("Steady will no longer pause this app.")
                    .setNegativeButton("Cancel", null).setPositiveButton("Remove") { _, _ -> save(apps = store.apps - pkg) }.show()
            }
        }
        page.label("＋  Add apps", 17f).tap { chooseApps() }
    }
    private fun save(rules: Rules = store.rules, apps: Set<String> = store.apps) {
        store.save(rules, apps); render()
    }
    private fun editNumber(title: String, unit: String, initial: Int, max: Int, copy: String? = null, commit: (Int, Boolean) -> Unit) {
        val box = column().apply { setPadding(dp(22), dp(12), dp(22), 0) }
        box.label("1–$max $unit", 15f, muted)
        val input = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_NUMBER; imeOptions = EditorInfo.IME_ACTION_DONE
            setText(initial.toString()); selectAll(); backgroundTintList = ColorStateList.valueOf(paper)
        }
        box.addView(input)
        val check = CheckBox(this).apply { text = copy; buttonTintList = ColorStateList.valueOf(paper) }
        if (copy != null) box.addView(check)
        val dialog = AlertDialog.Builder(this).setTitle(title).setView(box).setNegativeButton("Cancel", null).setPositiveButton("Done", null).create()
        fun finishEdit() {
            val n = input.text.toString().toIntOrNull()
            if (n == null || n !in 1..max) { input.error = "Enter 1–$max"; return }
            commit(n, check.isChecked); dialog.dismiss()
        }
        input.setOnEditorActionListener { _, action, _ -> (action == EditorInfo.IME_ACTION_DONE).also { if (it) finishEdit() } }
        input.requestFocus(); dialog.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE)
        dialog.show(); dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener { finishEdit() }
    }
    private fun chooseApps() {
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val excluded = packageManager.queryIntentActivities(home, 0).map { it.activityInfo.packageName } +
            listOf(packageName, "com.android.settings", "com.android.systemui", "com.android.permissioncontroller")
        val launch = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = packageManager.queryIntentActivities(launch, 0).map { it.activityInfo.packageName to it.loadLabel(packageManager).toString() }
            .distinctBy { it.first }.filterNot { it.first in excluded }.sortedBy { it.second.lowercase() }
        val box = column()
        val search = EditText(this).apply { hint = "Search apps"; setSingleLine(); backgroundTintList = ColorStateList.valueOf(paper) }
        box.addView(search, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { setMargins(dp(20), 0, dp(20), 0) })
        val list = ListView(this).apply { choiceMode = AbsListView.CHOICE_MODE_MULTIPLE; divider = ColorDrawable(line); dividerHeight = 1 }
        box.addView(list, MATCH_PARENT, dp(340))
        fun filter(query: String) {
            val rows = apps.filter { it.second.contains(query, true) }
            list.adapter = ArrayAdapter(this, android.R.layout.simple_list_item_multiple_choice, rows.map { it.second })
            val chosen = store.apps
            rows.forEachIndexed { i, item -> list.setItemChecked(i, item.first in chosen) }
            list.setOnItemClickListener { _, _, i, _ ->
                val pkg = rows[i].first
                save(apps = if (list.isItemChecked(i)) store.apps + pkg else store.apps - pkg)
            }
        }
        filter("")
        search.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable) = filter(s.toString())
            override fun beforeTextChanged(s: CharSequence, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence, start: Int, before: Int, count: Int) {}
        })
        AlertDialog.Builder(this).setTitle("Restricted apps").setView(box).setPositiveButton("Done", null).show()
    }
}
