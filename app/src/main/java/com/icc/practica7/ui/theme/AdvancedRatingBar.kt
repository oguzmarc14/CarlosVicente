package com.icc.practica7.ui

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.*
import android.os.Parcelable
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityManager
import android.view.animation.DecelerateInterpolator
import com.icc.practica7.R
import kotlin.math.min

/**
 * AdvancedRatingBar con figura de diamante (rombo) y colores por fila.
 * No cambia nada de la lógica original, solo el diseño visual.
 */
class AdvancedRatingBar @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = R.attr.advancedRatingBarStyle
) : View(context, attrs, defStyleAttr) {

    // ===== Propiedades públicas sin cambios =====
    var numStars: Int = 5
        set(value) {
            field = value.coerceIn(1, 10)
            rating = rating.coerceIn(0f, field.toFloat())
            requestLayout()
        }

    var rating: Float = 0f
        set(value) {
            val clampedValue = value.coerceIn(0f, numStars.toFloat())
            if (field != clampedValue) {
                field = clampedValue
                animateToRating(clampedValue)
                onRatingChangeListener?.invoke(clampedValue)
                announceRatingChange()
            }
        }

    var starSize: Float = 48f
        set(value) { field = value; requestLayout() }

    var starPadding: Float = 8f
        set(value) { field = value; requestLayout() }

    var filledStarColor: Int = 0xFF42A5F5.toInt() // azul base
    var emptyStarColor: Int = 0xFFB0BEC5.toInt()  // gris azulado

    var allowHalfStars: Boolean = true
    var isEditable: Boolean = true
    var animationDuration: Long = 200
    var enableHapticFeedback: Boolean = true

    var onRatingChangeListener: ((Float) -> Unit)? = null

    // ===== Pinturas =====
    private val filledPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val emptyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = emptyStarColor
    }
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.2f
        color = 0x44000000 // sombra suave
    }

    private val shapePath = Path()
    private var currentAnimatedRating = 0f
    private var animator: ValueAnimator? = null

    init {
        context.theme.obtainStyledAttributes(
            attrs,
            R.styleable.AdvancedRatingBar,
            defStyleAttr,
            R.style.Widget_App_AdvancedRatingBar
        ).apply {
            try {
                numStars = getInt(R.styleable.AdvancedRatingBar_numStars, 5)
                rating = getFloat(R.styleable.AdvancedRatingBar_rating, 0f)
                starSize = getDimension(R.styleable.AdvancedRatingBar_starSize, 48f)
                starPadding = getDimension(R.styleable.AdvancedRatingBar_starPadding, 8f)
                filledStarColor = getColor(R.styleable.AdvancedRatingBar_filledStarColor, filledStarColor)
                emptyStarColor = getColor(R.styleable.AdvancedRatingBar_emptyStarColor, emptyStarColor)
                allowHalfStars = getBoolean(R.styleable.AdvancedRatingBar_allowHalfStars, true)
                isEditable = getBoolean(R.styleable.AdvancedRatingBar_isEditable, true)
                animationDuration = getInt(R.styleable.AdvancedRatingBar_animationDuration, 200).toLong()
                enableHapticFeedback = getBoolean(R.styleable.AdvancedRatingBar_enableHapticFeedback, true)
            } finally { recycle() }
        }
        currentAnimatedRating = rating
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val totalWidth = (numStars * starSize + (numStars - 1) * starPadding).toInt()
        val totalHeight = starSize.toInt()
        setMeasuredDimension(
            resolveSize(totalWidth + paddingLeft + paddingRight, widthMeasureSpec),
            resolveSize(totalHeight + paddingTop + paddingBottom, heightMeasureSpec)
        )
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val availableWidth = width - paddingLeft - paddingRight
        val availableHeight = height - paddingTop - paddingBottom
        val actualSize = min(starSize, availableHeight.toFloat())

        for (i in 0 until numStars) {
            val left = paddingLeft + i * (actualSize + starPadding)
            val top = paddingTop + (availableHeight - actualSize) / 2
            val fillAmount = (currentAnimatedRating - i).coerceIn(0f, 1f)
            drawDiamond(canvas, left, top, actualSize, fillAmount, i)
        }
    }

    /**
     * Dibuja un rombo con color único por posición y degradado suave.
     */
    private fun drawDiamond(canvas: Canvas, left: Float, top: Float, size: Float, fill: Float, index: Int) {
        val cx = left + size / 2
        val cy = top + size / 2
        val r = size / 2

        // Coordenadas del rombo
        shapePath.reset()
        shapePath.moveTo(cx, top)            // arriba
        shapePath.lineTo(left + size, cy)    // derecha
        shapePath.lineTo(cx, top + size)     // abajo
        shapePath.lineTo(left, cy)           // izquierda
        shapePath.close()

        // Colores distintos según índice
        val colorPalette = listOf(
            0xFF6C63FF.toInt(), // violeta
            0xFFFF7043.toInt(), // naranja
            0xFF26C6DA.toInt(), // turquesa
            0xFFFFCA28.toInt(), // amarillo
            0xFF66BB6A.toInt()  // verde
        )
        val baseColor = colorPalette[index % colorPalette.size]

        // Fondo vacío
        emptyPaint.color = emptyStarColor
        canvas.drawPath(shapePath, emptyPaint)

        // Degradado de relleno dinámico
        if (fill > 0f) {
            val shader = LinearGradient(
                left, top, left + size, top + size,
                lighten(baseColor, 0.15f),
                darken(baseColor, 0.25f),
                Shader.TileMode.CLAMP
            )
            filledPaint.shader = shader

            canvas.save()
            if (fill < 1f) canvas.clipRect(left, top, left + size * fill, top + size)
            canvas.drawPath(shapePath, filledPaint)
            canvas.restore()
        }

        // Contorno
        canvas.drawPath(shapePath, borderPaint)
    }

    private fun lighten(color: Int, factor: Float): Int {
        val r = (Color.red(color) + 255 * factor).toInt().coerceAtMost(255)
        val g = (Color.green(color) + 255 * factor).toInt().coerceAtMost(255)
        val b = (Color.blue(color) + 255 * factor).toInt().coerceAtMost(255)
        return Color.rgb(r, g, b)
    }

    private fun darken(color: Int, factor: Float): Int {
        val r = (Color.red(color) * (1 - factor)).toInt().coerceAtLeast(0)
        val g = (Color.green(color) * (1 - factor)).toInt().coerceAtLeast(0)
        val b = (Color.blue(color) * (1 - factor)).toInt().coerceAtLeast(0)
        return Color.rgb(r, g, b)
    }

    // ===== Interacción táctil y animación (sin tocar) =====
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!isEditable) return false
        when (event.action) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                val x = event.x - paddingLeft
                val starWidth = starSize + starPadding
                var newRating = (x / starWidth).coerceIn(0f, numStars.toFloat())
                if (allowHalfStars) {
                    val f = newRating % 1
                    newRating = newRating.toInt() + when {
                        f < 0.25f -> 0f
                        f < 0.75f -> 0.5f
                        else -> 1f
                    }
                } else newRating = kotlin.math.ceil(newRating)
                if (newRating != rating) {
                    rating = newRating
                    if (enableHapticFeedback)
                        performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK)
                }
                return true
            }
            MotionEvent.ACTION_UP -> { performClick(); return true }
        }
        return super.onTouchEvent(event)
    }

    override fun performClick(): Boolean { super.performClick(); return true }

    private fun animateToRating(target: Float) {
        animator?.cancel()
        animator = ValueAnimator.ofFloat(currentAnimatedRating, target).apply {
            duration = animationDuration
            interpolator = DecelerateInterpolator()
            addUpdateListener {
                currentAnimatedRating = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    private fun announceRatingChange() {
        val am = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager
        if (am?.isEnabled == true) {
            val msg = context.getString(R.string.rating_bar_rating_changed, rating)
            announceForAccessibility(msg)
            sendAccessibilityEvent(AccessibilityEvent.TYPE_VIEW_SELECTED)
        }
    }

    override fun onSaveInstanceState(): Parcelable {
        val s = SavedState(super.onSaveInstanceState())
        s.rating = rating; s.numStars = numStars
        return s
    }

    override fun onRestoreInstanceState(state: Parcelable?) {
        if (state is SavedState) {
            super.onRestoreInstanceState(state.superState)
            numStars = state.numStars
            rating = state.rating
        } else super.onRestoreInstanceState(state)
    }

    private class SavedState : BaseSavedState {
        var rating = 0f
        var numStars = 5
        constructor(superState: Parcelable?) : super(superState)
        constructor(src: android.os.Parcel) : super(src) {
            rating = src.readFloat(); numStars = src.readInt()
        }
        override fun writeToParcel(out: android.os.Parcel, flags: Int) {
            super.writeToParcel(out, flags)
            out.writeFloat(rating); out.writeInt(numStars)
        }
        companion object {
            @JvmField val CREATOR = object : Parcelable.Creator<SavedState> {
                override fun createFromParcel(src: android.os.Parcel) = SavedState(src)
                override fun newArray(size: Int): Array<SavedState?> = arrayOfNulls(size)
            }
        }
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        animator?.cancel()
    }
}

