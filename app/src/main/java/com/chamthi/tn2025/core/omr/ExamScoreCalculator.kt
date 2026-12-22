package com.chamthi.tn2025.core.omr

import com.chamthi.tn2025.data.db.KeyCode
import com.chamthi.tn2025.data.db.Quiz
import org.opencv.core.Mat
import org.opencv.core.Point
import org.opencv.core.Scalar
import org.opencv.imgproc.Imgproc
import java.util.Locale
import kotlin.math.round

data class DetailedScoreResult(
    val scorePart1: Double,
    val scorePart2: Double,
    val scorePart3: Double,
    val totalScore: Double,
    val correctCountP1: Int,
    val correctCountP2: Int,
    val correctCountP3: Int,
    val part2SubCounts: Map<Int, Int> = emptyMap(),
    val part2SummaryText: String = "0/0 = 0.00"
)

object ExamScoreCalculator {

    fun calculateScore(scanResult: SheetScanResult, quiz: Quiz, keyCode: KeyCode): DetailedScoreResult {
        // --- 1. CHẤM PHẦN I ---
        var scoreP1 = 0.0
        var correctP1 = 0
        for (q in 1..quiz.numPart1) {
            val studentAns = scanResult.part1Answers[q]?.trim()?.uppercase() ?: ""
            val keyAns = keyCode.part1Keys[q]?.trim()?.uppercase() ?: ""
            if (studentAns.isNotEmpty() && studentAns == keyAns) {
                scoreP1 += quiz.scorePerPart1
                correctP1++
            }
        }

        // --- 2. CHẤM PHẦN II ---
        var scoreP2 = 0.0
        var correctP2 = 0
        val p2SubCounts = mutableMapOf<Int, Int>()
        val p2Parts = mutableListOf<String>()

        for (q in 1..quiz.numPart2) {
            val studentSubAnswers = scanResult.part2Answers[q] ?: emptyMap()
            val keySubAnswers = keyCode.part2Keys[q] ?: emptyMap()

            var subCorrectCount = 0
            for (sub in listOf("a", "b", "c", "d")) {
                val studentVal = studentSubAnswers[sub]
                val keyVal = keySubAnswers[sub]
                if (studentVal != null && keyVal != null && studentVal == keyVal) {
                    subCorrectCount++
                }
            }

            p2SubCounts[q] = subCorrectCount
            p2Parts.add("$subCorrectCount/4")

            val questionScore = when (subCorrectCount) {
                1 -> quiz.scorePart2_1
                2 -> quiz.scorePart2_2
                3 -> quiz.scorePart2_3
                4 -> quiz.scorePart2_4
                else -> 0.0
            }
            scoreP2 += questionScore
            if (subCorrectCount == 4) correctP2++
        }

        // --- 3. CHẤM PHẦN III ---
        var scoreP3 = 0.0
        var correctP3 = 0
        for (q in 1..quiz.numPart3) {
            val studentAns = normalizeNumber(scanResult.part3Answers[q] ?: "")
            val keyAns = normalizeNumber(keyCode.part3Keys[q] ?: "")
            if (isPart3Match(studentAns, keyAns)) {
                scoreP3 += quiz.scorePerPart3
                correctP3++
            }
        }

        val roundedP1 = round(scoreP1 * 100.0) / 100.0
        val roundedP2 = round(scoreP2 * 100.0) / 100.0
        val roundedP3 = round(scoreP3 * 100.0) / 100.0
        val total = round((scoreP1 + scoreP2 + scoreP3) * 100.0) / 100.0

        val p2Summary = if (quiz.numPart2 > 0) {
            "${p2Parts.joinToString("; ")} = ${String.format(Locale.US, "%.2f", roundedP2)}"
        } else {
            "0/0 = 0.00"
        }

        return DetailedScoreResult(
            scorePart1 = roundedP1,
            scorePart2 = roundedP2,
            scorePart3 = roundedP3,
            totalScore = total,
            correctCountP1 = correctP1,
            correctCountP2 = correctP2,
            correctCountP3 = correctP3,
            part2SubCounts = p2SubCounts,
            part2SummaryText = p2Summary
        )
    }

