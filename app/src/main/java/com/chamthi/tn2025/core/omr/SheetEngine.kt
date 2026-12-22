package com.chamthi.tn2025.core.omr

import com.chamthi.tn2025.core.template.AnchorRefineMode
import com.chamthi.tn2025.core.template.BubbleType
import com.chamthi.tn2025.core.template.ExamConfig
import com.chamthi.tn2025.core.template.SheetTemplate
import org.opencv.core.Mat
import org.opencv.core.Point
import kotlin.math.min

data class SheetScanResult(
    val studentCode: String,
    val quizCode: String,
    val quizCodeColScores: List<DoubleArray> = emptyList(),
    val part1Answers: Map<Int, String>,
    val part2Answers: Map<Int, Map<String, Boolean?>>,
    val part3Answers: Map<Int, String>,
    val part3ColAnswers: Map<Int, List<Char>> = emptyMap(),
    val codeCircles: List<CirclePoint> = emptyList(),
    val part1BubbleCenters: Map<Int, Map<String, Point>> = emptyMap(),
    val part2BubbleCenters: Map<Int, Map<String, Map<Boolean, Point>>> = emptyMap(),
    val part3BubbleCenters: Map<Int, List<Map<Char, Point>>> = emptyMap(),
    val canonicalCanvas: Mat? = null,
    val detectedAnchorCount: Int = 0,
    val sharpnessScore: Double = 0.0
)

object SheetEngine {

