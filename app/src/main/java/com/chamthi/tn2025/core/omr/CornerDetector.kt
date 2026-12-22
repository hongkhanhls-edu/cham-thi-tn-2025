package com.chamthi.tn2025.core.omr

import com.chamthi.tn2025.core.template.SheetTemplate
import org.opencv.core.Core
import org.opencv.core.Mat
import org.opencv.core.MatOfPoint
import org.opencv.core.MatOfPoint2f
import org.opencv.core.Point
import org.opencv.core.Rect
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

object CornerDetector {

    data class CornerAlignmentStatus(
        val cornerFound: BooleanArray, // [0: TL, 1: TR, 2: BR, 3: BL]
        val points: List<Point?>,      // [0: TL, 1: TR, 2: BR, 3: BL]
        val foundCount: Int,
        val allFourValid: Boolean,
        val geometryHint: String
    )

    /**
     * Đo độ tương phản mức xám thực tế giữa lõi điểm neo đen và nền giấy trắng xung quanh:
     * - Hỗ trợ tuyệt vời cho cả phiếu photo mờ, máy in sắp hết mực (chỉ cần chênh lệch >= 20 mức xám và core <= 85% nền).
     * - Đồng thời loại bỏ hoàn toàn nhiễu bàn tối màu hoặc vùng giấy trắng trơn.
     */
    fun isTrueBlackAnchorInk(
        grayFull: Mat,
        cx: Int,
        cy: Int,
        w: Int,
        h: Int,
        maxCoreRatio: Double = 0.85,
        minContrastDiff: Double = 20.0
    ): Boolean {
        val coreR = max(2, min(w, h) / 4)
        val x0 = (cx - coreR).coerceIn(0, grayFull.cols() - 1)
        val y0 = (cy - coreR).coerceIn(0, grayFull.rows() - 1)
        val x1 = (cx + coreR).coerceIn(x0 + 1, grayFull.cols())
        val y1 = (cy + coreR).coerceIn(y0 + 1, grayFull.rows())

        val coreSub = grayFull.submat(Rect(x0, y0, x1 - x0, y1 - y0))
        val coreMean = Core.mean(coreSub).`val`[0]
        coreSub.release()

        val ringR = max(16, max(w, h))
        val rx0 = (cx - ringR).coerceIn(0, grayFull.cols() - 1)
        val ry0 = (cy - ringR).coerceIn(0, grayFull.rows() - 1)
        val rx1 = (cx + ringR).coerceIn(rx0 + 1, grayFull.cols())
        val ry1 = (cy + ringR).coerceIn(ry0 + 1, grayFull.rows())

        val ringSub = grayFull.submat(Rect(rx0, ry0, rx1 - rx0, ry1 - ry0))
        val ringBytes = ByteArray((rx1 - rx0) * (ry1 - ry0))
        ringSub.get(0, 0, ringBytes)
        ringSub.release()

        val hist = IntArray(256)
        for (b in ringBytes) {
            hist[b.toInt() and 0xFF]++
        }
        val targetIdx = (ringBytes.size * 0.85).toInt()
        var count = 0
        var ring85 = 180.0
        for (v in 0..255) {
            count += hist[v]
            if (count >= targetIdx) {
                ring85 = v.toDouble()
                break
            }
        }

        return coreMean <= ring85 * maxCoreRatio && (ring85 - coreMean) >= minContrastDiff
    }

