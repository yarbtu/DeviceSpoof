package com.devicespoof.module

import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.text.InputType
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.Window
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView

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
                if (isOpened()) {

                    return ev.x > revealWidth
                }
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