    fun processSheet(
        imageMat: Mat,
        template: SheetTemplate,
        config: ExamConfig,
        onlyExamCode: Boolean = false
    ): SheetScanResult? {
        // Bước 1: Bắt 4 ô vuông góc ngoài & nắn phẳng Cấp 1 về kích thước chuẩn 972 x 1324
        val canonical = CornerDetector.detectAndWarp(imageMat, template) ?: return null
        var keepCanonical = false

        try {
            // Bước 2: Tinh chỉnh tọa độ các điểm neo cục bộ 1..31 trên toàn ảnh chuẩn
            val grayCanonical = Mat()
            var threshBlackFull: Mat? = null
            val refinedAnchorMap = mutableMapOf<Int, Point>()
            val theoreticalMap = mutableMapOf<Int, Point>()
            val detectedFlags = mutableMapOf<Int, Boolean>()

            val isCornerOnly = (template.anchorRefineMode == AnchorRefineMode.CORNER_ONLY)
            val is15P = (template.anchorRefineMode == AnchorRefineMode.GRID_15P)

            var sharpnessScore = 0.0
            try {
                when (canonical.channels()) {
                    4 -> org.opencv.imgproc.Imgproc.cvtColor(canonical, grayCanonical, org.opencv.imgproc.Imgproc.COLOR_RGBA2GRAY)
                    3 -> org.opencv.imgproc.Imgproc.cvtColor(canonical, grayCanonical, org.opencv.imgproc.Imgproc.COLOR_BGR2GRAY)
                    else -> canonical.copyTo(grayCanonical)
                }
                threshBlackFull = BubbleGraders.createThreshBlack(grayCanonical)

                for ((id, anchor) in template.anchors) {
                    val theo = LocalAnchorFinder.convertToPixel(
                        anchor,
                        canonical.cols(),
                        canonical.rows(),
                        template.refWidth,
                        template.refHeight,
                        template.marginOffsetPx
                    )
                    theoreticalMap[id] = theo

                    if (isCornerOnly) {
                        // Với mẫu phiếu Bộ GD / Hòa Bình: 4 góc ngoài (1..4) là điểm neo chuẩn, các khối bên trong là tọa độ hình học chuẩn
                        refinedAnchorMap[id] = theo
                        detectedFlags[id] = (id in 1..4)
                        continue
                    }

                    if (is15P && id >= 25) {
                        // Các điểm biên ảo 25..29 của phiếu 15P
                        refinedAnchorMap[id] = theo
                        detectedFlags[id] = true
                        continue
                    }

                    if (id >= 100) continue
                    val res = LocalAnchorFinder.findRefinedCenterWithStatus(
                        threshBlackFull,
                        grayCanonical,
                        anchor,
                        template.refWidth,
                        template.refHeight,
                        template.marginOffsetPx
                    )
                    refinedAnchorMap[id] = res.point
                    detectedFlags[id] = res.isDetected
                }

                // Đo độ sắc nét (Laplacian StdDev) trên tờ phiếu chuẩn để ưu tiên chọn frame rõ nét nhất khi lấy nét tự động
                sharpnessScore = measureSharpness(grayCanonical)
            } finally {
                threshBlackFull?.release()
                grayCanonical.release()
            }

            val detectedAnchorCount = when (template.anchorRefineMode) {
                AnchorRefineMode.CORNER_ONLY -> 20
                // Phiếu 15P: đếm số điểm neo cục bộ THỰC SỰ bắt được (5..24) để loại khung hình bắt nhầm góc
                AnchorRefineMode.GRID_15P -> detectedFlags.count { (id, ok) -> id in 5..24 && ok }
                AnchorRefineMode.GRID_QM -> detectedFlags.count { (id, ok) -> id !in 1..4 && ok }
            }

        if (is15P) {
            // Nội suy bù các điểm neo bị khuất/mờ trên cùng 1 hàng ngang của phiếu 15P
            val rows15P = listOf(
                listOf(5, 6, 7, 8),
                listOf(10, 11, 12, 13, 14, 15, 16),
                listOf(18, 19, 20, 21, 22, 23, 24)
            )
            for (rowIds in rows15P) {
                val foundInRow = rowIds.filter { detectedFlags[it] == true }
                if (foundInRow.isEmpty()) continue
                for (id in rowIds) {
                    if (detectedFlags[id] == true) continue
                    val theo = theoreticalMap[id] ?: continue
                    val nearestId = foundInRow.minByOrNull { kotlin.math.abs((theoreticalMap[it]?.x ?: 0.0) - theo.x) } ?: continue
                    val nearestTheo = theoreticalMap[nearestId] ?: continue
                    val nearestRefined = refinedAnchorMap[nearestId] ?: continue
                    refinedAnchorMap[id] = Point(theo.x + (nearestRefined.x - nearestTheo.x), theo.y + (nearestRefined.y - nearestTheo.y))
                }
            }
        }

        if (!isCornerOnly && !is15P) {
            // Nội suy bù các điểm neo bị khuất/mờ trên cùng 1 hàng ngang để giữ lưới câu hỏi thẳng hàng tuyệt đối (chỉ dành cho mẫu chuẩn QM2025)
            val horizontalRows = listOf(
                listOf(9, 10, 11, 12),
                listOf(13, 14, 15, 16, 17),
                listOf(18, 28, 19, 29, 20, 30, 21, 31, 22),
                listOf(4, 23, 24, 25, 26, 27, 3)
            )
            for (rowIds in horizontalRows) {
                val foundInRow = rowIds.filter { detectedFlags[it] == true && it !in 1..4 }
                if (foundInRow.isNotEmpty()) {
                    for (id in rowIds) {
                        if (detectedFlags[id] != true && id !in 1..4) {
                            val theo = theoreticalMap[id] ?: continue
                            val nearestId = foundInRow.minByOrNull { kotlin.math.abs((theoreticalMap[it]?.x ?: 0.0) - theo.x) } ?: continue
                            val nearestTheo = theoreticalMap[nearestId] ?: continue
                            val nearestRefined = refinedAnchorMap[nearestId] ?: continue
                            val dx = nearestRefined.x - nearestTheo.x
                            val dy = nearestRefined.y - nearestTheo.y
                            refinedAnchorMap[id] = Point(theo.x + dx, theo.y + dy)
                        }
                    }
                }
            }

            // Nếu P5, P6 (khung SBD) bị tắt trên phiếu Rọc Phách nhưng P7, P8 tìm thấy, đồng bộ độ lệch dọc từ P7, P8
            for ((pairId, refId) in listOf(5 to 7, 6 to 8)) {
                if (detectedFlags[pairId] != true && detectedFlags[refId] == true) {
                    val theo = theoreticalMap[pairId]
                    val refTheo = theoreticalMap[refId]
                    val refActual = refinedAnchorMap[refId]
                    if (theo != null && refTheo != null && refActual != null) {
                        refinedAnchorMap[pairId] = Point(theo.x + (refActual.x - refTheo.x), theo.y + (refActual.y - refTheo.y))
                    }
                }
            }

            // Nội suy điểm neo đỉnh Cột 3 (100) và Cột 4 (101) của Phần I theo đúng công thức SeparateSubImage2025
            val p6 = refinedAnchorMap[6]
            val p12 = refinedAnchorMap[12]
            val p16 = refinedAnchorMap[16]
            if (p6 != null && p16 != null && p12 != null) {
                refinedAnchorMap[100] = Point(
                    p6.x + (p16.x - p6.x) * 1.106277,
                    p6.y + (p16.y - p6.y) * 0.072095
                )
                refinedAnchorMap[101] = Point(
                    p6.x + (p12.x - p6.x) * 0.087647,
                    p6.y + (p16.y - p6.y) * 0.072095
                )
            }
        }

        var studentCode = ""
        var quizCode = ""
        var quizCodeColScores: List<DoubleArray> = emptyList()
        val part1Results = mutableMapOf<Int, String>()
        val part2Results = mutableMapOf<Int, Map<String, Boolean?>>()
        val part3Results = mutableMapOf<Int, String>()
        val part3ColResults = mutableMapOf<Int, List<Char>>()

        val codeCircles = mutableListOf<CirclePoint>()
        val p1Centers = mutableMapOf<Int, Map<String, Point>>()
        val p2Centers = mutableMapOf<Int, Map<String, Map<Boolean, Point>>>()
        val p3Centers = mutableMapOf<Int, List<Map<Char, Point>>>()

        // Bước 3: Lặp qua từng khối câu hỏi được kích hoạt
        val activeBlocks = template.blocks.filter { block ->
            if (onlyExamCode) block.bubbleType == BubbleType.EXAM_CODE else block.isEnabled(config)
        }

        for (block in activeBlocks) {
            val rawTL = refinedAnchorMap[block.anchorIds[0]] ?: continue
            val rawTR = refinedAnchorMap[block.anchorIds[1]] ?: continue
            val rawBR = refinedAnchorMap[block.anchorIds[2]] ?: continue
            val rawBL = refinedAnchorMap[block.anchorIds[3]] ?: continue

            val pTL: Point
            val pTR: Point
            val pBR: Point
            val pBL: Point
            if (template.examCodeWidthFromAnchor && block.bubbleType == BubbleType.EXAM_CODE && block.gridCols == 3 && block.anchorIds == listOf(7, 2, 12, 8)) {
                val wMaDe = if (detectedFlags[12] == true) {
                    (rawBR.x - rawBL.x).coerceIn(86.0, 106.0)
                } else {
                    95.0
                }
                pTL = Point(rawTL.x, rawTL.y)
                pTR = Point(rawTL.x + wMaDe, rawTL.y)
                pBR = Point(rawBL.x + wMaDe, rawBL.y)
                pBL = Point(rawBL.x, rawBL.y)
            } else {
                pTL = rawTL
                pTR = rawTR
                pBR = rawBR
                pBL = rawBL
            }

            // Nắn phẳng Cấp 2 cho từng khối con kèm ma trận nghịch đảo để chiếu ngược tâm ô tô
            val warpRes = SubBlockWarper.warpSubRegionWithTransform(canonical, pTL, pTR, pBR, pBL)
                ?: return null
            val subMat = warpRes.warpedMat
            val invTransform = warpRes.invTransform

            try {
                when (block.bubbleType) {
                    BubbleType.STUDENT_ID -> {
                        val res = if (template.numberedBubbles) {
                            BubbleGraders.gradeNumberedCode(subMat, block.margins, block.gridCols, isStudentCode = true)
                        } else {
                            BubbleGraders.gradeCode(subMat, block.margins, block.gridCols, isStudentCode = true)
                        }
                        studentCode = res.code
                        for (cp in res.greenCirclesInSub) {
                            val origPt = BubbleGraders.transformPointToLargeImage(Point(cp.x, cp.y), invTransform)
                            codeCircles.add(CirclePoint(origPt.x, origPt.y, cp.color))
                        }
                    }
                    BubbleType.EXAM_CODE -> {
                        val res = if (template.numberedBubbles) {
                            BubbleGraders.gradeNumberedCode(subMat, block.margins, block.gridCols, isStudentCode = false)
                        } else {
                            BubbleGraders.gradeCode(subMat, block.margins, block.gridCols, isStudentCode = false)
                        }
                        quizCode = res.code
                        quizCodeColScores = res.colRatios
                        for (cp in res.greenCirclesInSub) {
                            val origPt = BubbleGraders.transformPointToLargeImage(Point(cp.x, cp.y), invTransform)
                            codeCircles.add(CirclePoint(origPt.x, origPt.y, cp.color))
                        }
                    }
                    BubbleType.PART_1_CHOICE -> {
                        val countInBlock = min(block.questionCount, (config.numPart1 - block.startQuestionIndex + 1).coerceAtLeast(0))
                        if (countInBlock > 0) {
                            val res = BubbleGraders.gradePart1(subMat, block.margins, block.gridRows, countInBlock, block.startQuestionIndex)
                            part1Results.putAll(res.answers)
                            for ((qNum, labelMap) in res.bubbleCentersInSub) {
                                p1Centers[qNum] = labelMap.mapValues { (_, pt) ->
                                    BubbleGraders.transformPointToLargeImage(pt, invTransform)
                                }
                            }
                        }
                    }
                    BubbleType.PART_2_TRUE_FALSE -> {
                        val res = if (block.questionCount == 1) {
                            BubbleGraders.gradePart2Single(subMat, block.margins, block.startQuestionIndex)
                        } else {
                            BubbleGraders.gradePart2(subMat, block.margins, block.startQuestionIndex)
                        }
                        for ((qNum, ansMap) in res.answers) {
                            if (qNum <= config.numPart2) {
                                part2Results[qNum] = ansMap
                            }
                        }
                        for ((qNum, subMap) in res.bubbleCentersInSub) {
                            if (qNum <= config.numPart2) {
                                p2Centers[qNum] = subMap.mapValues { (_, boolMap) ->
                                    boolMap.mapValues { (_, pt) ->
                                        BubbleGraders.transformPointToLargeImage(pt, invTransform)
                                    }
                                }
                            }
                        }
                    }
                    BubbleType.PART_3_NUMBER -> {
                        if (block.startQuestionIndex <= config.numPart3) {
                            val res = if (template.part3InnerCore) {
                                BubbleGraders.gradePart3InnerCore(subMat, block.margins, block.startQuestionIndex)
                            } else {
                                BubbleGraders.gradePart3(subMat, block.margins, block.startQuestionIndex)
                            }
                            part3Results[res.qNum] = res.answerText
                            part3ColResults[res.qNum] = res.colChars
                            p3Centers[res.qNum] = res.bubbleCentersInSub.map { charMap ->
                                charMap.mapValues { (_, pt) ->
                                    BubbleGraders.transformPointToLargeImage(pt, invTransform)
                                }
                            }
                        }
                    }
                }
            } finally {
                subMat.release()
                invTransform.release()
            }
        }

        keepCanonical = true
        return SheetScanResult(
            studentCode = studentCode,
            quizCode = quizCode,
            quizCodeColScores = quizCodeColScores,
            part1Answers = part1Results,
            part2Answers = part2Results,
            part3Answers = part3Results,
            part3ColAnswers = part3ColResults,
            codeCircles = codeCircles,
            part1BubbleCenters = p1Centers,
            part2BubbleCenters = p2Centers,
            part3BubbleCenters = p3Centers,
            canonicalCanvas = canonical,
            detectedAnchorCount = detectedAnchorCount,
            sharpnessScore = sharpnessScore
        )
        } finally {
            if (!keepCanonical) {
                canonical.release()
            }
        }
    }

    private fun measureSharpness(grayMat: Mat): Double {
        var lap: Mat? = null
        var meanMat: org.opencv.core.MatOfDouble? = null
        var stdMat: org.opencv.core.MatOfDouble? = null
        return try {
            lap = Mat()
            org.opencv.imgproc.Imgproc.Laplacian(grayMat, lap, org.opencv.core.CvType.CV_16S)
            meanMat = org.opencv.core.MatOfDouble()
            stdMat = org.opencv.core.MatOfDouble()
            org.opencv.core.Core.meanStdDev(lap, meanMat, stdMat)
            stdMat.get(0, 0)?.firstOrNull() ?: 0.0
        } catch (_: Throwable) {
            0.0
        } finally {
            lap?.release()
            meanMat?.release()
            stdMat?.release()
        }
    }
}
