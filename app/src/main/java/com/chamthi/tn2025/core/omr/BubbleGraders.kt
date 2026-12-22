package com.chamthi.tn2025.core.omr

import com.chamthi.tn2025.core.template.Margins
import org.opencv.core.Core
import org.opencv.core.Mat
import org.opencv.core.MatOfPoint2f
import org.opencv.core.Point
import org.opencv.core.Rect
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc
import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class CirclePoint(
    val x: Double,
    val y: Double,
    val color: String // "Green", "Red", "Yellow"
)

data class Part1BlockResult(
    val answers: Map<Int, String>,
    val bubbleCentersInSub: Map<Int, Map<String, Point>>
)

data class Part2BlockResult(
    val answers: Map<Int, Map<String, Boolean?>>,
    val bubbleCentersInSub: Map<Int, Map<String, Map<Boolean, Point>>>
)

data class Part3BlockResult(
    val qNum: Int,
    val answerText: String,
    val colChars: List<Char>,
    val bubbleCentersInSub: List<Map<Char, Point>>
)

data class CodeBlockResult(
    val code: String,
    val greenCirclesInSub: List<CirclePoint>,
    val colRatios: List<DoubleArray> = emptyList()
)

object BubbleGraders {

    /**
     * Chuẩn hóa ảnh nhị phân tìm ô tô chì (GradeUtils2025.createThresh)
     * GaussianBlur(3x3, sigma=2.0) + adaptiveThreshold(GAUSSIAN_C, BINARY_INV, 41, 10.0) + erode(3x3)
     * Giúp xóa sạch đường viền in mảnh và chữ A, B, C, D in sẵn, chỉ giữ lại vết chì tô đậm.
     */
    fun createThresh(mat: Mat): Mat {
        val gray = Mat()
        when (mat.channels()) {
            4 -> Imgproc.cvtColor(mat, gray, Imgproc.COLOR_RGBA2GRAY)
            3 -> Imgproc.cvtColor(mat, gray, Imgproc.COLOR_BGR2GRAY)
            else -> mat.copyTo(gray)
        }
        val blurred = Mat()
        Imgproc.GaussianBlur(gray, blurred, Size(3.0, 3.0), 2.0)

        val thresh = Mat()
        Imgproc.adaptiveThreshold(
            blurred,
            thresh,
            255.0,
            Imgproc.ADAPTIVE_THRESH_GAUSSIAN_C,
            Imgproc.THRESH_BINARY_INV,
            41,
            10.0
        )

        val kernel = Imgproc.getStructuringElement(Imgproc.MORPH_RECT, Size(3.0, 3.0))
        val eroded = Mat()
        Imgproc.erode(thresh, eroded, kernel)

        gray.release()
        blurred.release()
        thresh.release()
        kernel.release()
        return eroded
    }

    /**
     * Ảnh nhị phân chuyên biệt cho khối Mã đề / Số báo danh:
     * Dùng C = 10.0 + erode(3x3) giúp xóa sạch đường viền tròn in sẵn (O) trên các phiếu in 1 phần hoặc toàn phần,
     * chỉ giữ lại nhân chì tô thực sự bên trong ô.
     */
    fun createThreshCode(mat: Mat): Mat {
        val gray = Mat()
        when (mat.channels()) {
            4 -> Imgproc.cvtColor(mat, gray, Imgproc.COLOR_RGBA2GRAY)
            3 -> Imgproc.cvtColor(mat, gray, Imgproc.COLOR_BGR2GRAY)
            else -> mat.copyTo(gray)
        }
        val blurred = Mat()
        Imgproc.GaussianBlur(gray, blurred, Size(3.0, 3.0), 2.0)

        val thresh = Mat()
        Imgproc.adaptiveThreshold(
            blurred,
            thresh,
            255.0,
            Imgproc.ADAPTIVE_THRESH_GAUSSIAN_C,
            Imgproc.THRESH_BINARY_INV,
            41,
            10.0
        )

        val kernel = Imgproc.getStructuringElement(Imgproc.MORPH_RECT, Size(3.0, 3.0))
        val eroded = Mat()
        Imgproc.erode(thresh, eroded, kernel)

        gray.release()
        blurred.release()
        thresh.release()
        kernel.release()
        return eroded
    }

    /**
     * Ảnh nhị phân bổ trợ cho trường hợp học sinh tô bút chì nhạt hoặc ánh sáng không đều:
     * Dùng adaptiveThreshold(GAUSSIAN_C, BINARY_INV, 35, 8.0) + erode nhẹ 2x2, chỉ đo vùng tâm 60% của ô.
     */
    fun createThreshSoft(mat: Mat): Mat {
        val gray = Mat()
        when (mat.channels()) {
            4 -> Imgproc.cvtColor(mat, gray, Imgproc.COLOR_RGBA2GRAY)
            3 -> Imgproc.cvtColor(mat, gray, Imgproc.COLOR_BGR2GRAY)
            else -> mat.copyTo(gray)
        }
        val blurred = Mat()
        Imgproc.GaussianBlur(gray, blurred, Size(3.0, 3.0), 1.5)

        val thresh = Mat()
        Imgproc.adaptiveThreshold(
            blurred,
            thresh,
            255.0,
            Imgproc.ADAPTIVE_THRESH_GAUSSIAN_C,
            Imgproc.THRESH_BINARY_INV,
            35,
            8.0
        )

        val kernel = Imgproc.getStructuringElement(Imgproc.MORPH_RECT, Size(2.0, 2.0))
        val eroded = Mat()
        Imgproc.erode(thresh, eroded, kernel)

        gray.release()
        blurred.release()
        thresh.release()
        kernel.release()
        return eroded
    }

