package com.chamthi.tn2025.core.template.modules

import com.chamthi.tn2025.core.template.AnchorPoint
import com.chamthi.tn2025.core.template.BlockRegion
import com.chamthi.tn2025.core.template.BubbleType
import com.chamthi.tn2025.core.template.Margins
import com.chamthi.tn2025.core.template.SheetTemplate

object QM2025A4DsTlNgModule {

    // Biên chuẩn quang học QM2025: Margins(leftRatio, rightRatio, topRatio, bottomRatio)
    private val marginPart1 = Margins(0.185497, 0.089376, 0.168354, 0.100000)
    private val marginPart2 = Margins(0.185497, 0.089376, 0.413406, 0.120409)
    private val marginPart3 = Margins(0.280506, 0.134177, 0.229325, 0.082540)
    private val marginSbd   = Margins(0.116915, 0.171642, 0.063716, 0.063716)
    private val marginQuiz  = Margins(0.174797, 0.252033, 0.063716, 0.063716)

    fun createTemplate(): SheetTemplate {
        val anchorMap = mutableMapOf<Int, AnchorPoint>()

        // 4 góc ngoài chuẩn (P1..P4)
        anchorMap[1] = AnchorPoint(1, 0.0, 0.0)
        anchorMap[2] = AnchorPoint(2, 1185.0, 0.0)
        anchorMap[3] = AnchorPoint(3, 1185.0, 1671.0)
        anchorMap[4] = AnchorPoint(4, 0.0, 1671.0)

        // Khung SBD & Mã đề (P5..P8)
        anchorMap[5] = AnchorPoint(5, 860.3, 107.4)
        anchorMap[6] = AnchorPoint(6, 860.3, 491.9)
        anchorMap[7] = AnchorPoint(7, 1061.1, 107.4)
        anchorMap[8] = AnchorPoint(8, 1061.1, 491.9)

        // Hàng trên Phần I y=522.6 (P9..P12)
        anchorMap[9]  = AnchorPoint(9, 0.0, 522.6)
        anchorMap[10] = AnchorPoint(10, 296.3, 522.6)
        anchorMap[11] = AnchorPoint(11, 592.5, 522.6)
        anchorMap[100] = AnchorPoint(100, 888.8, 522.6)
        anchorMap[101] = AnchorPoint(101, 888.8, 522.6)
        anchorMap[12] = AnchorPoint(12, 1185.0, 522.6)

        // Hàng đáy Phần I / đỉnh Phần II y=917.6 (P13..P17)
        anchorMap[13] = AnchorPoint(13, 0.0, 917.6)
        anchorMap[14] = AnchorPoint(14, 296.3, 917.6)
        anchorMap[15] = AnchorPoint(15, 592.5, 917.6)
        anchorMap[16] = AnchorPoint(16, 888.8, 917.6)
        anchorMap[17] = AnchorPoint(17, 1185.0, 917.6)

        // Hàng đáy Phần II / đỉnh Phần III y=1166.8 (P18..P22)
        anchorMap[18] = AnchorPoint(18, 0.0, 1166.8)
        anchorMap[19] = AnchorPoint(19, 296.3, 1166.8)
        anchorMap[20] = AnchorPoint(20, 592.5, 1166.8)
        anchorMap[21] = AnchorPoint(21, 888.8, 1166.8)
        anchorMap[22] = AnchorPoint(22, 1185.0, 1166.8)

        // Các mốc đỉnh Phần III x=197.5, 395.5, 790.5, 987.5
        anchorMap[28] = AnchorPoint(28, 197.5, 1166.8)
        anchorMap[29] = AnchorPoint(29, 395.5, 1166.8)
        anchorMap[30] = AnchorPoint(30, 790.5, 1166.8)
        anchorMap[31] = AnchorPoint(31, 987.5, 1166.8)

        // Hàng đáy Phần III y=1671.0 (P23..P27)
        anchorMap[23] = AnchorPoint(23, 197.5, 1671.0)
        anchorMap[24] = AnchorPoint(24, 395.0, 1671.0)
        anchorMap[25] = AnchorPoint(25, 592.5, 1671.0)
        anchorMap[26] = AnchorPoint(26, 790.0, 1671.0)
        anchorMap[27] = AnchorPoint(27, 987.5, 1671.0)

        // Định nghĩa các khối quét
        val blockList = mutableListOf<BlockRegion>()

        // 1. Số báo danh (Chỉ quét khi scanStudentCode = true)
        blockList.add(
            BlockRegion(
                name = "SBD",
                bubbleType = BubbleType.STUDENT_ID,
                anchorIds = listOf(5, 7, 8, 6),
                margins = marginSbd,
                gridRows = 10,
                gridCols = 6,
                startQuestionIndex = 1,
                questionCount = 6,
                isEnabled = { cfg -> cfg.scanStudentCode }
            )
        )

        // 2. Mã đề thi (Luôn quét)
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

        // 3. Phần I (Tối đa 4 cột, mỗi cột 10 câu: 1-10, 11-20, 21-30, 31-40)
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
        blockList.add(
            BlockRegion(
                name = "P1_Col4",
                bubbleType = BubbleType.PART_1_CHOICE,
                anchorIds = listOf(101, 12, 17, 16),
                margins = marginPart1,
                gridRows = 10,
                gridCols = 4,
                startQuestionIndex = 31,
                questionCount = 10,
                isEnabled = { cfg -> cfg.numPart1 >= 31 }
            )
        )

        // 4. Phần II: Đúng/Sai (Tối đa 4 khối, mỗi khối 2 câu: 1-2, 3-4, 5-6, 7-8)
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
        blockList.add(
            BlockRegion(
                name = "P2_Block3",
                bubbleType = BubbleType.PART_2_TRUE_FALSE,
                anchorIds = listOf(15, 16, 21, 20),
                margins = marginPart2,
                gridRows = 4,
                gridCols = 4,
                startQuestionIndex = 5,
                questionCount = 2,
                isEnabled = { cfg -> cfg.numPart2 >= 5 }
            )
        )
        blockList.add(
            BlockRegion(
                name = "P2_Block4",
                bubbleType = BubbleType.PART_2_TRUE_FALSE,
                anchorIds = listOf(16, 17, 22, 21),
                margins = marginPart2,
                gridRows = 4,
                gridCols = 4,
                startQuestionIndex = 7,
                questionCount = 2,
                isEnabled = { cfg -> cfg.numPart2 >= 7 }
            )
        )

        // 5. Phần III: Trả lời ngắn (Tối đa 6 khối, mỗi khối 1 câu: 1, 2, 3, 4, 5, 6)
        blockList.add(
            BlockRegion(
                name = "P3_Q1",
                bubbleType = BubbleType.PART_3_NUMBER,
                anchorIds = listOf(18, 28, 23, 4),
                margins = marginPart3,
                gridRows = 12,
                gridCols = 4,
                startQuestionIndex = 1,
                questionCount = 1,
                isEnabled = { cfg -> cfg.numPart3 >= 1 }
            )
        )
        blockList.add(
            BlockRegion(
                name = "P3_Q2",
                bubbleType = BubbleType.PART_3_NUMBER,
                anchorIds = listOf(28, 29, 24, 23),
                margins = marginPart3,
                gridRows = 12,
                gridCols = 4,
                startQuestionIndex = 2,
                questionCount = 1,
                isEnabled = { cfg -> cfg.numPart3 >= 2 }
            )
        )
        blockList.add(
            BlockRegion(
                name = "P3_Q3",
                bubbleType = BubbleType.PART_3_NUMBER,
                anchorIds = listOf(29, 20, 25, 24),
                margins = marginPart3,
                gridRows = 12,
                gridCols = 4,
                startQuestionIndex = 3,
                questionCount = 1,
                isEnabled = { cfg -> cfg.numPart3 >= 3 }
            )
        )
        blockList.add(
            BlockRegion(
                name = "P3_Q4",
                bubbleType = BubbleType.PART_3_NUMBER,
                anchorIds = listOf(20, 30, 26, 25),
                margins = marginPart3,
                gridRows = 12,
                gridCols = 4,
                startQuestionIndex = 4,
                questionCount = 1,
                isEnabled = { cfg -> cfg.numPart3 >= 4 }
            )
        )
        blockList.add(
            BlockRegion(
                name = "P3_Q5",
                bubbleType = BubbleType.PART_3_NUMBER,
                anchorIds = listOf(30, 31, 27, 26),
                margins = marginPart3,
                gridRows = 12,
                gridCols = 4,
                startQuestionIndex = 5,
                questionCount = 1,
                isEnabled = { cfg -> cfg.numPart3 >= 5 }
            )
        )
        blockList.add(
            BlockRegion(
                name = "P3_Q6",
                bubbleType = BubbleType.PART_3_NUMBER,
                anchorIds = listOf(31, 22, 3, 27),
                margins = marginPart3,
                gridRows = 12,
                gridCols = 4,
                startQuestionIndex = 6,
                questionCount = 1,
                isEnabled = { cfg -> cfg.numPart3 >= 6 }
            )
        )

        return SheetTemplate(
            id = "QM_2025_A4_DS_TL_NG",
            name = "QM 2025 - A4  DS - TL ng (Mã đề 3 số)",
            description = "Phiếu Chuẩn 2025 (40 Trắc nghiệm - 8 Đúng/Sai - 6 Trả lời ngắn - Mã đề 3 số)",
            refWidth = 1185.0,
            refHeight = 1671.0,
            marginOffsetPx = 30.0,
            anchors = anchorMap,
            blocks = blockList
        )
    }
}
