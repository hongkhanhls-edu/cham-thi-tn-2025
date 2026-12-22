package com.chamthi.tn2025.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.os.Build
import android.util.AttributeSet
import android.view.View
import com.chamthi.tn2025.core.omr.CornerBoxLayout

/**
 * Vẽ 4 ô vuông định vị ở 4 góc màn hình quét giống hệt CornerSquaresOverlayQM2025 (v1.5.8),
 * nâng cấp thêm hiển thị trạng thái từng góc ("OK ✓") thời gian thực giúp giáo viên dễ dàng căn chỉnh điện thoại trên giá đỡ.
 */
class CornerSquaresOverlayView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private var isLockedOn: Boolean = false
    // Trạng thái từng góc: [0: TL, 1: TR, 2: BR, 3: BL]
    private var individualCorners = booleanArrayOf(false, false, false, false)
    private var showIndividualStatus: Boolean = false
    private var centerBadgeText: String = ""
    private var paperRatio: Float = 0.708f

    fun setPaperRatio(ratio: Float) {
        if (Math.abs(paperRatio - ratio) > 0.01f) {
            paperRatio = ratio
            postInvalidateOnAnimation()
        }
    }

    private val strokeNormalPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#00FF00")
        style = Paint.Style.STROKE
        strokeWidth = 6f
    }

    private val strokeMissingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FF9100")
        style = Paint.Style.STROKE
        strokeWidth = 6f
    }

    private val strokeOkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#00E676")
        style = Paint.Style.STROKE
        strokeWidth = 9f
    }

    private val fillOkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#3800E676")
        style = Paint.Style.FILL
    }

    private val cornerTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 32f
        isFakeBoldText = true
        textAlign = Paint.Align.CENTER
        setShadowLayer(4f, 0f, 1f, Color.BLACK)
    }

    private val badgeBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#CC00C853")
        style = Paint.Style.FILL
    }

    private val badgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 34f
        isFakeBoldText = true
        textAlign = Paint.Align.CENTER
    }

    fun setCornerLockState(locked: Boolean) {
        if (isLockedOn != locked || showIndividualStatus) {
            isLockedOn = locked
            showIndividualStatus = false
            centerBadgeText = ""
            if (locked) {
                individualCorners = booleanArrayOf(true, true, true, true)
            } else {
                individualCorners = booleanArrayOf(false, false, false, false)
            }
            postInvalidateOnAnimation()
        }
    }

    fun updateCornerAlignment(cornersFound: BooleanArray, badgeText: String = "") {
        showIndividualStatus = true
        isLockedOn = cornersFound.size == 4 && cornersFound.all { it }
        for (i in 0..3) {
            individualCorners[i] = if (i < cornersFound.size) cornersFound[i] else false
        }
        centerBadgeText = badgeText
        postInvalidateOnAnimation()
    }

    private val rectTL = RectF()
    private val rectTR = RectF()
    private val rectBL = RectF()
    private val rectBR = RectF()
    private val badgeRect = RectF()

    init {
        setWillNotDraw(false)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            isForceDarkAllowed = false
        }
    }

    private fun drawCornerBox(canvas: Canvas, rect: RectF, isOk: Boolean) {
        if (isOk) {
            canvas.drawRect(rect, fillOkPaint)
            canvas.drawRect(rect, strokeOkPaint)
            val cx = rect.centerX()
            val cy = rect.centerY() - (cornerTextPaint.descent() + cornerTextPaint.ascent()) / 2f
            canvas.drawText("OK ✓", cx, cy, cornerTextPaint)
        } else {
            val paint = if (showIndividualStatus) strokeMissingPaint else strokeNormalPaint
            canvas.drawRect(rect, paint)
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val layout = CornerBoxLayout.calculate(w, h, paperRatio)
        val halfStroke = 4.5f

        rectTL.set(layout.leftX + halfStroke, layout.topY + halfStroke, layout.leftX + layout.boxSize - halfStroke, layout.topY + layout.boxSize - halfStroke)
        rectTR.set(layout.rightX + halfStroke, layout.topY + halfStroke, layout.rightX + layout.boxSize - halfStroke, layout.topY + layout.boxSize - halfStroke)
        rectBR.set(layout.rightX + halfStroke, layout.botY + halfStroke, layout.rightX + layout.boxSize - halfStroke, layout.botY + layout.boxSize - halfStroke)
        rectBL.set(layout.leftX + halfStroke, layout.botY + halfStroke, layout.leftX + layout.boxSize - halfStroke, layout.botY + layout.boxSize - halfStroke)

        // Thứ tự trong CornerDetector: 0=TL, 1=TR, 2=BR, 3=BL
        drawCornerBox(canvas, rectTL, isLockedOn || individualCorners[0])
        drawCornerBox(canvas, rectTR, isLockedOn || individualCorners[1])
        drawCornerBox(canvas, rectBR, isLockedOn || individualCorners[2])
        drawCornerBox(canvas, rectBL, isLockedOn || individualCorners[3])

        if (centerBadgeText.isNotEmpty()) {
            val textW = badgeTextPaint.measureText(centerBadgeText)
            val padH = 28f
            val boxW = (textW + padH * 2).coerceAtMost(w * 0.92f)
            val boxH = 68f
            val bx = (w - boxW) / 2f
            val by = h * 0.46f
            badgeRect.set(bx, by, bx + boxW, by + boxH)
            canvas.drawRoundRect(badgeRect, 18f, 18f, badgeBgPaint)
            val ty = badgeRect.centerY() - (badgeTextPaint.descent() + badgeTextPaint.ascent()) / 2f
            canvas.drawText(centerBadgeText, badgeRect.centerX(), ty, badgeTextPaint)
        }
    }
}
