package com.chamthi.tn2025.core.omr

import com.chamthi.tn2025.core.template.AnchorPoint
import org.opencv.core.Core
import org.opencv.core.Mat
import org.opencv.core.MatOfPoint
import org.opencv.core.Point
import org.opencv.core.Rect
import org.opencv.imgproc.Imgproc
import kotlin.math.max
import kotlin.math.min

data class RefinedAnchorResult(
    val point: Point,
    val isDetected: Boolean
)

object LocalAnchorFinder {

    fun convertToPixel(
        anchor: AnchorPoint,
        matCols: Int,
        matRows: Int,
        refW: Double = 1185.0,
        refH: Double = 1671.0,
        marginPx: Double = 30.0
    ): Point {
        val x = anchor.x * (matCols - 2 * marginPx) / refW + marginPx
        val y = anchor.y * (matRows - 2 * marginPx) / refH + marginPx
        return Point(x, y)
    }

    /**
     * Tìm tâm điểm neo cục bộ chính xác trên ảnh chuẩn 972x1324:
     * - Dùng ảnh nhị phân threshBlackFull & ảnh xám grayFull tính 1 lần trên toàn phiếu để không bị nhiễu biên.
     * - Kiểm tra độ tương phản mực in đen thực tế (isTrueBlackAnchorInk) để tuyệt đối không bắt nhầm
     *   ô trắc nghiệm học sinh tô chì đậm, đồng thời mở rộng bán kính dọc (±62px) để bắt trúng điểm neo
     *   ngay cả khi góc chụp bị nghiêng mạnh.
     */
    fun findRefinedCenterWithStatus(
        threshBlackFull: Mat,
        grayFull: Mat,
        anchor: AnchorPoint,
        refW: Double = 1185.0,
        refH: Double = 1671.0,
        marginPx: Double = 30.0
    ): RefinedAnchorResult {
        val cols = threshBlackFull.cols()
        val rows = threshBlackFull.rows()
        val theoretical = convertToPixel(anchor, cols, rows, refW, refH, marginPx)
        if (anchor.id in 1..4) {
            return RefinedAnchorResult(theoretical, true)
        }

        val radiusX = 28
        val radiusY = 62
        val roiX = max(0, theoretical.x.toInt() - radiusX)
        val roiY = max(0, theoretical.y.toInt() - radiusY)
        val roiW = min(cols - roiX, radiusX * 2)
        val roiH = min(rows - roiY, radiusY * 2)

        if (roiW <= 14 || roiH <= 14) return RefinedAnchorResult(theoretical, false)

        val roiRect = Rect(roiX, roiY, roiW, roiH)
        val threshSub = threshBlackFull.submat(roiRect)

        val contours = ArrayList<MatOfPoint>()
        val hierarchy = Mat()
        Imgproc.findContours(threshSub, contours, hierarchy, Imgproc.RETR_TREE, Imgproc.CHAIN_APPROX_SIMPLE)

        var bestCenter: Point? = null
        var bestDist = Double.MAX_VALUE
        val localCenter = Point(theoretical.x - roiX, theoretical.y - roiY)

        for (cnt in contours) {
            val r = Imgproc.boundingRect(cnt)
            if (r.width < 14 || r.height < 14 || r.width > 32 || r.height > 32) continue
            if (r.width >= roiW - 2 || r.height >= roiH - 2) continue

            val ratio = r.width.toDouble() / r.height.toDouble()
            if (ratio in 0.75..1.30) {
                val sub = threshSub.submat(r)
                val whiteRatio = Core.countNonZero(sub).toDouble() / (r.width * r.height).toDouble()
                sub.release()

                val padX = max(2, r.width / 5)
                val padY = max(2, r.height / 5)
                val innerW = max(2, r.width - 2 * padX)
                val innerH = max(2, r.height - 2 * padY)
                val innerSub = threshSub.submat(Rect(r.x + padX, r.y + padY, innerW, innerH))
                val innerWhiteRatio = Core.countNonZero(innerSub).toDouble() / (innerW * innerH).toDouble()
                innerSub.release()

                if (whiteRatio < 0.35 && innerWhiteRatio < 0.28) {
                    val cx = roiX + r.x + r.width / 2.0
                    val cy = roiY + r.y + r.height / 2.0
                    if (CornerDetector.isTrueBlackAnchorInk(grayFull, cx.toInt(), cy.toInt(), r.width, r.height, 0.85, 20.0)) {
                        val lx = r.x + r.width / 2.0
                        val ly = r.y + r.height / 2.0
                        val dist = (lx - localCenter.x) * (lx - localCenter.x) + (ly - localCenter.y) * (ly - localCenter.y)
                        if (dist < bestDist) {
                            bestDist = dist
                            bestCenter = Point(cx, cy)
                        }
                    }
                }
            }
        }

        for (c in contours) c.release()
        hierarchy.release()
        threshSub.release()

        return if (bestCenter != null) {
            RefinedAnchorResult(bestCenter, true)
        } else {
            RefinedAnchorResult(theoretical, false)
        }
    }
}