    private fun normalizeNumber(input: String): String {
        return input.trim().replace(",", ".").replace(" ", "")
    }

    /**
     * So khớp đáp án Phần III:
     * - Khớp chuỗi tuyệt đối, HOẶC
     * - Cả 2 đều là số hợp lệ và bằng nhau về giá trị (VD: "5" = "5.0", "0.5" = "0.50", "10" = "10,0").
     * Bài làm có ký tự lỗi '?' (tô đúp) luôn bị tính sai.
     */
    private fun isPart3Match(studentAns: String, keyAns: String): Boolean {
        if (studentAns.isEmpty() || keyAns.isEmpty()) return false
        if (studentAns.contains('?')) return false
        if (studentAns == keyAns) return true
        val s = studentAns.toDoubleOrNull() ?: return false
        val k = keyAns.toDoubleOrNull() ?: return false
        return kotlin.math.abs(s - k) < 1e-6
    }

    /**
     * Chuẩn hóa chuỗi đáp án Phần III để hiển thị vòng tròn đúng vị trí:
     * "5.0" -> "5", "10.0" -> "10", "7.2999999999999998" -> "7,3", "0.50" -> "0,5".
     * Chuỗi không phải số được giữ nguyên.
     */
    fun canonicalPart3Key(raw: String): String {
        val t = raw.trim().replace(" ", "")
        if (t.isEmpty()) return t
        val v = t.replace(",", ".").toDoubleOrNull() ?: return t.replace(".", ",")
        return try {
            java.math.BigDecimal(v).setScale(6, java.math.RoundingMode.HALF_UP)
                .stripTrailingZeros()
                .toPlainString()
                .replace(".", ",")
        } catch (_: Exception) {
            t.replace(".", ",")
        }
    }