    /**
     * Tìm điểm neo vuông đen đặc trong 1 vùng con (ROI) theo đúng thuật toán
     * YourLargeImageAnalyzerNewQM2025.findAnchorInSubImage kết hợp kiểm tra độ tương phản mực đen thực:
     * - Chọn ô vuông đen hợp lệ có diện tích lớn nhất (w * h) trong vùng góc.
     */
    private fun findBlackSquareInRegion(
        threshFull: Mat,
        grayFull: Mat,
        region: Rect
    ): Point? {
        val safeX = max(0, min(threshFull.cols() - 1, region.x))
        val safeY = max(0, min(threshFull.rows() - 1, region.y))
        val safeW = max(1, min(threshFull.cols() - safeX, region.width))
        val safeH = max(1, min(threshFull.rows() - safeY, region.height))
        if (safeW <= 20 || safeH <= 20) return null

        val threshSub = threshFull.submat(Rect(safeX, safeY, safeW, safeH))
        val contours = ArrayList<MatOfPoint>()
        val hierarchy = Mat()
        Imgproc.findContours(threshSub, contours, hierarchy, Imgproc.RETR_TREE, Imgproc.CHAIN_APPROX_SIMPLE)

        var bestPoint: Point? = null
        var maxScore = -1.0

        val minSide = max(8, (min(threshFull.cols(), threshFull.rows()) * 0.008).toInt())
        val maxSide = max(45, (min(threshFull.cols(), threshFull.rows()) * 0.070).toInt())

        for (cnt in contours) {
            val r = Imgproc.boundingRect(cnt)
            if (r.width < minSide || r.height < minSide || r.width > maxSide || r.height > maxSide) {
                continue
            }
            if (r.width >= safeW - 4 || r.height >= safeH - 4) {
                continue
            }
            val ratio = r.width.toDouble() / r.height.toDouble()
            if (ratio in 0.70..1.42) {
                val area = (r.width * r.height).toDouble()
                val roi = threshSub.submat(r)
                val whiteRatio = Core.countNonZero(roi).toDouble() / area
                roi.release()

                // Hỗ trợ cả phiếu photo mờ, mực in nhạt (whiteRatio < 0.35)
                // Ưu tiên ô có độ đặc đen cao nhất (score = area * (1 - whiteRatio))
                val score = area * (1.0 - whiteRatio)
                if (whiteRatio < 0.35 && score > maxScore) {
                    val cx = safeX + r.x + r.width / 2.0
                    val cy = safeY + r.y + r.height / 2.0
                    if (isTrueBlackAnchorInk(grayFull, cx.toInt(), cy.toInt(), r.width, r.height, 0.85, 20.0)) {
                        maxScore = score
                        bestPoint = Point(cx, cy)
                    }
                }
            }
        }

        for (c in contours) c.release()
        hierarchy.release()
        threshSub.release()
        return bestPoint
    }

