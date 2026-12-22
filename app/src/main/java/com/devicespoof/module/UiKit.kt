package com.devicespoof.module

import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.view.Display
import android.text.InputType
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.VelocityTracker
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.view.Window
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

object Loc {
    private fun systemLang(): String = try {
        val list = android.content.res.Resources.getSystem().configuration.locales
        list[0].language
    } catch (_: Throwable) {
        java.util.Locale.getDefault().language
    }

    val english: Boolean
        get() = systemLang().startsWith("en", ignoreCase = true)

    fun s(zh: String, en: String): String = if (english) en else zh
}

object Ui {
    val BG = Color.parseColor("#C7D1DA")
    val CARD = Color.parseColor("#F1F2ED")
    val INPUT_BG = Color.parseColor("#FFFFFF")
    val INPUT_BORDER = Color.parseColor("#DCE2E4")
    val TEXT = Color.parseColor("#2A2E35")
    val TEXT_SOFT = Color.parseColor("#4A505A")
    val MUTED = Color.parseColor("#8A93A0")
    val LINE = Color.parseColor("#E1E5E2")
    val DIVIDER = Color.parseColor("#C3CAC6")
    val GREEN = Color.parseColor("#1FA84A")
    val GRAY = Color.parseColor("#9AA2AE")
    val RED = Color.parseColor("#E5484D")
    val PRIMARY = Color.parseColor("#2F3540")
    val PRIMARY_TEXT = Color.parseColor("#F5F6F4")
    val SOFT_BG = Color.parseColor("#E6EBED")
}

fun Context.dp(v: Int): Int = (v * resources.displayMetrics.density + 0.5f).toInt()

fun Context.roundedBg(color: Int, radiusDp: Int, strokeColor: Int? = null, strokeDp: Int = 1): GradientDrawable {
    val d = resources.displayMetrics.density
    return GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        cornerRadius = radiusDp * d
        setColor(color)
        if (strokeColor != null) setStroke((strokeDp * d + 0.5f).toInt(), strokeColor)
    }
}

fun Context.makeInput(hintText: String, textSize: Float = 15f): EditText = EditText(this).apply {
    hint = hintText
    this.textSize = textSize
    setTextColor(Ui.TEXT)
    setHintTextColor(Ui.MUTED)
    isSingleLine = true
    inputType = InputType.TYPE_CLASS_TEXT
    background = roundedBg(Ui.INPUT_BG, 12, Ui.INPUT_BORDER)
    setPadding(dp(12), dp(10), dp(12), dp(10))
    includeFontPadding = false
}

fun Context.makeSoftButton(text: String, textSize: Float = 13f, bg: Int = Ui.SOFT_BG, fg: Int = Ui.TEXT, onClick: () -> Unit): TextView =
    TextView(this).apply {
        this.text = text
        this.textSize = textSize
        setTextColor(fg)
        gravity = Gravity.CENTER
        setPadding(dp(12), dp(7), dp(12), dp(7))
        background = roundedBg(bg, 10)
        isClickable = true
        setOnClickListener { onClick() }
    }

fun Context.makePrimaryButton(text: String, textSize: Float = 15f, onClick: () -> Unit): TextView =
    makeSoftButton(text, textSize, Ui.PRIMARY, Ui.PRIMARY_TEXT, onClick)