    /**
     * Chuẩn hóa ảnh nhị phân tìm điểm neo đen (GradeUtils2025.createThreshBlack)
     * GaussianBlur(3x3, sigma=2.0) + adaptiveThreshold(MEAN_C, BINARY, 41, 10.0) + erode(3x3)
     * Ô đen đặc sẽ có giá trị pixel = 0 (countNonZero / area < 0.25).
     */
    fun createThreshBlack(mat: Mat): Mat {
        val gray = Mat()
        when (mat.channels()) {
            4 -> Imgproc.cvtColor(mat, gray, Imgproc.COLOR_RGBA2GRAY)
            3 -> Imgproc.cvtColor(mat, gray, Imgproc.COLOR_BGR2GRAY)
            else -> mat.copyTo(gray)
        }
        val blurred = Mat()
        Imgproc.GaussianBlur(gray, blurred, Size(3.0, 3.0), 2.0)

        val thresh = Mat()
        Imgproc.adaptiveThreshold(
            blurred,
            thresh,
            255.0,
            Imgproc.ADAPTIVE_THRESH_MEAN_C,
            Imgproc.THRESH_BINARY,
            41,
            10.0
        )

        val kernel = Imgproc.getStructuringElement(Imgproc.MORPH_RECT, Size(3.0, 3.0))
        val eroded = Mat()
        Imgproc.erode(thresh, eroded, kernel)

        gray.release()
        blurred.release()
        thresh.release()
        kernel.release()
        return eroded
    }

    private fun safeSubmatRatio(thresh: Mat, rect: Rect): Pair<Int, Double> {
        val safeX = max(0, min(thresh.cols() - 1, rect.x))
        val safeY = max(0, min(thresh.rows() - 1, rect.y))
        val safeW = max(1, min(thresh.cols() - safeX, rect.width))
        val safeH = max(1, min(thresh.rows() - safeY, rect.height))

        val roi = thresh.submat(Rect(safeX, safeY, safeW, safeH))
        val nonZero = Core.countNonZero(roi)
        val area = (safeW * safeH).toDouble()
        roi.release()
        return Pair(nonZero, nonZero.toDouble() / area)
    }

    private fun toGrayMat(mat: Mat): Mat {
        val gray = Mat()
        when (mat.channels()) {
            4 -> Imgproc.cvtColor(mat, gray, Imgproc.COLOR_RGBA2GRAY)
            3 -> Imgproc.cvtColor(mat, gray, Imgproc.COLOR_BGR2GRAY)
            else -> mat.copyTo(gray)
        }
        return gray
    }

    /**
     * Tính điểm độ đậm của 1 ô trắc nghiệm kết hợp:
     * 1. Kênh nhị phân chuẩn (thresh C=10, erode 3x3)
     * 2. Kênh nhị phân nhạy chì nhạt (threshSoft C=8, erode 2x2)
     * 3. Kênh độ sụt sáng lõi xám chuẩn hóa theo nền giấy cục bộ (grayDrop) — bất biến với bóng râm,
     *    ánh sáng không đều, giấy in đậm/nhạt và bắt chính xác cả vết bút chì tô rất nhạt.
     */
    private fun computeBubbleScore(thresh: Mat, threshSoft: Mat, graySub: Mat, rect: Rect): Double {
        val (_, fullRatio) = safeSubmatRatio(thresh, rect)

        val padX = max(1, (rect.width * 0.16).toInt())
        val padY = max(1, (rect.height * 0.16).toInt())
        val centerRect = Rect(
            rect.x + padX,
            rect.y + padY,
            max(2, rect.width - 2 * padX),
            max(2, rect.height - 2 * padY)
        )
        val (_, centerRatio) = safeSubmatRatio(thresh, centerRect)

        val softPadX = max(2, (rect.width * 0.22).toInt())
        val softPadY = max(2, (rect.height * 0.22).toInt())
        val softCenterRect = Rect(
            rect.x + softPadX,
            rect.y + softPadY,
            max(2, rect.width - 2 * softPadX),
            max(2, rect.height - 2 * softPadY)
        )
        val (_, softCenterRatio) = safeSubmatRatio(threshSoft, softCenterRect)

        val weightedEroded = 0.65 * centerRatio + 0.35 * fullRatio
        val binScore = max(fullRatio, max(weightedEroded, 0.55 * softCenterRatio))

        // Đo độ sụt sáng vùng lõi trung tâm (padding 24%) so với nền giấy cục bộ của chính ô đó (85th percentile)
        val W = graySub.cols()
        val H = graySub.rows()
        val cx = max(0, min(W - 1, rect.x))
        val cy = max(0, min(H - 1, rect.y))
        val cw = max(2, min(W - cx, rect.width))
        val ch = max(2, min(H - cy, rect.height))

        val cellRoi = graySub.submat(Rect(cx, cy, cw, ch))
        val cellBytes = ByteArray(cw * ch)
        try {
            cellRoi.get(0, 0, cellBytes)
        } finally {
            cellRoi.release()
        }
        val hist = IntArray(256)
        for (b in cellBytes) hist[b.toInt() and 0xFF]++
        val targetCellIdx = (cellBytes.size * 0.85).toInt().coerceIn(0, max(0, cellBytes.size - 1))
        var acc = 0
        var p85 = 255
        for (v in 0..255) {
            acc += hist[v]
            if (acc > targetCellIdx) {
                p85 = v
                break
            }
        }
        val localBg = max(100.0, p85.toDouble())

        val gPadX = max(2, (rect.width * 0.24).toInt())
        val gPadY = max(2, (rect.height * 0.24).toInt())
        val gx = max(0, min(W - 1, rect.x + gPadX))
        val gy = max(0, min(H - 1, rect.y + gPadY))
        val gw = max(2, min(W - gx, rect.width - 2 * gPadX))
        val gh = max(2, min(H - gy, rect.height - 2 * gPadY))

        val coreRoi = graySub.submat(Rect(gx, gy, gw, gh))
        val coreBytes = ByteArray(gw * gh)
        try {
            coreRoi.get(0, 0, coreBytes)
        } finally {
            coreRoi.release()
        }
        hist.fill(0)
        var coreSum = 0L
        for (b in coreBytes) {
            val v = b.toInt() and 0xFF
            hist[v]++
            coreSum += v
        }
        val coreMean = if (coreBytes.isNotEmpty()) coreSum.toDouble() / coreBytes.size else 255.0
        val targetCoreIdx = (coreBytes.size * 0.30).toInt().coerceIn(0, max(0, coreBytes.size - 1))
        acc = 0
        var p30 = 255
        for (v in 0..255) {
            acc += hist[v]
            if (acc > targetCoreIdx) {
                p30 = v
                break
            }
        }
        val coreP30 = p30.toDouble()

        val grayDrop = max(
            0.0,
            0.55 * ((localBg - coreMean) / localBg) + 0.45 * ((localBg - coreP30) / localBg)
        )

        return max(binScore, 0.50 * binScore + 0.65 * grayDrop)
    }

