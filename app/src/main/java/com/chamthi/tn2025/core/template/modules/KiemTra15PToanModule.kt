package com.chamthi.tn2025.core.template.modules

import com.chamthi.tn2025.core.template.AnchorPoint
import com.chamthi.tn2025.core.template.BlockRegion
import com.chamthi.tn2025.core.template.BubbleType
import com.chamthi.tn2025.core.template.Margins
import com.chamthi.tn2025.core.template.SheetTemplate

object KiemTra15PToanModule {

    private val marginQuiz  = Margins(0.113360, 0.255061, 0.042756, 0.045583)
    private val marginPart1 = Margins(0.097087, 0.229773, 0.034731, 0.038323)
    private val marginPart2 = Margins(0.107807, 0.505576, 0.179226, 0.397149)
    private val marginPart3 = Margins(0.107807, 0.118959, 0.034731, 0.038323)

    fun createTemplate(): SheetTemplate {
        val anchorMap = mutableMapOf<Int, AnchorPoint>()

        // 4 góc ngoài chuẩn (P1..P4)
        anchorMap[1] = AnchorPoint(1, 0.0, 0.0)
        anchorMap[2] = AnchorPoint(2, 1312.0, 0.0)
        anchorMap[3] = AnchorPoint(3, 1312.0, 633.0)
        anchorMap[4] = AnchorPoint(4, 0.0, 633.0)

        // Hàng trên Phần II y=30.0 (P5..P8)
        anchorMap[5] = AnchorPoint(5, 762.5, 30.0)
        anchorMap[6] = AnchorPoint(6, 897.0, 30.0)
        anchorMap[7] = AnchorPoint(7, 1031.5, 30.0)
        anchorMap[8] = AnchorPoint(8, 1166.0, 30.0)

        // Hàng giữa y=275.5 (Đỉnh Phần I & Phần III, đáy Phần II) & Mã đề đỉnh y=301.0
        anchorMap[9]  = AnchorPoint(9, 123.5, 301.0)
        anchorMap[10] = AnchorPoint(10, 339.0, 275.5)
        anchorMap[11] = AnchorPoint(11, 493.5, 275.5)
        anchorMap[12] = AnchorPoint(12, 628.0, 275.5)
        anchorMap[13] = AnchorPoint(13, 762.5, 275.5)
        anchorMap[14] = AnchorPoint(14, 897.0, 275.5)
        anchorMap[15] = AnchorPoint(15, 1031.5, 275.5)
        anchorMap[16] = AnchorPoint(16, 1166.0, 275.5)

        // Hàng đáy y=609.5 (Đáy Phần I & Phần III) & Mã đề đáy y=584.0
        anchorMap[17] = AnchorPoint(17, 126.0, 584.0)
        anchorMap[18] = AnchorPoint(18, 339.5, 609.5)
        anchorMap[19] = AnchorPoint(19, 493.5, 609.5)
        anchorMap[20] = AnchorPoint(20, 628.0, 609.5)
        anchorMap[21] = AnchorPoint(21, 762.5, 609.5)
        anchorMap[22] = AnchorPoint(22, 897.0, 609.5)
        anchorMap[23] = AnchorPoint(23, 1031.5, 609.5)
        anchorMap[24] = AnchorPoint(24, 1166.0, 609.5)

        // Điểm biên ảo cho Mã đề (P25, P26) và Phần II/III bên phải (P27, P28, P29)
        anchorMap[25] = AnchorPoint(25, 0.0, 301.0)
        anchorMap[26] = AnchorPoint(26, 0.0, 584.0)
        anchorMap[27] = AnchorPoint(27, 1300.5, 30.0)
        anchorMap[28] = AnchorPoint(28, 1300.5, 275.5)
        anchorMap[29] = AnchorPoint(29, 1300.5, 609.5)

        val blockList = mutableListOf<BlockRegion>()

        // 1. Khung Mã đề thi (3 chữ số)
        blockList.add(
            BlockRegion(
                name = "MaDe",
                bubbleType = BubbleType.EXAM_CODE,
                anchorIds = listOf(25, 9, 17, 26),
                margins = marginQuiz,
                gridRows = 10,
                gridCols = 3,
                startQuestionIndex = 1,
                questionCount = 3,
                isEnabled = { true }
            )
        )

        // 2. Phần I: 12 câu trắc nghiệm (1 cột x 12 câu)
        blockList.add(
            BlockRegion(
                name = "P1_Col1",
                bubbleType = BubbleType.PART_1_CHOICE,
                anchorIds = listOf(10, 11, 19, 18),
                margins = marginPart1,
                gridRows = 12,
                gridCols = 4,
                startQuestionIndex = 1,
                questionCount = 12,
                isEnabled = { cfg -> cfg.numPart1 >= 1 }
            )
        )

        // 3. Phần II: 4 câu Đúng/Sai (Mỗi khối 1 câu: 2 cột Đ-S x 4 hàng a-b-c-d)
        blockList.add(
            BlockRegion(
                name = "P2_Q1",
                bubbleType = BubbleType.PART_2_TRUE_FALSE,
                anchorIds = listOf(5, 6, 14, 13),
                margins = marginPart2,
                gridRows = 4,
                gridCols = 2,
                startQuestionIndex = 1,
                questionCount = 1,
                isEnabled = { cfg -> cfg.numPart2 >= 1 }
            )
        )
        blockList.add(
            BlockRegion(
                name = "P2_Q2",
                bubbleType = BubbleType.PART_2_TRUE_FALSE,
                anchorIds = listOf(6, 7, 15, 14),
                margins = marginPart2,
                gridRows = 4,
                gridCols = 2,
                startQuestionIndex = 2,
                questionCount = 1,
                isEnabled = { cfg -> cfg.numPart2 >= 2 }
            )
        )
        blockList.add(
            BlockRegion(
                name = "P2_Q3",
                bubbleType = BubbleType.PART_2_TRUE_FALSE,
                anchorIds = listOf(7, 8, 16, 15),
                margins = marginPart2,
                gridRows = 4,
                gridCols = 2,
                startQuestionIndex = 3,
                questionCount = 1,
                isEnabled = { cfg -> cfg.numPart2 >= 3 }
            )
        )
        blockList.add(
            BlockRegion(
                name = "P2_Q4",
                bubbleType = BubbleType.PART_2_TRUE_FALSE,
                anchorIds = listOf(8, 27, 28, 16),
                margins = marginPart2,
                gridRows = 4,
                gridCols = 2,
                startQuestionIndex = 4,
                questionCount = 1,
                isEnabled = { cfg -> cfg.numPart2 >= 4 }
            )
        )

        // 4. Phần III: 6 câu Trả lời ngắn (Mỗi khối 1 câu: 4 cột x 12 hàng)
        val p3Anchors = listOf(
            listOf(11, 12, 20, 19),
            listOf(12, 13, 21, 20),
            listOf(13, 14, 22, 21),
            listOf(14, 15, 23, 22),
            listOf(15, 16, 24, 23),
            listOf(16, 28, 29, 24)
        )
        for (i in 0 until 6) {
            val qNum = i + 1
            blockList.add(
                BlockRegion(
                    name = "P3_Q$qNum",
                    bubbleType = BubbleType.PART_3_NUMBER,
                    anchorIds = p3Anchors[i],
                    margins = marginPart3,
                    gridRows = 12,
                    gridCols = 4,
                    startQuestionIndex = qNum,
                    questionCount = 1,
                    isEnabled = { cfg -> cfg.numPart3 >= qNum }
                )
            )
        }

        return SheetTemplate(
            id = "KT_15P_TOAN",
            name = "Kiem tra 15 P - Toan",
            description = "Phiếu kiểm tra 15 phút Toán (12 Trắc nghiệm - 4 Đúng/Sai - 6 Trả lời ngắn - Mã đề 3 số)",
            refWidth = 1312.0,
            refHeight = 633.0,
            marginOffsetPx = 33.0,
            anchors = anchorMap,
            blocks = blockList,
            numberedBubbles = false,
            anchorRefineMode = com.chamthi.tn2025.core.template.AnchorRefineMode.GRID_15P,
            part3InnerCore = true,
            minAnchors = 12,
            examCodeWidthFromAnchor = false
        )
    }
}