class SwipeRevealLayout @JvmOverloads constructor(
    ctx: Context,
    attrs: android.util.AttributeSet? = null
) : ViewGroup(ctx, attrs) {

    private val touchSlop = ViewConfiguration.get(ctx).scaledTouchSlop
    private var downX = 0f
    private var downY = 0f
    private var startTx = 0f

    val revealWidth: Int = ctx.dp(84)

    fun isOpened(): Boolean = childCount >= 2 && getChildAt(1).translationX > 1f

    private fun animateTo(tx: Float, animate: Boolean = true) {
        val content = getChildAt(1)
        if (animate) content.animate().translationX(tx).setDuration(150).start()
        else content.translationX = tx
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val wSize = MeasureSpec.getSize(widthMeasureSpec)
        if (childCount < 2) {
            super.onMeasure(widthMeasureSpec, heightMeasureSpec)
            return
        }
        val del = getChildAt(0)
        val content = getChildAt(1)
        val childW = MeasureSpec.makeMeasureSpec(wSize, MeasureSpec.EXACTLY)
        val lpH = content.layoutParams?.height ?: ViewGroup.LayoutParams.WRAP_CONTENT
        content.measure(childW, getChildMeasureSpec(heightMeasureSpec, 0, lpH))
        val ch = content.measuredHeight
        del.measure(MeasureSpec.makeMeasureSpec(revealWidth, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(ch, MeasureSpec.EXACTLY))
        setMeasuredDimension(wSize, ch)
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val w = r - l
        val h = b - t
        if (childCount >= 1) {
            val del = getChildAt(0)
            del.layout(0, 0, revealWidth, h)
        }
        if (childCount >= 2) {
            val content = getChildAt(1)
            content.layout(0, 0, w, h)
        }
    }

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        if (childCount < 2) return false
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = ev.x
                downY = ev.y
                startTx = getChildAt(1).translationX
                if (isOpened()) return ev.x > revealWidth
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = ev.x - downX
                val dy = ev.y - downY
                if (kotlin.math.abs(dx) > touchSlop && kotlin.math.abs(dx) > kotlin.math.abs(dy)) {
                    getChildAt(1).animate().cancel()
                    return true
                }
            }
        }
        return false
    }

    override fun onTouchEvent(ev: MotionEvent): Boolean {
        if (childCount < 2) return super.onTouchEvent(ev)
        val content = getChildAt(1)
        when (ev.actionMasked) {
            MotionEvent.ACTION_MOVE -> {
                val dx = ev.x - downX
                val tx = (startTx + dx).coerceIn(0f, revealWidth.toFloat())
                content.translationX = tx
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                val moved = kotlin.math.abs(ev.x - downX) > touchSlop
                val target = if (!moved) 0f
                else if (content.translationX > revealWidth / 2f) revealWidth.toFloat()
                else 0f
                animateTo(target)
            }
        }
        return true
    }
}

fun showPopupDialog(activity: Activity, content: View, widthRatio: Float = 0.92f, heightRatio: Float = 0.72f): Dialog {
    val dlg = Dialog(activity)
    dlg.requestWindowFeature(Window.FEATURE_NO_TITLE)
    dlg.setContentView(content)
    dlg.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
    dlg.show()
    val dm = activity.resources.displayMetrics
    val lp = dlg.window?.attributes
    if (lp != null) {
        lp.width = (dm.widthPixels * widthRatio).toInt()

        lp.height = if (heightRatio > 0f) (dm.heightPixels * heightRatio).toInt() else ViewGroup.LayoutParams.WRAP_CONTENT
        lp.gravity = Gravity.CENTER
        lp.preferredDisplayModeId = maxModeId
        lp.preferredRefreshRate = maxRefreshRate
        dlg.window?.attributes = lp
    }
    return dlg
}