    private fun truncate2Decimals(value: Double): Double {
        return try {
            BigDecimal(value).setScale(2, RoundingMode.DOWN).toDouble()
        } catch (_: Exception) {
            0.0
        }
    }

    /**
     * Chấm 1 câu Phần I (4 ô A, B, C, D):
     * - Chọn ô có độ đậm cao nhất nếu vượt trung bình hàng >= 0.035.
     * - Chỉ báo tô đúp (-2 -> "?") khi có ô thứ 2 cũng vượt trung bình >= 0.045 VÀ đạt ít nhất 72% độ đậm của ô cao nhất.
     */
    private fun checkFillPart1(rects: List<Rect>, thresh: Mat, threshSoft: Mat, graySub: Mat): Int {
        if (rects.isEmpty()) return -1
        val scores = DoubleArray(rects.size) { i ->
            computeBubbleScore(thresh, threshSoft, graySub, rects[i])
        }
        val mean = scores.average()

        var bestIdx = -1
        var maxScore = -1.0
        var secondScore = -1.0

        for (i in scores.indices) {
            val s = scores[i]
            if (s > maxScore) {
                secondScore = maxScore
                maxScore = s
                bestIdx = i
            } else if (s > secondScore) {
                secondScore = s
            }
        }

        if (bestIdx == -1 || (maxScore - mean) < 0.035) {
            return -1
        }
        if ((secondScore - mean) >= 0.045 && secondScore >= maxScore * 0.72) {
            return -2
        }
        return bestIdx
    }

    /**
     * Chấm 1 cột Mã đề hoặc Số báo danh (10 ô từ 0..9):
     * Kết hợp cả kênh nhị phân C=10.0 (xóa viền vòng tròn rỗng) và kênh độ đậm lõi xám (inkScore)
     * để phân biệt chính xác 100%:
     *   + `0..9`: Khi học sinh tô ĐÚNG 1 Ô DUY NHẤT rõ ràng trong cột.
     *   + `-1`: Khi học sinh TÔ THIẾU / BỎ TRỐNG cột (hoặc chỉ có các vòng tròn rỗng in sẵn).
     *   + `-2`: Khi học sinh TÔ THỪA / TÔ NHIỀU Ô (từ 2 ô trở lên trong cùng 1 cột đều có vết chì).
     */
    private fun checkFillCodeColumn(
        rects: List<Rect>,
        threshCode: Mat,
        graySub: Mat,
        colX: Int,
        colW: Int
    ): Pair<Int, DoubleArray> {
        if (rects.isEmpty()) return Pair(-1, DoubleArray(0))

        // 1. Tỷ lệ pixel chì trên kênh nhị phân C=10 (đã bào sạch đường viền rỗng)
        val rawRatios = DoubleArray(rects.size) { i ->
            val (_, rFull) = safeSubmatRatio(threshCode, rects[i])
            truncate2Decimals(rFull)
        }

        // 2. Độ sáng nền (paper background) của cột trên ảnh xám
        val safeColX = max(0, min(graySub.cols() - 1, colX))
        val safeColW = max(1, min(graySub.cols() - safeColX, colW))
        val colRoi = graySub.submat(Rect(safeColX, 0, safeColW, graySub.rows()))
        val colBytes = ByteArray(colRoi.cols() * colRoi.rows())
        colRoi.get(0, 0, colBytes)
        colRoi.release()

        val colInts = IntArray(colBytes.size) { i -> colBytes[i].toInt() and 0xFF }
        colInts.sort()
        val bgIdx = (colInts.size * 0.80).toInt().coerceIn(0, colInts.size - 1)
        val bg = max(1.0, colInts[bgIdx].toDouble())

        // 3. Tính độ đậm lõi (inkScore) cho từng ô 0..9
        val inkScores = DoubleArray(rects.size) { i ->
            val r = rects[i]
            val px = max(1, (r.width * 0.22).toInt())
            val py = max(1, (r.height * 0.22).toInt())
            val coreW = max(2, r.width - 2 * px)
            val coreH = max(2, r.height - 2 * py)

            val safeX = max(0, min(graySub.cols() - 1, r.x + px))
            val safeY = max(0, min(graySub.rows() - 1, r.y + py))
            val safeW = max(1, min(graySub.cols() - safeX, coreW))
            val safeH = max(1, min(graySub.rows() - safeY, coreH))

            val coreRoi = graySub.submat(Rect(safeX, safeY, safeW, safeH))
            val coreBytes = ByteArray(safeW * safeH)
            coreRoi.get(0, 0, coreBytes)
            coreRoi.release()

            val coreInts = IntArray(coreBytes.size) { j -> coreBytes[j].toInt() and 0xFF }
            coreInts.sort()
            val coreMean = coreInts.average()
            val p15Idx = (coreInts.size * 0.15).toInt().coerceIn(0, coreInts.size - 1)
            val p15 = coreInts[p15Idx].toDouble()

            val coreDrop = max(0.0, (bg - coreMean) / bg)
            val p15Drop = max(0.0, (bg - p15) / bg)
            0.50 * coreDrop + 0.50 * p15Drop
        }

        // 4. Kết hợp điểm số: 55% inkScore + 45% rawRatio
        val combinedScores = DoubleArray(rects.size) { i ->
            0.55 * inkScores[i] + 0.45 * rawRatios[i]
        }

        var bestIdx = -1
        var secIdx = -1
        var maxCombined = -1.0
        var secCombined = -1.0

        for (i in combinedScores.indices) {
            val c = combinedScores[i]
            if (c > maxCombined) {
                secCombined = maxCombined
                secIdx = bestIdx
                maxCombined = c
                bestIdx = i
            } else if (c > secCombined) {
                secCombined = c
                secIdx = i
            }
        }

        val sortedAsc = combinedScores.sortedArray()
        val baseline = sortedAsc.take(6).average()

        // 5. Kiểm tra TÔ THỪA NHIỀU Ô (học sinh tô từ 2 ô trở lên trong 1 cột)
        val isMultiFill = secCombined >= 0.18 &&
            (secCombined - baseline) >= 0.10 &&
            secCombined >= maxCombined * 0.62 &&
            secIdx in inkScores.indices &&
            inkScores[secIdx] >= 0.23

        if (isMultiFill) {
            return Pair(-2, combinedScores)
        }

        // 6. Kiểm tra TÔ ĐÚNG 1 Ô DUY NHẤT
        val isSingleClear = maxCombined >= 0.19 &&
            (maxCombined - baseline) >= 0.10 &&
            (maxCombined - secCombined) >= 0.065 &&
            bestIdx in inkScores.indices &&
            inkScores[bestIdx] >= 0.23

        val isSingleFaint = maxCombined >= 0.16 &&
            (maxCombined - baseline) >= 0.08 &&
            (maxCombined - secCombined) >= 0.075 &&
            bestIdx in inkScores.indices &&
            inkScores[bestIdx] >= 0.20

        if (isSingleClear || isSingleFaint) {
            return Pair(bestIdx, combinedScores)
        }

        // 7. Không có ô nào vượt ngưỡng tô -> TÔ THIẾU / BỎ TRỐNG cột
        return Pair(-1, combinedScores)
    }

