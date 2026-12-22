package com.chamthi.tn2025.core.omr

import android.graphics.RectF
import org.opencv.core.Rect

object CornerBoxLayout {

    data class BoxFrame(
        val boxSize: Float,
        val leftX: Float,
        val rightX: Float,
        val topY: Float,
        val botY: Float,
        val rectTL: RectF,
        val rectTR: RectF,
        val rectBR: RectF,
        val rectBL: RectF
    ) {
        fun toOpenCvRects(): List<Rect> {
            val bs = boxSize.toInt()
            return listOf(
                Rect(leftX.toInt(), topY.toInt(), bs, bs),
                Rect(rightX.toInt(), topY.toInt(), bs, bs),
                Rect(rightX.toInt(), botY.toInt(), bs, bs),
                Rect(leftX.toInt(), botY.toInt(), bs, bs)
            )
        }
    }

    /**
     * Tính toán vị trí và kích thước 4 ô vuông góc theo đúng tỷ lệ chuẩn của phiếu thi (A4: 1185/1671 ≈ 0.708; Phiếu ngang: ~ 2.072):
     * - Khung 4 ô luôn được đặt chính giữa màn hình (cân đối tuyệt đối cả ngang và dọc).
     * - Tỷ lệ khoảng cách giữa 4 ô (spanW / spanH) LUÔN LUÔN BẰNG ĐÚNG paperRatio.
     * - Khắc phục triệt để lỗi "đưa lên cao thì thừa ra ngoài, hạ xuống thì mất ô": Giáo viên nâng/hạ điện thoại
     *   thì cả 4 điểm neo đen sẽ đồng thời lọt vừa khít vào 4 ô vuông xanh.
     */
    fun calculate(w: Float, h: Float, paperRatio: Float = 0.708f): BoxFrame {
        if (w <= 0f || h <= 0f) {
            val empty = RectF(0f, 0f, 0f, 0f)
            return BoxFrame(0f, 0f, 0f, 0f, 0f, empty, empty, empty, empty)
        }

        val boxSize = if (paperRatio <= 1.0f) {
            (h * 0.14f).coerceIn(40f, 240f)
        } else {
            (w * 0.14f).coerceIn(40f, 240f)
        }
        var spanH = h - boxSize
        var spanW = spanH * paperRatio
        if (spanW + boxSize > w) {
            spanW = w - boxSize
            spanH = spanW / paperRatio
        }
        if (spanH + boxSize > h) {
            spanH = h - boxSize
            spanW = spanH * paperRatio
        }

        val leftX = (w - spanW - boxSize) / 2f
        val rightX = leftX + spanW
        val topY = (h - spanH - boxSize) / 2f
        val botY = topY + spanH

        return BoxFrame(
            boxSize = boxSize,
            leftX = leftX,
            rightX = rightX,
            topY = topY,
            botY = botY,
            rectTL = RectF(leftX, topY, leftX + boxSize, topY + boxSize),
            rectTR = RectF(rightX, topY, rightX + boxSize, topY + boxSize),
            rectBR = RectF(rightX, botY, rightX + boxSize, botY + boxSize),
            rectBL = RectF(leftX, botY, leftX + boxSize, botY + boxSize)
        )
    }
}
