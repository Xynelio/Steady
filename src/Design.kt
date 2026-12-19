package io.github.xynelio.steady

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.*
import android.graphics.drawable.*
import android.view.*
import android.widget.*
import android.view.ViewGroup.LayoutParams.*

const val ink = 0xff0a0a0a.toInt()
const val paper = 0xffe8e8e4.toInt()
const val muted = 0xff909090.toInt()
const val line = 0xff262626.toInt()
const val amber = 0xffd6a66a.toInt()
const val sage = 0xffa3c9b3.toInt()
fun Context.dp(n: Int) = (n * resources.displayMetrics.density + .5f).toInt()
fun Context.column() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
fun LinearLayout.label(value: String, size: Float, color: Int = paper) = TextView(context).also {
    it.text = value; it.textSize = size; it.setTextColor(color)
    it.gravity = Gravity.CENTER_VERTICAL
    addView(it, MATCH_PARENT, WRAP_CONTENT)
}
fun View.tap(click: () -> Unit) {
    minimumHeight = context.dp(48)
    background = RippleDrawable(ColorStateList.valueOf(0x24ffffff), null, ColorDrawable(paper))
    setOnClickListener { click() }
}

fun TextView.pill(click: () -> Unit) {
    tap(click)
    minWidth = context.dp(150)
    setPadding(context.dp(28), context.dp(12), context.dp(28), context.dp(12))
    layoutParams.width = WRAP_CONTENT
    val outline = GradientDrawable().apply {
        cornerRadius = context.dp(100).toFloat()
        setColor(ink); setStroke(context.dp(1), 0xff444442.toInt())
    }
    background = RippleDrawable(ColorStateList.valueOf(0x26ffffff), outline, null)
}

class BudgetMeter(context: Context) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeWidth = context.dp(1).toFloat() }
    private var used = 0
    private var total = 1
    private var accent = paper
    fun update(opens: Int, limit: Int, caution: Boolean) {
        used = opens.coerceIn(0, limit); total = limit
        accent = if (caution) paper else sage
        invalidate()
    }
    override fun onDraw(canvas: Canvas) {
        val unit = resources.displayMetrics.density
        canvas.translate(width / 2f, height / 2f)
        if (total <= 14) {
            val spacing = minOf(16f * unit, width.toFloat() / total)
            for (i in 0 until total) {
                paint.style = if (i < used) Paint.Style.FILL else Paint.Style.STROKE
                paint.color = if (i < used) accent else 0xff646462.toInt()
                canvas.drawCircle((i - (total - 1) / 2f) * spacing, 0f, 3f * unit, paint)
            }
        } else {
            val half = minOf(80f * unit, width / 2f)
            paint.style = Paint.Style.FILL; paint.color = line
            canvas.drawRoundRect(-half, -unit, half, unit, unit, unit, paint)
            paint.color = accent
            canvas.drawRoundRect(-half, -unit, half * (2f * used / total - 1f), unit, unit, unit, paint)
        }
    }
}

class Dial(context: Context, minutes: Int) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER; strokeCap = Paint.Cap.ROUND
    }
    private val light = Typeface.create("sans-serif-thin", Typeface.NORMAL)
    private val session = "$minutes min"
    private val bounds = Rect()
    private var fraction = 0f
    private var seconds = -1L
    private var numeral = ""
    private var fill = 0f
    private var halo: Shader? = null
    private val transition = android.animation.ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 420L
        addUpdateListener { fill = it.animatedValue as Float; invalidate() }
    }
    override fun onDetachedFromWindow() { transition.cancel(); super.onDetachedFromWindow() }
    init { isEnabled = false; isFocusable = true }
    override fun getAccessibilityClassName() = Button::class.java.name
    override fun onMeasure(widthSpec: Int, heightSpec: Int) {
        val side = minOf((MeasureSpec.getSize(widthSpec) * .81f).toInt(), context.dp(348))
        setMeasuredDimension(side, side)
    }
    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) = updateHalo()
    private fun updateHalo() {
        if (width <= 0) return
        val tint = sage and 0xffffff
        halo = RadialGradient(0f, 0f, width / 2f,
            intArrayOf(tint or 0x19000000, tint or 0x10000000, tint or 0x20000000, tint),
            floatArrayOf(0f, .53f, .81f, 1f), Shader.TileMode.CLAMP)
    }
    fun update(left: Long, duration: Long) {
        fraction = 1f - left.coerceIn(0L, duration).toFloat() / duration
        val next = (left.coerceAtLeast(0) + 999) / 1000
        if (seconds != next) {
            seconds = next; numeral = next.toString()
            isEnabled = seconds == 0L
            if (isEnabled) transition.start()
            contentDescription = if (isEnabled) "Open for $session" else "Wait $seconds seconds"
        }
        invalidate()
    }
    override fun onDraw(canvas: Canvas) {
        val r = width * .41f
        canvas.translate(width / 2f, height / 2f)
        paint.style = Paint.Style.FILL; paint.shader = halo
        paint.alpha = (60 + 195 * fill).toInt()
        canvas.drawCircle(0f, 0f, width / 2f, paint)
        paint.shader = null; paint.style = Paint.Style.STROKE
        paint.strokeWidth = resources.displayMetrics.density * 2f
        paint.color = line
        canvas.drawCircle(0f, 0f, r, paint)
        paint.color = sage
        canvas.drawArc(-r, -r, r, r, -90f, fraction * 360f, false, paint)
        paint.style = Paint.Style.FILL
        if (!isEnabled) {
            paint.typeface = light
            paint.textSize = r * if (seconds >= 100) .66f else .76f
            paint.color = paper
            paint.textAlign = Paint.Align.LEFT
            paint.getTextBounds(numeral, 0, numeral.length, bounds)
            canvas.drawText(numeral, -bounds.exactCenterX(), -bounds.exactCenterY(), paint)
            return
        }
        paint.alpha = (fill * 46).toInt()
        canvas.drawCircle(0f, 0f, r, paint)
        paint.textAlign = Paint.Align.CENTER
        paint.typeface = Typeface.DEFAULT
        paint.textSize = r * .29f
        paint.color = paper; paint.alpha = (fill * 255).toInt()
        canvas.drawText("Open", 0f, .03f*r, paint)
        paint.textSize = r * .13f
        paint.color = sage; paint.alpha = (fill * 255).toInt()
        canvas.drawText(session, 0f, .37f*r, paint)
    }
}