    /**
     * Chấm Phần I: Trắc nghiệm 4 lựa chọn (A, B, C, D)
     */
    fun gradePart1(blockMat: Mat, margins: Margins, physicalRows: Int, questionCount: Int, startQIndex: Int): Part1BlockResult {
        val W = blockMat.cols()
        val H = blockMat.rows()

        val subX = (W * margins.leftRatio).toInt()
        val subY = (H * margins.topRatio).toInt()
        val subW = (W * (1.0 - margins.leftRatio - margins.rightRatio)).toInt().coerceAtLeast(10)
        val subH = (H * (1.0 - margins.topRatio - margins.bottomRatio)).toInt().coerceAtLeast(10)

        val subMat = blockMat.submat(Rect(subX, subY, min(W - subX, subW), min(H - subY, subH)))
        var thresh: Mat? = null
        var threshSoft: Mat? = null
        var graySub: Mat? = null
        val results = mutableMapOf<Int, String>()
        val centers = mutableMapOf<Int, Map<String, Point>>()
        val labels = listOf("A", "B", "C", "D")

        try {
            thresh = createThresh(subMat)
            threshSoft = createThreshSoft(subMat)
            graySub = toGrayMat(subMat)

            val rowCount = physicalRows.coerceAtLeast(1)
            val safeQCount = questionCount.coerceIn(0, rowCount)
            val d = thresh.rows() / rowCount.toDouble()
            val stepX = (thresh.cols() - d) / 3.0

            for (row in 0 until safeQCount) {
                val qNum = startQIndex + row
                val rowRects = mutableListOf<Rect>()
                val qCenters = mutableMapOf<String, Point>()

                for (col in 0..3) {
                    val lx = (col * stepX).toInt()
                    val ly = (row * d).toInt()
                    rowRects.add(Rect(lx, ly, d.toInt(), d.toInt()))

                    val cx = subX + col * stepX + 0.5 * d
                    val cy = subY + row * d + 0.5 * d
                    qCenters[labels[col]] = Point(cx, cy)
                }
                centers[qNum] = qCenters

                val fillRes = checkFillPart1(rowRects, thresh, threshSoft, graySub)
                results[qNum] = when (fillRes) {
                    in 0..3 -> labels[fillRes]
                    -2 -> "?"
                    else -> ""
                }
            }
        } finally {
            graySub?.release()
            thresh?.release()
            threshSoft?.release()
            subMat.release()
        }
        return Part1BlockResult(results, centers)
    }

    /**
     * Đánh giá cặp ô Đúng/Sai của 1 ý (a, b, c, d):
     * - Nếu chênh lệch < 0.045 hoặc học sinh tô đúp cả 2 ô Đ và S (min >= 0.28 và min >= max * 0.72) -> null (không tính điểm).
     * - Ngược lại -> true nếu chọn Đúng, false nếu chọn Sai.
     */
    private fun evaluateTrueFalsePair(dDung: Double, dSai: Double): Boolean? {
        if (abs(dDung - dSai) < 0.045) return null
        val minScore = min(dDung, dSai)
        val maxScore = max(dDung, dSai)
        if (minScore >= 0.28 && minScore >= maxScore * 0.72) return null
        return dDung > dSai
    }

    /**
     * Chấm Phần II: Đúng/Sai (Mỗi khối 2 câu, mỗi câu 4 ý a, b, c, d)
     * Kết hợp vùng tâm ô tô chì và ngưỡng nhạy 0.045 để bắt chính xác cả vết chì tô nhạt.
     */
    fun gradePart2(blockMat: Mat, margins: Margins, startQIndex: Int): Part2BlockResult {
        val W = blockMat.cols()
        val H = blockMat.rows()

        val subX = (W * margins.leftRatio).toInt()
        val subY = (H * margins.topRatio).toInt()
        val subW = (W * (1.0 - margins.leftRatio - margins.rightRatio)).toInt().coerceAtLeast(10)
        val subH = (H * (1.0 - margins.topRatio - margins.bottomRatio)).toInt().coerceAtLeast(10)

        val subMat = blockMat.submat(Rect(subX, subY, min(W - subX, subW), min(H - subY, subH)))
        var thresh: Mat? = null
        var threshSoft: Mat? = null
        var graySub: Mat? = null
        val subLabels = listOf("a", "b", "c", "d")
        val q1Answers = mutableMapOf<String, Boolean?>()
        val q2Answers = mutableMapOf<String, Boolean?>()
        val q1Centers = mutableMapOf<String, Map<Boolean, Point>>()
        val q2Centers = mutableMapOf<String, Map<Boolean, Point>>()

        try {
            thresh = createThresh(subMat)
            threshSoft = createThreshSoft(subMat)
            graySub = toGrayMat(subMat)

            val d = thresh.rows() / 4.0
            val stepX = (thresh.cols() - d) / 3.0

            for (row in 0..3) {
                val label = subLabels[row]
                val ly = (row * d).toInt()
                val cy = subY + row * d + 0.5 * d

                // Câu lẻ (Q1): Col 0 (Đúng), Col 1 (Sai)
                val dDung1 = computeBubbleScore(thresh, threshSoft, graySub, Rect((0 * stepX).toInt(), ly, d.toInt(), d.toInt()))
                val dSai1  = computeBubbleScore(thresh, threshSoft, graySub, Rect((1 * stepX).toInt(), ly, d.toInt(), d.toInt()))
                q1Answers[label] = evaluateTrueFalsePair(dDung1, dSai1)
                q1Centers[label] = mapOf(
                    true to Point(subX + 0 * stepX + 0.5 * d, cy),
                    false to Point(subX + 1 * stepX + 0.5 * d, cy)
                )

                // Câu chẵn (Q2): Col 2 (Đúng), Col 3 (Sai)
                val dDung2 = computeBubbleScore(thresh, threshSoft, graySub, Rect((2 * stepX).toInt(), ly, d.toInt(), d.toInt()))
                val dSai2  = computeBubbleScore(thresh, threshSoft, graySub, Rect((3 * stepX).toInt(), ly, d.toInt(), d.toInt()))
                q2Answers[label] = evaluateTrueFalsePair(dDung2, dSai2)
                q2Centers[label] = mapOf(
                    true to Point(subX + 2 * stepX + 0.5 * d, cy),
                    false to Point(subX + 3 * stepX + 0.5 * d, cy)
                )
            }
        } finally {
            graySub?.release()
            thresh?.release()
            threshSoft?.release()
            subMat.release()
        }
        return Part2BlockResult(
            answers = mapOf(startQIndex to q1Answers, startQIndex + 1 to q2Answers),
            bubbleCentersInSub = mapOf(startQIndex to q1Centers, startQIndex + 1 to q2Centers)
        )
    }

