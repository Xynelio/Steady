package io.github.xynelio.steady

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.content.*
import android.graphics.PixelFormat
import android.os.*
import android.view.*
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityWindowInfo.TYPE_APPLICATION
import android.widget.*

class GateService : AccessibilityService() {
    // Service and dashboard share a process and the main thread. Never persist liveness.
    companion object {
        var connected = false
            private set
        var onConnectionChanged: (() -> Unit)? = null
        private fun connection(value: Boolean) {
            if (connected == value) return
            connected = value
            onConnectionChanged?.invoke()
        }
    }
    private val store by lazy { Store(this) }
    private val wm by lazy { getSystemService(WindowManager::class.java) }
    private val handler = Handler(Looper.getMainLooper())
    private var overlay: View? = null
    private var waitUntil: Long? = null
    private var active: String? = null
    private val check = Runnable { evaluate() }
    private val screen = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SCREEN_OFF -> hideOverlay()
                Intent.ACTION_DATE_CHANGED -> refreshPrompt?.invoke()
                else -> schedule()
            }
        }
    }
    private var refreshPrompt: (() -> Unit)? = null
    private var registered = false
    override fun onServiceConnected() {
        store.markEnabled()
        if (!registered) {
            registerReceiver(screen, IntentFilter(Intent.ACTION_SCREEN_OFF).apply {
                addAction(Intent.ACTION_USER_PRESENT)
                addAction(Intent.ACTION_DATE_CHANGED)
            })
            registered = true
        }
        connection(true)
        schedule()
    }
    private fun schedule() {
        handler.removeCallbacks(check)
        handler.postDelayed(check, 90)
    }
    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        if (active != null || pkg in store.apps) schedule()
    }
    private fun screenLocked() = !getSystemService(PowerManager::class.java).isInteractive ||
        getSystemService(KeyguardManager::class.java).isKeyguardLocked
    private fun foreground(): String? {
        val apps = windows.filter { it.type == TYPE_APPLICATION }
        return (apps.firstOrNull { it.isFocused } ?: apps.firstOrNull())?.root?.packageName?.toString()
    }
    private fun evaluate(retry: Boolean = true) {
        if (screenLocked()) { hideOverlay(); return }
        val pkg = foreground()
        if (pkg == null && retry) {
            handler.postDelayed({ evaluate(false) }, 200); return
        }
        if (pkg == null || pkg !in store.apps) { clear(); return }
        if (active != pkg) { clear(); active = pkg }
        val left = Store.sessions.remaining(pkg, SystemClock.elapsedRealtime())
        if (left > 0) {
            handler.removeCallbacks(check); handler.postDelayed(check, left)
        } else if (overlay == null) show(pkg)
    }
    private fun show(pkg: String) {
        val rules = store.rules
        val title = runCatching { packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString() }.getOrDefault(pkg)
        val panel = column().apply {
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(20), dp(24), dp(20), dp(24))
        }
        val view = ScrollView(this).apply {
            isFillViewport = true; addView(panel); setBackgroundColor(ink)
            isVerticalScrollBarEnabled = false
            setOnApplyWindowInsetsListener { view, insets ->
                val bars = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
                view.setPadding(bars.left, bars.top, bars.right, bars.bottom); insets
            }
        }
        fun gap(weight: Float) = panel.addView(Space(this), LinearLayout.LayoutParams(1, 0, weight))
        gap(1f)
        panel.label(title, 23f).apply {
            gravity = Gravity.CENTER; letterSpacing = .025f; setPadding(0, 0, 0, dp(12))
        }
        val allow = Dial(this, rules.minutes)
        panel.addView(allow, -2, -2)
        val meter = BudgetMeter(this)
        panel.addView(meter, LinearLayout.LayoutParams(-1, dp(16)).apply { topMargin = dp(10) })
        val status = panel.label("", 15f, muted).apply {
            gravity = Gravity.CENTER; setPadding(0, dp(9), 0, 0)
        }
        val warning = panel.label("", 18f, sage).apply {
            gravity = Gravity.CENTER; setPadding(0, dp(18), 0, 0); minHeight = dp(52)
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        val duration = rules.delay * 1000L
        val until = waitUntil ?: (SystemClock.elapsedRealtime() + duration)
        fun updateDay(): Day {
            val day = store.day()
            val limit = rules.limitFor(day)
            allow.visibility = if (rules.blocksNewSession(day)) View.GONE else View.VISIBLE
            status.text = "${day.opens} of $limit ${if (limit == 1) "open" else "opens"} today"
            meter.update(day.opens, limit, rules.wouldBreak(day) || day.broken)
            warning.text = when {
                rules.blocksNewSession(day) -> "Daily limit reached\nNew sessions start at midnight"
                day.broken -> "Streak ended today"
                rules.wouldBreak(day) && day.streak > 0 -> "End your ${day.streak}-day streak?"
                rules.wouldBreak(day) -> "Go over today’s limit?"
                else -> ""
            }
            return day
        }
        var displayed = updateDay()
        allow.setOnClickListener action@{
            if (overlay !== view || SystemClock.elapsedRealtime() < until) return@action
            if (screenLocked()) { hideOverlay(); return@action }
            if (foreground() != pkg || pkg !in store.apps || rules != store.rules) {
                clear(); schedule(); return@action
            }
            val day = updateDay()
            if (rules.blocksNewSession(day)) return@action
            if (rules.wouldBreak(day) && !rules.wouldBreak(displayed)) {
                displayed = day; return@action
            }
            store.record(Store.sessions.confirm(pkg, SystemClock.elapsedRealtime(), day, rules))
            clear(); active = pkg; schedule()
        }
        panel.label("close", 16f).apply {
            gravity = Gravity.CENTER
            pill { if (this@GateService.overlay === view) { performGlobalAction(GLOBAL_ACTION_HOME); clear(); schedule() } }
        }
        gap(1.15f)
        fun tick() {
            if (overlay !== view) return
            val left = until - SystemClock.elapsedRealtime()
            allow.update(left, duration)
            if (left > 0) handler.postDelayed({ tick() }, minOf((duration / 850).coerceIn(33L, 100L), left, (left - 1) % 1000 + 1))
            else displayed = updateDay()
        }
        val params = WindowManager.LayoutParams(-1, -1, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL, PixelFormat.OPAQUE).apply {
            setFitInsetsTypes(0)
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        }
        wm.addView(view, params)
        overlay = view
        waitUntil = until.takeUnless { rules.blocksNewSession(displayed) }
        refreshPrompt = {
            if (rules.blocksNewSession(displayed)) {
                // Start a fresh countdown when the new day's budget becomes available.
                clear(); evaluate()
            } else displayed = updateDay()
        }
        if (!rules.blocksNewSession(displayed)) tick()
    }
    private fun clear() {
        hideOverlay()
        active = null; waitUntil = null
    }
    private fun hideOverlay() {
        handler.removeCallbacksAndMessages(null)
        overlay?.let { wm.removeView(it) }
        refreshPrompt = null
        overlay = null
    }
    override fun onInterrupt() = clear()
    override fun onUnbind(intent: Intent?): Boolean { connection(false); clear(); return super.onUnbind(intent) }
    override fun onDestroy() {
        connection(false)
        clear()
        if (registered) unregisterReceiver(screen)
        super.onDestroy()
    }
}