fun Context.makePopupHeader(title: String, onClose: () -> Unit): LinearLayout =
    LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(18), dp(16), dp(12), dp(10))
        addView(TextView(this@makePopupHeader).apply {
            text = title
            textSize = 18f
            setTextColor(Ui.TEXT)
            setTypeface(typeface, Typeface.BOLD)
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        addView(TextView(this@makePopupHeader).apply {
            text = "✕"
            textSize = 17f
            setTextColor(Ui.MUTED)
            gravity = Gravity.CENTER
            setPadding(dp(10), dp(4), dp(10), dp(4))
            setOnClickListener { onClose() }
        })
    }

fun Activity.toastTop(msg: String, long: Boolean = false) {
    val tv = TextView(this).apply {
        text = msg
        textSize = 14f
        setTextColor(Ui.TEXT)
        gravity = Gravity.CENTER
        setPadding(dp(8), dp(6), dp(8), dp(6))
        maxWidth = resources.displayMetrics.widthPixels - dp(48)
    }
    val wrap = FrameLayout(this).apply { addView(tv) }
    Toast(this).apply {
        duration = if (long) Toast.LENGTH_LONG else Toast.LENGTH_SHORT
        view = wrap
        setGravity(Gravity.TOP or Gravity.CENTER_HORIZONTAL, 0, dp(4))
    }.show()
}

class SwipePagerLayout @JvmOverloads constructor(
    ctx: Context,
    attrs: android.util.AttributeSet? = null
) : FrameLayout(ctx, attrs) {

    var onPageChanged: ((Int) -> Unit)? = null
    var onSettled: (() -> Unit)? = null

    private val pages = ArrayList<View>()
    private var current = 0
    private var dragging = false
    private var ignoreGesture = false
    private var settled = true
    private var downX = 0f
    private var downY = 0f
    private var lastDx = 0f
    private var vt: VelocityTracker? = null
    private val slop = ViewConfiguration.get(ctx).scaledTouchSlop
    private val interpolator = DecelerateInterpolator(1.6f)

    fun addPage(page: View) {
        val index = pages.size
        pages.add(page)
        addView(page)
        page.visibility = if (index == current) VISIBLE else INVISIBLE
    }

    fun currentIndex(): Int = current

    fun setPage(index: Int, animate: Boolean = true) {
        if (index !in pages.indices) return
        cleanupTouch()
        dragging = false
        val from = current
        for (p in pages) p.animate().cancel()
        if (index == from) {
            snapTo(index)
            onPageChanged?.invoke(index)
            onSettled?.invoke()
            return
        }
        if (!animate || width == 0) {
            snapTo(index)
            onPageChanged?.invoke(index)
            onSettled?.invoke()
            return
        }
        val w = width.toFloat()
        val dir = if (index > from) 1 else -1
        for (i in pages.indices) {
            val p = pages[i]
            val active = i == from || i == index
            p.visibility = if (active) VISIBLE else INVISIBLE
            if (active) p.setLayerType(View.LAYER_TYPE_HARDWARE, null) else p.setLayerType(View.LAYER_TYPE_NONE, null)
            p.translationX = when (i) {
                from -> 0f
                index -> dir * w
                else -> (i - index) * w
            }
        }
        current = index
        settled = false
        onPageChanged?.invoke(index)
        val duration = 340L
        pages[from].animate().translationX(-dir * w).setDuration(duration).setInterpolator(interpolator).start()
        pages[index].animate().translationX(0f).setDuration(duration).setInterpolator(interpolator).withEndAction {
            finishSettle(index)
        }.start()
    }

    private fun snapTo(index: Int) {
        for (i in pages.indices) {
            val p = pages[i]
            p.animate().cancel()
            p.setLayerType(View.LAYER_TYPE_NONE, null)
            p.translationX = 0f
            p.visibility = if (i == index) VISIBLE else INVISIBLE
        }
        current = index
        settled = true
    }

    private fun beginDrag() {
        val w = width.toFloat()
        for (i in pages.indices) {
            val p = pages[i]
            p.animate().cancel()
            when {
                i == current -> {
                    p.visibility = VISIBLE
                    p.setLayerType(View.LAYER_TYPE_HARDWARE, null)
                    p.translationX = 0f
                }
                i == current - 1 || i == current + 1 -> {
                    p.visibility = VISIBLE
                    p.setLayerType(View.LAYER_TYPE_HARDWARE, null)
                    p.translationX = (i - current) * w
                }
                else -> {
                    p.visibility = INVISIBLE
                    p.setLayerType(View.LAYER_TYPE_NONE, null)
                    p.translationX = 0f
                }
            }
        }
        settled = false
    }

    private fun drag(dx: Float) {
        val w = width.toFloat()
        if (w <= 0f) return
        val offset = when {
            dx < 0 && current == pages.size - 1 -> dx * 0.32f
            dx > 0 && current == 0 -> dx * 0.32f
            else -> dx.coerceIn(-w, w)
        }
        for (i in pages.indices) {
            when (i) {
                current -> pages[i].translationX = offset
                current - 1 -> pages[i].translationX = offset - w
                current + 1 -> pages[i].translationX = offset + w
            }
        }
        lastDx = dx
    }

    private fun settle(target: Int, dx: Float) {
        val from = current
        val w = width.toFloat().coerceAtLeast(1f)
        val targetOffset = (target - from) * w
        val fraction = (kotlin.math.abs(targetOffset - dx) / w).coerceIn(0f, 1f)
        val duration = (160 + 240 * fraction).toLong()
        current = target
        for (i in pages.indices) {
            val p = pages[i]
            if (p.visibility != VISIBLE) continue
            p.animate().cancel()
            val anim = p.animate().translationX((i - target) * w)
                .setDuration(duration).setInterpolator(interpolator)
            if (i == target) anim.withEndAction { finishSettle(target) }
            anim.start()
        }
        if (from != target) onPageChanged?.invoke(target)
    }

    private fun finishSettle(target: Int) {
        if (current != target) return
        for (i in pages.indices) {
            val p = pages[i]
            p.animate().cancel()
            p.translationX = 0f
            p.visibility = if (i == target) VISIBLE else INVISIBLE
            p.setLayerType(View.LAYER_TYPE_NONE, null)
        }
        settled = true
        onSettled?.invoke()
    }

    private fun cleanupTouch() {
        vt?.recycle()
        vt = null
        dragging = false
        ignoreGesture = false
    }

    private fun isInSwipeReveal(v: View, x: Float, y: Float): Boolean {
        if (v is SwipeRevealLayout) return true
        if (v is ViewGroup) {
            for (i in v.childCount - 1 downTo 0) {
                val c = v.getChildAt(i)
                if (c.visibility != VISIBLE) continue
                val cx = x + v.scrollX - c.left - c.translationX
                val cy = y + v.scrollY - c.top - c.translationY
                if (cx >= 0f && cx < c.width && cy >= 0f && cy < c.height) {
                    return isInSwipeReveal(c, cx, cy)
                }
            }
        }
        return false
    }

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        if (pages.size < 2) return false
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                ignoreGesture = isInSwipeReveal(this, ev.x, ev.y)
                dragging = false
                if (!ignoreGesture) {
                    if (!settled) finishSettle(current)
                    downX = ev.x
                    downY = ev.y
                    lastDx = 0f
                    vt?.recycle()
                    vt = VelocityTracker.obtain().also { it.addMovement(ev) }
                }
            }
            MotionEvent.ACTION_MOVE -> {
                if (ignoreGesture) return false
                vt?.addMovement(ev)
                val dx = ev.x - downX
                val dy = ev.y - downY
                if (kotlin.math.abs(dx) > slop && kotlin.math.abs(dx) > kotlin.math.abs(dy)) {
                    dragging = true
                    beginDrag()
                    drag(dx)
                    return true
                }
                if (kotlin.math.abs(dy) > slop && kotlin.math.abs(dy) > kotlin.math.abs(dx)) {
                    ignoreGesture = true
                    vt?.recycle()
                    vt = null
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> cleanupTouch()
        }
        return false
    }

    override fun onTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = ev.x
                downY = ev.y
                lastDx = 0f
                dragging = false
                vt?.recycle()
                vt = VelocityTracker.obtain().also { it.addMovement(ev) }
            }
            MotionEvent.ACTION_MOVE -> {
                vt?.addMovement(ev)
                val dx = ev.x - downX
                if (!dragging) {
                    if (kotlin.math.abs(dx) > slop) {
                        dragging = true
                        beginDrag()
                    } else {
                        return true
                    }
                }
                drag(dx)
            }
            MotionEvent.ACTION_UP -> {
                vt?.addMovement(ev)
                if (dragging) {
                    val dx = ev.x - downX
                    val vx = vt?.xVelocity ?: 0f
                    val w = width.toFloat().coerceAtLeast(1f)
                    var target = current
                    if (dx < 0 && current < pages.size - 1 && (-dx > w * 0.18f || vx < -700f)) {
                        target = current + 1
                    } else if (dx > 0 && current > 0 && (dx > w * 0.18f || vx > 700f)) {
                        target = current - 1
                    }
                    cleanupTouch()
                    settle(target, dx)
                } else {
                    cleanupTouch()
                }
            }
            MotionEvent.ACTION_CANCEL -> {
                if (dragging) {
                    val dx = lastDx
                    cleanupTouch()
                    settle(current, dx)
                } else {
                    cleanupTouch()
                }
            }
        }
        return true
    }
}

private var maxModeId = 0
private var maxRefreshRate = 0f

fun Activity.applyMaxRefreshRate() {
    val d = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) display else {
        @Suppress("DEPRECATION")
        windowManager.defaultDisplay
    }
    val modes = d?.supportedModes ?: return
    val best = modes.sortedWith(
        compareBy<Display.Mode> { kotlin.math.abs(it.refreshRate - 90f) }
            .thenByDescending { it.physicalWidth.toLong() * it.physicalHeight }
    ).firstOrNull() ?: return
    maxModeId = best.modeId
    maxRefreshRate = best.refreshRate
    val attrs = window.attributes
    attrs.preferredDisplayModeId = best.modeId
    attrs.preferredRefreshRate = best.refreshRate
    window.attributes = attrs
}

fun Window.applyMaxRefreshRate() {
    if (maxModeId == 0) return
    val attrs = attributes
    attrs.preferredDisplayModeId = maxModeId
    attrs.preferredRefreshRate = maxRefreshRate
    attributes = attrs
}