    /**
     * Chấm Phần II: Đúng/Sai cho khối đơn 1 câu (2 cột Đ-S x 4 hàng a-b-c-d)
     */
    fun gradePart2Single(blockMat: Mat, margins: Margins, qNum: Int): Part2BlockResult {
        val W = blockMat.cols()
        val H = blockMat.rows()

        val subX = (W * margins.leftRatio).toInt()
        val subY = (H * margins.topRatio).toInt()
        val subW = (W * (1.0 - margins.leftRatio - margins.rightRatio)).toInt().coerceAtLeast(10)
        val subH = (H * (1.0 - margins.topRatio - margins.bottomRatio)).toInt().coerceAtLeast(10)

        val subMat = blockMat.submat(Rect(subX, subY, min(W - subX, subW), min(H - subY, subH)))
        val thresh = createThresh(subMat)
        val threshSoft = createThreshSoft(subMat)
        val graySub = toGrayMat(subMat)

        val d = thresh.rows() / 4.0
        val stepX = (thresh.cols() - d) / 1.0

        val subLabels = listOf("a", "b", "c", "d")
        val qAnswers = mutableMapOf<String, Boolean?>()
        val qCenters = mutableMapOf<String, Map<Boolean, Point>>()

        for (row in 0..3) {
            val label = subLabels[row]
            val ly = (row * d).toInt()
            val cy = subY + row * d + 0.5 * d

            val dDung = computeBubbleScore(thresh, threshSoft, graySub, Rect((0 * stepX).toInt(), ly, d.toInt(), d.toInt()))
            val dSai  = computeBubbleScore(thresh, threshSoft, graySub, Rect((1 * stepX).toInt(), ly, d.toInt(), d.toInt()))
            qAnswers[label] = evaluateTrueFalsePair(dDung, dSai)
            qCenters[label] = mapOf(
                true to Point(subX + 0 * stepX + 0.5 * d, cy),
                false to Point(subX + 1 * stepX + 0.5 * d, cy)
            )
        }

        graySub.release()
        thresh.release()
        threshSoft.release()
        subMat.release()
        return Part2BlockResult(
            answers = mapOf(qNum to qAnswers),
            bubbleCentersInSub = mapOf(qNum to qCenters)
        )
    }

    /**
     * Chấm Phần III: Trả lời ngắn (Mỗi khối 1 câu, 4 cột x 12 hàng)
     * Hàng 0: '-', Hàng 1: ',', Hàng 2..11: '0'..'9'
     */
    fun gradePart3(blockMat: Mat, margins: Margins, qNum: Int): Part3BlockResult {
        val W = blockMat.cols()
        val H = blockMat.rows()

        val subX = (W * margins.leftRatio).toInt()
        val subY = (H * margins.topRatio).toInt()
        val subW = (W * (1.0 - margins.leftRatio - margins.rightRatio)).toInt().coerceAtLeast(10)
        val subH = (H * (1.0 - margins.topRatio - margins.bottomRatio)).toInt().coerceAtLeast(10)

        val subMat = blockMat.submat(Rect(subX, subY, min(W - subX, subW), min(H - subY, subH)))
        val thresh = createThresh(subMat)

        val d = thresh.rows() / 12.0
        val stepX = (thresh.cols() - d) / 3.0

        val sb = StringBuilder()
        val colChars = mutableListOf<Char>()
        val colCentersList = mutableListOf<Map<Char, Point>>()

        val rowToChar = mapOf(
            0 to '-',
            1 to ',',
            2 to '0', 3 to '1', 4 to '2', 5 to '3', 6 to '4',
            7 to '5', 8 to '6', 9 to '7', 10 to '8', 11 to '9'
        )

        for (col in 0..3) {
            val lx = (col * stepX).toInt()
            val cx = subX + col * stepX + 0.5 * d
            val charCenters = mutableMapOf<Char, Point>()

            val validRows = mutableListOf<Pair<Int, Double>>()
            for (row in 0..11) {
                val ch = rowToChar[row] ?: continue
                val cy = subY + row * d + 0.5 * d
                charCenters[ch] = Point(cx, cy)

                // Ràng buộc hàng hợp lệ theo cột giống GradeUtils2025.checkFillQMP3
                if (col == 0 && row == 1) continue
                if ((col == 1 || col == 2) && row == 0) continue
                if (col == 3 && (row == 0 || row == 1)) continue

                val ly = (row * d).toInt()
                val (_, rawRatio) = safeSubmatRatio(thresh, Rect(lx, ly, d.toInt(), d.toInt()))
                val roundedRatio = (rawRatio * 100.0).roundToInt() / 100.0
                validRows.add(Pair(row, roundedRatio))
            }
            colCentersList.add(charCenters)

            val mean = validRows.map { it.second }.average()
            val variance = validRows.map { (it.second - mean) * (it.second - mean) }.average()
            val stdDev = sqrt(variance)

            if (stdDev >= 0.04 && validRows.isNotEmpty()) {
                val sortedDesc = validRows.sortedByDescending { it.second }
                val best = sortedDesc[0]
                val second = sortedDesc.getOrNull(1)
                val baseline = if (sortedDesc.size > 2) {
                    sortedDesc.drop(2).map { it.second }.average()
                } else {
                    0.0
                }
                val isMultiFill = second != null &&
                    (second.second - baseline) >= 0.08 &&
                    second.second >= best.second * 0.65

                if (isMultiFill) {
                    colChars.add('?')
                    sb.append('?')
                } else {
                    val ch = rowToChar[best.first] ?: ' '
                    colChars.add(ch)
                    if (ch != ' ') sb.append(ch)
                }
            } else {
                colChars.add(' ')
            }
        }

        thresh.release()
        subMat.release()
        return Part3BlockResult(qNum, sb.toString(), colChars, colCentersList)
    }

