package com.chamthi.tn2025.core.template.modules

import com.chamthi.tn2025.core.template.AnchorPoint
import com.chamthi.tn2025.core.template.BlockRegion
import com.chamthi.tn2025.core.template.BubbleType
import com.chamthi.tn2025.core.template.Margins
import com.chamthi.tn2025.core.template.SheetTemplate

object QM2025A4PhachStt30Module {

    private val marginPart1 = Margins(0.185497, 0.089376, 0.168354, 0.100000)
    private val marginPart2 = Margins(0.185497, 0.089376, 0.413406, 0.120409)
    private val marginQuiz  = Margins(0.174797, 0.252033, 0.063716, 0.063716)

    fun createTemplate(): SheetTemplate {
        val anchorMap = mutableMapOf<Int, AnchorPoint>()

        // 4 góc ngoài chuẩn (P1..P4)
        anchorMap[1] = AnchorPoint(1, 0.0, 0.0)
        anchorMap[2] = AnchorPoint(2, 1185.0, 0.0)
        anchorMap[3] = AnchorPoint(3, 1185.0, 1671.0)
        anchorMap[4] = AnchorPoint(4, 0.0, 1671.0)

        // Khung Phách / Mã đề (P5..P8)
        anchorMap[5] = AnchorPoint(5, 860.3, 107.4)
        anchorMap[6] = AnchorPoint(6, 860.3, 491.9)
        anchorMap[7] = AnchorPoint(7, 1061.1, 107.4)
        anchorMap[8] = AnchorPoint(8, 1061.1, 491.9)

        // Hàng trên Phần I y=522.6 (P9..P12)
        anchorMap[9]  = AnchorPoint(9, 0.0, 522.6)
        anchorMap[10] = AnchorPoint(10, 296.3, 522.6)
        anchorMap[11] = AnchorPoint(11, 592.5, 522.6)
        anchorMap[100] = AnchorPoint(100, 888.8, 522.6) // Điểm neo P11_5 cho cột 3 trên phiếu Phách
        anchorMap[12] = AnchorPoint(12, 1185.0, 522.6)

        // Hàng đáy Phần I / đỉnh Phần II y=917.6 (P13..P17)
        anchorMap[13] = AnchorPoint(13, 0.0, 917.6)
        anchorMap[14] = AnchorPoint(14, 296.3, 917.6)
        anchorMap[15] = AnchorPoint(15, 592.5, 917.6)
        anchorMap[16] = AnchorPoint(16, 888.8, 917.6)
        anchorMap[17] = AnchorPoint(17, 1185.0, 917.6)

        // Hàng đáy Phần II y=1166.8 (P18..P22)
        anchorMap[18] = AnchorPoint(18, 0.0, 1166.8)
        anchorMap[19] = AnchorPoint(19, 296.3, 1166.8)
        anchorMap[20] = AnchorPoint(20, 592.5, 1166.8)
        anchorMap[21] = AnchorPoint(21, 888.8, 1166.8)
        anchorMap[22] = AnchorPoint(22, 1185.0, 1166.8)

        val blockList = mutableListOf<BlockRegion>()

        // 1. Mã đề thi (Mã đề 3 số chuẩn QM 2025)
        blockList.add(
            BlockRegion(
                name = "MaDe",
                bubbleType = BubbleType.EXAM_CODE,
                anchorIds = listOf(7, 2, 12, 8),
                margins = marginQuiz,
                gridRows = 10,
                gridCols = 3,
                startQuestionIndex = 1,
                questionCount = 3,
                isEnabled = { true }
            )
        )

        // 2. Phần I: 30 câu trắc nghiệm (3 cột x 10 câu: 1-10, 11-20, 21-30)
        blockList.add(
            BlockRegion(
                name = "P1_Col1",
                bubbleType = BubbleType.PART_1_CHOICE,
                anchorIds = listOf(9, 10, 14, 13),
                margins = marginPart1,
                gridRows = 10,
                gridCols = 4,
                startQuestionIndex = 1,
                questionCount = 10,
                isEnabled = { cfg -> cfg.numPart1 >= 1 }
            )
        )
        blockList.add(
            BlockRegion(
                name = "P1_Col2",
                bubbleType = BubbleType.PART_1_CHOICE,
                anchorIds = listOf(10, 11, 15, 14),
                margins = marginPart1,
                gridRows = 10,
                gridCols = 4,
                startQuestionIndex = 11,
                questionCount = 10,
                isEnabled = { cfg -> cfg.numPart1 >= 11 }
            )
        )
        blockList.add(
            BlockRegion(
                name = "P1_Col3",
                bubbleType = BubbleType.PART_1_CHOICE,
                anchorIds = listOf(11, 100, 16, 15),
                margins = marginPart1,
                gridRows = 10,
                gridCols = 4,
                startQuestionIndex = 21,
                questionCount = 10,
                isEnabled = { cfg -> cfg.numPart1 >= 21 }
            )
        )

        // 3. Phần II: 4 câu Đúng / Sai (2 khối x 2 câu: 1-2, 3-4)
        blockList.add(
            BlockRegion(
                name = "P2_Block1",
                bubbleType = BubbleType.PART_2_TRUE_FALSE,
                anchorIds = listOf(13, 14, 19, 18),
                margins = marginPart2,
                gridRows = 4,
                gridCols = 4,
                startQuestionIndex = 1,
                questionCount = 2,
                isEnabled = { cfg -> cfg.numPart2 >= 1 }
            )
        )
        blockList.add(
            BlockRegion(
                name = "P2_Block2",
                bubbleType = BubbleType.PART_2_TRUE_FALSE,
                anchorIds = listOf(14, 15, 20, 19),
                margins = marginPart2,
                gridRows = 4,
                gridCols = 4,
                startQuestionIndex = 3,
                questionCount = 2,
                isEnabled = { cfg -> cfg.numPart2 >= 3 }
            )
        )

        return SheetTemplate(
            id = "QM_2025_A4_PHACH_STT_30_04_00",
            name = "30 04 00 _ QM 2025 - A4 - Phach - STT",
            description = "Phiếu Phách - STT (30 Trắc nghiệm - 4 Đúng/Sai - 0 Trả lời ngắn - Mã đề 3 số)",
            refWidth = 1185.0,
            refHeight = 1671.0,
            marginOffsetPx = 30.0,
            anchors = anchorMap,
            blocks = blockList
        )
    }
}