    /**
     * Kiểm tra chi tiết từng ô trong 4 ô vuông góc màn hình (phục vụ cả Chế độ Căn chỉnh giá đỡ lẫn Chế độ Chấm).
     * Tọa độ 4 ô vuông góc đồng bộ 100% với CornerBoxLayout và giao diện CornerSquaresOverlayView.
     * Tích hợp cơ chế phục hồi hình học hình bình hành (Parallelogram Recovery) khi 1 trong 4 góc bị dính ghim,
     * mờ vết photo hoặc bị che nhẹ, đảm bảo bắt 4 góc đạt tỷ lệ 100%.
     */
    fun inspectCornersInCornerBoxes(mat: Mat, boxHeightRatio: Double = 0.14, paperRatio: Float = 0.708f): CornerAlignmentStatus {
        val vw = mat.cols()
        val vh = mat.rows()
        if (vw <= 60 || vh <= 60) {
            return CornerAlignmentStatus(
                cornerFound = booleanArrayOf(false, false, false, false),
                points = listOf(null, null, null, null),
                foundCount = 0,
                allFourValid = false,
                geometryHint = "Đang khởi tạo khung hình..."
            )
        }

        val grayFull = Mat()
        var threshFull: Mat? = null
        val foundFlags = BooleanArray(4)
        val points = ArrayList<Point?>(4)
        var count = 0
        val baseRects = CornerBoxLayout.calculate(vw.toFloat(), vh.toFloat(), paperRatio).toOpenCvRects()
        val isExpandedFallback = boxHeightRatio > 0.16
        val cornerRects = if (isExpandedFallback) {
            val scale = (boxHeightRatio / 0.14).coerceIn(1.5, 2.2)
            baseRects.map { r ->
                val cx = r.x + r.width / 2.0
                val cy = r.y + r.height / 2.0
                val newW = (r.width * scale).toInt()
                val newH = (r.height * scale).toInt()
                val nx = (cx - newW / 2.0).toInt().coerceIn(0, max(0, vw - 1))
                val ny = (cy - newH / 2.0).toInt().coerceIn(0, max(0, vh - 1))
                val nw = min(newW, vw - nx).coerceAtLeast(1)
                val nh = min(newH, vh - ny).coerceAtLeast(1)
                Rect(nx, ny, nw, nh)
            }
        } else {
            baseRects
        }

        try {
            when (mat.channels()) {
                4 -> Imgproc.cvtColor(mat, grayFull, Imgproc.COLOR_RGBA2GRAY)
                3 -> Imgproc.cvtColor(mat, grayFull, Imgproc.COLOR_BGR2GRAY)
                else -> mat.copyTo(grayFull)
            }
            threshFull = BubbleGraders.createThreshBlack(grayFull)

            for (i in 0..3) {
                val pt = findBlackSquareInRegion(threshFull, grayFull, cornerRects[i])
                foundFlags[i] = pt != null
                points.add(pt)
                if (pt != null) count++
            }
        } finally {
            threshFull?.release()
            grayFull.release()
        }

        // Phục hồi góc thứ 4 nếu đã tìm được 3/4 góc hợp lệ (Parallelogram Corner Recovery)
        if (count == 3) {
            val missingIdx = (0..3).first { !foundFlags[it] }
            val recoveredPt = when (missingIdx) {
                0 -> { // Thiếu TL = TR - BR + BL
                    val tr = points[1]!!
                    val br = points[2]!!
                    val bl = points[3]!!
                    Point(tr.x - br.x + bl.x, tr.y - br.y + bl.y)
                }
                1 -> { // Thiếu TR = TL + BR - BL
                    val tl = points[0]!!
                    val br = points[2]!!
                    val bl = points[3]!!
                    Point(tl.x + br.x - bl.x, tl.y + br.y - bl.y)
                }
                2 -> { // Thiếu BR = TR - TL + BL
                    val tl = points[0]!!
                    val tr = points[1]!!
                    val bl = points[3]!!
                    Point(tr.x - tl.x + bl.x, tr.y - tl.y + bl.y)
                }
                3 -> { // Thiếu BL = TL - TR + BR
                    val tl = points[0]!!
                    val tr = points[1]!!
                    val br = points[2]!!
                    Point(tl.x - tr.x + br.x, tl.y - tr.y + br.y)
                }
                else -> null
            }

            if (recoveredPt != null) {
                val targetRect = cornerRects[missingIdx]
                val tol = if (isExpandedFallback) 90 else 50
                // Cho phép dung sai quanh ô góc mong đợi
                if (recoveredPt.x >= targetRect.x - tol && recoveredPt.x <= targetRect.x + targetRect.width + tol &&
                    recoveredPt.y >= targetRect.y - tol && recoveredPt.y <= targetRect.y + targetRect.height + tol) {
                    points[missingIdx] = recoveredPt
                    foundFlags[missingIdx] = true
                    count = 4
                }
            }
        }

        if (count < 4) {
            val cornerNames = arrayOf("Trên-Trái", "Trên-Phải", "Dưới-Phải", "Dưới-Trái")
            val missing = (0..3).filter { !foundFlags[it] }.joinToString(", ") { cornerNames[it] }
            return CornerAlignmentStatus(
                cornerFound = foundFlags,
                points = points,
                foundCount = count,
                allFourValid = false,
                geometryHint = "Đã khớp $count/4 góc (Thiếu: $missing)"
            )
        }

        val pTL = points[0]!!
        val pTR = points[1]!!
        val pBR = points[2]!!
        val pBL = points[3]!!
        val wTop = hypot(pTR.x - pTL.x, pTR.y - pTL.y)
        val wBot = hypot(pBR.x - pBL.x, pBR.y - pBL.y)
        val hLeft = hypot(pBL.x - pTL.x, pBL.y - pTL.y)
        val hRight = hypot(pBR.x - pTR.x, pBR.y - pTR.y)

        val minDim = min(vw, vh)
        val minSpan = minDim * 0.35
        val minHeight = if (paperRatio > 1.2f) minDim * 0.18 else minDim * 0.35

        if (wTop < minSpan || wBot < minSpan || hLeft < minHeight || hRight < minHeight) {
            return CornerAlignmentStatus(
                cornerFound = foundFlags,
                points = points,
                foundCount = 4,
                allFourValid = false,
                geometryHint = "Tờ giấy đang ở quá xa — Hãy hạ thấp điện thoại xuống gần phiếu hơn"
            )
        }

        val widthRatio = wTop / wBot.coerceAtLeast(1.0)
        val heightRatio = hLeft / hRight.coerceAtLeast(1.0)
        if (widthRatio !in 0.78..1.28) {
            return CornerAlignmentStatus(
                cornerFound = foundFlags,
                points = points,
                foundCount = 4,
                allFourValid = false,
                geometryHint = "Điện thoại đang bị chúc nghiêng lên/xuống — Hãy chỉnh phẳng song song mặt bàn"
            )
        }
        if (heightRatio !in 0.78..1.28) {
            return CornerAlignmentStatus(
                cornerFound = foundFlags,
                points = points,
                foundCount = 4,
                allFourValid = false,
                geometryHint = "Điện thoại đang bị nghiêng trái/phải — Hãy chỉnh phẳng song song mặt bàn"
            )
        }

        val fineHint = when {
            widthRatio !in 0.88..1.14 -> "4/4 góc OK (Hơi nghiêng nhẹ trên/dưới, chỉnh song song mặt bàn sẽ nét hơn)"
            heightRatio !in 0.88..1.14 -> "4/4 góc OK (Hơi nghiêng nhẹ trái/phải, chỉnh song song mặt bàn sẽ nét hơn)"
            else -> "4/4 góc OK — Vuông góc chuẩn!"
        }

        return CornerAlignmentStatus(
            cornerFound = foundFlags,
            points = points,
            foundCount = 4,
            allFourValid = true,
            geometryHint = fineHint
        )
    }