    /** Độ nâng tối thiểu của ô tô so với trung vị cột (Phần III - đo lõi trong vòng tròn). */
    private const val P3_CORE_FILL_LIFT = 0.10
    /** Ô thứ 2 phải đạt tối thiểu tỷ lệ này so với ô cao nhất mới bị coi là tô đúp. */
    private const val P3_CORE_MULTI_RATIO = 0.55

    /**
     * Chấm Phần III bằng cách CHỈ ĐO LÕI BÊN TRONG vòng tròn (mặt nạ tròn bán kính 0.26*d),
     * không tính đường viền in đen của ô. Dùng riêng cho mẫu phiếu có ô Phần III nhỏ
     * (Kiểm tra 15 phút - Toán), KHÔNG ảnh hưởng tới các mẫu phiếu khác.
     *
     * - Điểm mỗi ô = độ sụt sáng lõi so với nền giấy cục bộ của chính ô đó (85th percentile).
     *   Ô trống ~0.01–0.06, ô tô chì ~0.18–0.70 (đo trên ảnh thực tế).
     * - So sánh với trung vị của cột (bất biến với bóng râm / giấy in đậm nhạt).
     * - Tô đúp: ô thứ 2 cũng vượt ngưỡng và đạt >= 55% độ nâng của ô cao nhất -> '?'.
     */
    fun gradePart3InnerCore(blockMat: Mat, margins: Margins, qNum: Int): Part3BlockResult {
        val W = blockMat.cols()
        val H = blockMat.rows()

        val subX = (W * margins.leftRatio).toInt()
        val subY = (H * margins.topRatio).toInt()
        val subW = (W * (1.0 - margins.leftRatio - margins.rightRatio)).toInt().coerceAtLeast(10)
        val subH = (H * (1.0 - margins.topRatio - margins.bottomRatio)).toInt().coerceAtLeast(10)

        val subMat = blockMat.submat(Rect(subX, subY, min(W - subX, subW), min(H - subY, subH)))
        val gray = toGrayMat(subMat)
        subMat.release()

        val gw = gray.cols()
        val gh = gray.rows()
        val pixels = ByteArray(gw * gh)
        gray.get(0, 0, pixels)
        gray.release()

        val d = gh / 12.0
        val stepX = (gw - d) / 3.0
        val r = max(3.0, d * 0.26)
        val r2 = r * r

        val rowToChar = mapOf(
            0 to '-',
            1 to ',',
            2 to '0', 3 to '1', 4 to '2', 5 to '3', 6 to '4',
            7 to '5', 8 to '6', 9 to '7', 10 to '8', 11 to '9'
        )

        val sb = StringBuilder()
        val colChars = mutableListOf<Char>()
        val colCentersList = mutableListOf<Map<Char, Point>>()

        for (col in 0..3) {
            val charCenters = mutableMapOf<Char, Point>()
            val scores = mutableListOf<Pair<Int, Double>>()

            for (row in 0..11) {
                val ch = rowToChar[row] ?: continue
                val cxLocal = col * stepX + 0.5 * d
                val cyLocal = row * d + 0.5 * d
                charCenters[ch] = Point(subX + cxLocal, subY + cyLocal)

                if (col == 0 && row == 1) continue
                if ((col == 1 || col == 2) && row == 0) continue
                if (col == 3 && (row == 0 || row == 1)) continue

                // Nền giấy cục bộ của ô (85th percentile)
                val x0 = (col * stepX).toInt().coerceIn(0, gw - 1)
                val y0 = (row * d).toInt().coerceIn(0, gh - 1)
                val x1 = (x0 + d.toInt()).coerceIn(x0 + 1, gw)
                val y1 = (y0 + d.toInt()).coerceIn(y0 + 1, gh)
                val cellVals = IntArray((x1 - x0) * (y1 - y0))
                var k = 0
                for (yy in y0 until y1) {
                    val base = yy * gw
                    for (xx in x0 until x1) {
                        cellVals[k++] = pixels[base + xx].toInt() and 0xFF
                    }
                }
                cellVals.sort()
                val bg = max(100.0, cellVals[(cellVals.size * 0.85).toInt().coerceIn(0, cellVals.size - 1)].toDouble())

                // Lõi tròn bên trong vòng tròn (không chạm viền in)
                val coreList = ArrayList<Int>()
                val cx0 = (cxLocal - r).toInt().coerceAtLeast(0)
                val cx1 = (cxLocal + r).toInt().coerceAtMost(gw - 1)
                val cy0 = (cyLocal - r).toInt().coerceAtLeast(0)
                val cy1 = (cyLocal + r).toInt().coerceAtMost(gh - 1)
                for (yy in cy0..cy1) {
                    val dy = yy - cyLocal
                    for (xx in cx0..cx1) {
                        val dx = xx - cxLocal
                        if (dx * dx + dy * dy <= r2) {
                            coreList.add(pixels[yy * gw + xx].toInt() and 0xFF)
                        }
                    }
                }
                if (coreList.isEmpty()) {
                    scores.add(Pair(row, 0.0))
                    continue
                }
                coreList.sort()
                val coreMean = coreList.average()
                val coreP30 = coreList[(coreList.size * 0.30).toInt().coerceIn(0, coreList.size - 1)].toDouble()
                val drop = max(0.0, 0.55 * ((bg - coreMean) / bg) + 0.45 * ((bg - coreP30) / bg))
                scores.add(Pair(row, drop))
            }
            colCentersList.add(charCenters)

            if (scores.size < 2) {
                colChars.add(' ')
                continue
            }
            val sortedVals = scores.map { it.second }.sorted()
            val median = if (sortedVals.size % 2 == 1) {
                sortedVals[sortedVals.size / 2]
            } else {
                (sortedVals[sortedVals.size / 2 - 1] + sortedVals[sortedVals.size / 2]) / 2.0
            }
            val sortedDesc = scores.sortedByDescending { it.second }
            val best = sortedDesc[0]
            val second = sortedDesc[1]
            val lift = best.second - median
            val lift2 = second.second - median

            if (lift >= P3_CORE_FILL_LIFT) {
                if (lift2 >= P3_CORE_FILL_LIFT && lift2 >= lift * P3_CORE_MULTI_RATIO) {
                    colChars.add('?')
                    sb.append('?')
                } else {
                    val ch = rowToChar[best.first] ?: ' '
                    colChars.add(ch)
                    if (ch != ' ') sb.append(ch)
                }
            } else {
                colChars.add(' ')
            }
        }

        return Part3BlockResult(qNum, sb.toString(), colChars, colCentersList)
    }