    /**
     * Vẽ kết quả chấm trực tiếp lên ảnh phiếu thi chuẩn (DrawPointOnLargeImage2025 của QM2025 v1.5.8):
     * - Vòng tròn Xanh lá (Green): Ô Mã đề, SBD và các câu học sinh tô ĐÚNG.
     * - Vòng tròn Đỏ (Red): Vị trí đáp án đúng khi học sinh tô SAI (hoặc bỏ trống ở Phần I).
     * - Vòng tròn Vàng (Yellow): Vị trí đáp án đúng khi học sinh bỏ trống ở Phần II/III hoặc tô đúp nhiều ô.
     * - 4 dòng chữ điểm số màu Đỏ ở góc trên bên trái: P1, P2, P3, Tong.
     */
    fun drawGradedOverlay(
        canvasMat: Mat,
        scanResult: SheetScanResult,
        quiz: Quiz,
        keyCode: KeyCode?,
        scoreDetail: DetailedScoreResult?
    ) {
        val isRgba = canvasMat.channels() == 4
        val colorGreen  = if (isRgba) Scalar(0.0, 255.0, 0.0, 255.0)   else Scalar(0.0, 255.0, 0.0)
        val colorRed    = if (isRgba) Scalar(255.0, 0.0, 0.0, 255.0)   else Scalar(0.0, 0.0, 255.0)
        val colorYellow = if (isRgba) Scalar(255.0, 255.0, 0.0, 255.0) else Scalar(0.0, 255.0, 255.0)

        val circleRadius = 10
        val circleThickness = 2

        // 1. Vẽ vòng tròn Xanh lá cho các ô Mã đề & SBD nhận diện được
        for (cp in scanResult.codeCircles) {
            Imgproc.circle(canvasMat, Point(cp.x, cp.y), circleRadius, colorGreen, circleThickness)
        }

        if (keyCode != null) {
            // 2. Vẽ vòng tròn kết quả Phần I (1..numPart1)
            for (q in 1..quiz.numPart1) {
                val keyAns = keyCode.part1Keys[q]?.trim()?.uppercase() ?: ""
                val stuAns = scanResult.part1Answers[q]?.trim()?.uppercase() ?: ""
                val pt = scanResult.part1BubbleCenters[q]?.get(keyAns)
                if (pt != null) {
                    val c = when {
                        stuAns == keyAns -> colorGreen
                        stuAns == "?" -> colorYellow
                        else -> colorRed
                    }
                    Imgproc.circle(canvasMat, pt, circleRadius, c, circleThickness)
                }
            }

            // 3. Vẽ vòng tròn kết quả Phần II (1..numPart2, ý a, b, c, d)
            for (q in 1..quiz.numPart2) {
                val stuSub = scanResult.part2Answers[q] ?: emptyMap()
                val keySub = keyCode.part2Keys[q] ?: emptyMap()
                val centerSub = scanResult.part2BubbleCenters[q] ?: emptyMap()

                for (sub in listOf("a", "b", "c", "d")) {
                    val keyVal = keySub[sub] ?: continue
                    val stuVal = stuSub[sub]
                    val pt = centerSub[sub]?.get(keyVal) ?: continue

                    val c = when {
                        stuVal == keyVal -> colorGreen
                        stuVal == null -> colorYellow
                        else -> colorRed
                    }
                    Imgproc.circle(canvasMat, pt, circleRadius, c, circleThickness)
                }
            }

            // 4. Vẽ vòng tròn kết quả Phần III (1..numPart3, 4 cột ký tự)
            for (q in 1..quiz.numPart3) {
                val rawKey = canonicalPart3Key(keyCode.part3Keys[q] ?: "")
                if (rawKey.isEmpty()) continue
                val stuCols = scanResult.part3ColAnswers[q] ?: emptyList()
                val colCenters = scanResult.part3BubbleCenters[q] ?: emptyList()

                for (col in 0 until minOf(4, rawKey.length)) {
                    val keyChar = rawKey[col]
                    val stuChar = stuCols.getOrNull(col) ?: ' '
                    val pt = colCenters.getOrNull(col)?.get(keyChar) ?: continue

                    val c = when {
                        stuChar == keyChar -> colorGreen
                        stuChar == ' ' || stuChar == '?' -> colorYellow
                        else -> colorRed
                    }
                    Imgproc.circle(canvasMat, pt, circleRadius, c, circleThickness)
                }
            }
        }

        // 5. Vẽ 4 dòng điểm số màu Đỏ ở góc trên bên trái đúng chuẩn DrawPointOnLargeImage2025
        val font = Imgproc.FONT_HERSHEY_DUPLEX
        if (scoreDetail != null) {
            val lineP1 = String.format(Locale.US, "P1: %d/%d = %.2f", scoreDetail.correctCountP1, quiz.numPart1, scoreDetail.scorePart1)
            val lineP2 = "P2: ${scoreDetail.part2SummaryText}"
            val lineP3 = String.format(Locale.US, "P3: %d/%d = %.2f", scoreDetail.correctCountP3, quiz.numPart3, scoreDetail.scorePart3)
            val lineTong = String.format(Locale.US, "Tong: %.2f", scoreDetail.totalScore)

            Imgproc.putText(canvasMat, lineP1, Point(20.0, 30.0), font, 1.2, colorRed, 2)
            Imgproc.putText(canvasMat, lineP2, Point(20.0, 80.0), font, 0.9, colorRed, 2)
            Imgproc.putText(canvasMat, lineP3, Point(20.0, 130.0), font, 1.2, colorRed, 2)
            Imgproc.putText(canvasMat, lineTong, Point(20.0, 180.0), font, 1.2, colorRed, 2)
        }
    }
}