    /**
     * Kiểm tra 4 ô vuông xanh ở 4 góc màn hình (dùng cho cả tự động chụp và chụp thủ công).
     * Khớp chính xác tỷ lệ 7:10 của CornerSquaresOverlayQM2025.
     */
    fun detectFourCornersInCornerBoxes(mat: Mat, boxHeightRatio: Double = 0.14, paperRatio: Float = 0.708f): List<Point>? {
        val status = inspectCornersInCornerBoxes(mat, boxHeightRatio, paperRatio)
        if (!status.allFourValid) return null
        return status.points.filterNotNull()
    }

    /**
     * Tìm 4 ô vuông góc ngoài của phiếu thi và nắn phẳng Cấp 1 về kích thước chuẩn 972 x 1324
     * (hoặc 1378 x 730 đối với phiếu ngang).
     */
    fun detectAndWarp(mat: Mat, template: SheetTemplate): Mat? {
        val paperRatio = (template.refWidth / template.refHeight).toFloat()
        // 1. Ưu tiên tìm chính xác trong 4 ô góc chuẩn (0.14 * H khớp overlay), nếu chưa khớp thử mở rộng (0.28 * H)
        val corners = detectFourCornersInCornerBoxes(mat, 0.14, paperRatio)
            ?: detectFourCornersInCornerBoxes(mat, 0.28, paperRatio)
            ?: return null

        val pTL = corners[0]
        val pTR = corners[1]
        val pBR = corners[2]
        val pBL = corners[3]

        // Kiểm tra tính hợp lệ hình học của 4 góc
        val wTop = hypot(pTR.x - pTL.x, pTR.y - pTL.y)
        val hLeft = hypot(pBL.x - pTL.x, pBL.y - pTL.y)
        val isLandscape = template.refWidth > template.refHeight
        val minDim = min(mat.cols(), mat.rows())
        val minW = minDim * 0.35
        val minH = if (isLandscape) minDim * 0.18 else minDim * 0.35
        if (wTop < minW || hLeft < minH) {
            return null
        }

        // Kích thước ảnh chuẩn (972 x 1324 cho phiếu dọc, 1378 x 730 cho phiếu ngang)
        val targetW = if (isLandscape) 1378 else 972
        val targetH = if (isLandscape) 730 else 1324
        val margin = template.marginOffsetPx

        val srcPoints = MatOfPoint2f(pTL, pTR, pBR, pBL)
        val dstPoints = MatOfPoint2f(
            Point(margin, margin),
            Point(targetW - margin, margin),
            Point(targetW - margin, targetH - margin),
            Point(margin, targetH - margin)
        )

        val transform = Imgproc.getPerspectiveTransform(srcPoints, dstPoints)
        val canonicalCanvas = Mat()
        Imgproc.warpPerspective(
            mat,
            canonicalCanvas,
            transform,
            Size(targetW.toDouble(), targetH.toDouble()),
            Imgproc.INTER_LINEAR
        )

        transform.release()
        srcPoints.release()
        dstPoints.release()

        return canonicalCanvas
    }
}