    /**
     * Quét Mã đề thi (3 cột) hoặc Số báo danh (6 cột)
     */
    fun gradeCode(blockMat: Mat, margins: Margins, colCount: Int, isStudentCode: Boolean): CodeBlockResult {
        val W = blockMat.cols()
        val H = blockMat.rows()

        val subX = (W * margins.leftRatio).toInt()
        val subY = (H * margins.topRatio).toInt()
        val subW = (W * (1.0 - margins.leftRatio - margins.rightRatio)).toInt().coerceAtLeast(10)
        val subH = (H * (1.0 - margins.topRatio - margins.bottomRatio)).toInt().coerceAtLeast(10)

        val subMat = blockMat.submat(Rect(subX, subY, min(W - subX, subW), min(H - subY, subH)))
        val threshCode = createThreshCode(subMat)
        val graySub = Mat()
        when (subMat.channels()) {
            4 -> Imgproc.cvtColor(subMat, graySub, Imgproc.COLOR_RGBA2GRAY)
            3 -> Imgproc.cvtColor(subMat, graySub, Imgproc.COLOR_BGR2GRAY)
            else -> subMat.copyTo(graySub)
        }

        val cellH = threshCode.rows() / 10.0
        val cellW = threshCode.cols() / colCount.toDouble()

        val sb = StringBuilder()
        val circles = mutableListOf<CirclePoint>()
        val colRatios = mutableListOf<DoubleArray>()

        for (col in 0 until colCount) {
            val lx = (col * cellW).toInt()
            val colRects = mutableListOf<Rect>()
            for (row in 0..9) {
                val ly = (row * cellH).toInt()
                colRects.add(Rect(lx, ly, cellW.toInt().coerceAtLeast(2), cellH.toInt().coerceAtLeast(2)))
            }

            val (digit, scores) = checkFillCodeColumn(colRects, threshCode, graySub, lx, cellW.toInt().coerceAtLeast(2))
            colRatios.add(scores)

            when {
                digit in 0..9 -> {
                    sb.append(digit)
                    val cx = subX + col * cellW + 0.5 * cellW
                    val cy = subY + digit * cellH + 0.5 * cellH
                    circles.add(CirclePoint(cx, cy, "Green"))
                }
                digit == -2 -> {
                    // Học sinh tô thừa nhiều ô trong cùng 1 cột
                    sb.append("X")
                }
                else -> {
                    // Học sinh bỏ trống cột (tô thiếu)
                    sb.append(if (isStudentCode) "_" else "?")
                }
            }
        }

        graySub.release()
        threshCode.release()
        subMat.release()
        return CodeBlockResult(sb.toString(), circles, colRatios)
    }

    /**
     * Độ lệch mật độ mực in sẵn đặc trưng của từng chữ số 0..9 bên trong vòng tròn mẫu Bộ GD 2025 (CV1239):
     * Các chữ số có nét kép như '8', '6', '5', '9' có lượng mực in sẵn nhiều hơn '1', '3', '0'.
     * Bù trừ hằng số hình học này giúp chuẩn hóa mặt phẳng nền của cả 10 hàng 0..9 về cùng 1 mức.
     */
    private val NUMBERED_DIGIT_INK_OFFSET = doubleArrayOf(
        0.000, // 0
        -0.010, // 1
        0.007, // 2
        -0.009, // 3
        0.003, // 4
        0.015, // 5
        0.028, // 6
        0.003, // 7
        0.041, // 8
        0.014  // 9
    )

    /**
     * Chấm Mã đề (4 cột) hoặc SBD (8 cột / 6 cột) dành riêng cho các mẫu phiếu có IN SẴN CHỮ SỐ (0..9)
     * bên trong từng vòng tròn tô chì (ví dụ mẫu chuẩn Bộ GD&ĐT 2025 - CV1239).
     *
     * Thuật toán:
     * - Chuẩn hóa độ sáng nền giấy cục bộ (localBg = 85th percentile) ngay trên từng ô (col, row)
     *   để triệt tiêu hoàn toàn bóng râm hoặc độ chênh sáng dọc theo cột.
     * - Kết hợp độ sụt sáng của 25% pixel tối nhất (bắt chấm chì lệch tâm), trung bình lõi (mean)
     *   và trung vị lõi (median p50), trừ đi độ lệch mật độ chữ in sẵn NUMBERED_DIGIT_INK_OFFSET[row].
     */
    fun gradeNumberedCode(
        blockMat: Mat,
        margins: Margins,
        colCount: Int,
        isStudentCode: Boolean
    ): CodeBlockResult {
        val W = blockMat.cols()
        val H = blockMat.rows()

        val subX = (W * margins.leftRatio).toInt()
        val subY = (H * margins.topRatio).toInt()
        val subW = (W * (1.0 - margins.leftRatio - margins.rightRatio)).toInt().coerceAtLeast(10)
        val subH = (H * (1.0 - margins.topRatio - margins.bottomRatio)).toInt().coerceAtLeast(10)

        val subMat = blockMat.submat(Rect(subX, subY, min(W - subX, subW), min(H - subY, subH)))
        val graySub = toGrayMat(subMat)

        val sw = graySub.cols()
        val sh = graySub.rows()
        val cellW = sw / colCount.toDouble()
        val cellH = sh / 10.0
        val radius = max(4, (min(cellW, cellH) * 0.33).toInt())

        val sb = StringBuilder()
        val circles = mutableListOf<CirclePoint>()
        val colRatios = mutableListOf<DoubleArray>()

        for (col in 0 until colCount) {
            val scores = DoubleArray(10)

            for (row in 0..9) {
                val cx = (col * cellW + 0.5 * cellW).toInt()
                val cy = (row * cellH + 0.5 * cellH).toInt()

                // Nền giấy trắng cục bộ tại chính ô (col, row)
                val x0 = max(0, (col * cellW).toInt())
                val y0 = max(0, (row * cellH).toInt())
                val x1 = min(sw, ((col + 1) * cellW).toInt())
                val y1 = min(sh, ((row + 1) * cellH).toInt())
                val cw = max(2, x1 - x0)
                val ch = max(2, y1 - y0)

                val cellRoi = graySub.submat(Rect(x0, y0, cw, ch))
                val cellBytes = ByteArray(cw * ch)
                cellRoi.get(0, 0, cellBytes)
                cellRoi.release()
                val cellInts = IntArray(cellBytes.size) { i -> cellBytes[i].toInt() and 0xFF }
                cellInts.sort()
                val localBg = max(120.0, cellInts[(cellInts.size * 0.85).toInt().coerceIn(0, cellInts.size - 1)].toDouble())

                // Vùng lõi hình tròn của ô (col, row)
                val rx = max(0, cx - radius)
                val ry = max(0, cy - radius)
                val rw = min(sw - rx, radius * 2)
                val rh = min(sh - ry, radius * 2)

                if (rw <= 0 || rh <= 0) {
                    scores[row] = 0.0
                    continue
                }

                val patch = graySub.submat(Rect(rx, ry, rw, rh))
                val patchBytes = ByteArray(rw * rh)
                patch.get(0, 0, patchBytes)
                patch.release()

                val coreInts = IntArray(patchBytes.size) { i -> patchBytes[i].toInt() and 0xFF }
                coreInts.sort()
                val n = coreInts.size
                val dark25Count = max(1, (n * 0.25).toInt())
                var dark25Sum = 0.0
                for (i in 0 until dark25Count) {
                    dark25Sum += coreInts[i]
                }
                val dark25Mean = dark25Sum / dark25Count
                val coreMean = coreInts.average()
                val coreP50 = coreInts[(n * 0.50).toInt().coerceIn(0, n - 1)].toDouble()

                val dropD25 = max(0.0, (localBg - dark25Mean) / localBg)
                val dropMean = max(0.0, (localBg - coreMean) / localBg)
                val dropP50 = max(0.0, (localBg - coreP50) / localBg)

                val rawScore = 0.45 * dropD25 + 0.35 * dropMean + 0.20 * dropP50
                scores[row] = max(0.0, rawScore - NUMBERED_DIGIT_INK_OFFSET[row])
            }

            colRatios.add(scores)

            // Tìm 2 ô có điểm cao nhất trong cột
            var bestIdx = -1
            var secIdx = -1
            var bestScore = -1.0
            var secScore = -1.0

            for (i in scores.indices) {
                val sc = scores[i]
                if (sc > bestScore) {
                    secScore = bestScore
                    secIdx = bestIdx
                    bestScore = sc
                    bestIdx = i
                } else if (sc > secScore) {
                    secScore = sc
                    secIdx = i
                }
            }

            val sortedScores = scores.sortedArray()
            val baseline = sortedScores.take(6).average()
            val bestDrop = bestScore - baseline
            val secDrop = secScore - baseline
            val diff = bestScore - secScore

            // Với 2 cột đầu của SBD 8 cột (khi quét phiếu biến thể SBD 6 cột, vùng này nằm ngoài bảng SBD),
            // yêu cầu ngưỡng rõ ràng hơn để không bắt nhầm đường kẻ dọc của khung thông tin thí sinh.
            val isOptionalLeadingSbdCol = isStudentCode && colCount == 8 && col < 2
            val minBestDrop = if (isOptionalLeadingSbdCol) 0.11 else if (isStudentCode) 0.028 else 0.045
            val minDiff = if (isOptionalLeadingSbdCol) 0.055 else if (isStudentCode) 0.015 else 0.022

            when {
                !isOptionalLeadingSbdCol && bestDrop >= 0.095 && secDrop >= 0.090 && diff < 0.045 && secScore >= bestScore * 0.68 -> {
                    // Học sinh tô trùng nhiều ô trong cùng 1 cột
                    sb.append("X")
                }
                bestDrop >= minBestDrop && diff >= minDiff -> {
                    // Tô đúng 1 ô duy nhất
                    sb.append(bestIdx)
                    val ptX = subX + col * cellW + 0.5 * cellW
                    val ptY = subY + bestIdx * cellH + 0.5 * cellH
                    circles.add(CirclePoint(ptX, ptY, "Green"))
                }
                else -> {
                    // Tô thiếu / Bỏ trống cột
                    sb.append(if (isStudentCode) "_" else "?")
                }
            }
        }

        graySub.release()
        subMat.release()
        return CodeBlockResult(sb.toString(), circles, colRatios)
    }

    /**
     * Chuyển đổi tọa độ điểm từ ảnh khối con (subMat) về ảnh phiếu gốc (canonicalCanvas)
     * bằng ma trận nghịch đảo Core.invert(transformMatrix) + Core.perspectiveTransform
     */
    fun transformPointToLargeImage(pt: Point, invTransform: Mat): Point {
        val src = MatOfPoint2f(pt)
        val dst = MatOfPoint2f()
        Core.perspectiveTransform(src, dst, invTransform)
        val arr = dst.toArray()
        val res = if (arr.isNotEmpty()) arr[0] else pt
        src.release()
        dst.release()
        return res
    }
}
