package com.chamthi.tn2025.core.template.modules

import com.chamthi.tn2025.core.template.AnchorPoint
import com.chamthi.tn2025.core.template.BlockRegion
import com.chamthi.tn2025.core.template.BubbleType
import com.chamthi.tn2025.core.template.Margins
import com.chamthi.tn2025.core.template.SheetTemplate

object BoGD2025CV1239TLModule {

    // Biên quang học chuẩn cho mẫu Bộ GD 2025 - CV1239-TL (Mã đề 4 số)
    // Đã hiệu chuẩn chính xác tuyệt đối trên 602 tâm ô tròn của phiếu gốc và tập bài thi thực tế
    // Margins(leftRatio, rightRatio, topRatio, bottomRatio)
    private val marginPart1 = Margins(0.201737, 0.057803, 0.096549, 0.021295)
    private val marginPart2 = Margins(0.194646, 0.067095, 0.358274, 0.043274)
    private val marginPart3 = Margins(0.211489, 0.105136, 0.094085, 0.013611)
    private val marginSbd   = Margins(0.001450, 0.006526, 0.002081, 0.002081)
    private val marginQuiz  = Margins(0.010417, 0.012917, 0.002842, 0.002121)

    fun createTemplate(): SheetTemplate {
        val anchorMap = mutableMapOf<Int, AnchorPoint>()

        // 1. 4 góc ngoài chuẩn (P1..P4)
        anchorMap[1] = AnchorPoint(1, 0.0, 0.0)
        anchorMap[2] = AnchorPoint(2, 1185.0, 0.0)
        anchorMap[3] = AnchorPoint(3, 1185.0, 1671.0)
        anchorMap[4] = AnchorPoint(4, 0.0, 1671.0)

        // 2. Khung Số báo danh (8 CỘT, 10 hàng: 0..9)
        anchorMap[5] = AnchorPoint(5, 829.0, 151.0)
        anchorMap[7] = AnchorPoint(7, 1026.0, 151.0)
        anchorMap[8] = AnchorPoint(8, 1026.0, 498.0)
        anchorMap[6] = AnchorPoint(6, 829.0, 498.0)

        // 3. Khung Mã đề thi (4 CỘT, 10 hàng: 0..9)
        anchorMap[50] = AnchorPoint(50, 1048.0, 151.0)
        anchorMap[51] = AnchorPoint(51, 1148.0, 151.0)
        anchorMap[52] = AnchorPoint(52, 1148.0, 498.0)
        anchorMap[53] = AnchorPoint(53, 1048.0, 498.0)

        // 4. Khung Phần I (4 cột, mỗi cột 10 câu: 1-10, 11-20, 21-30, 31-40)
        // Col 1 (1-10)
        anchorMap[60] = AnchorPoint(60, 32.0, 566.0)
        anchorMap[61] = AnchorPoint(61, 276.0, 566.0)
        anchorMap[62] = AnchorPoint(62, 276.0, 901.0)
        anchorMap[63] = AnchorPoint(63, 32.0, 901.0)
        // Col 2 (11-20)
        anchorMap[64] = AnchorPoint(64, 316.0, 566.0)
        anchorMap[65] = AnchorPoint(65, 561.0, 566.0)
        anchorMap[66] = AnchorPoint(66, 561.0, 901.0)
        anchorMap[67] = AnchorPoint(67, 316.0, 901.0)
        // Col 3 (21-30)
        anchorMap[68] = AnchorPoint(68, 601.0, 566.0)
        anchorMap[69] = AnchorPoint(69, 845.0, 566.0)
        anchorMap[70] = AnchorPoint(70, 845.0, 901.0)
        anchorMap[71] = AnchorPoint(71, 601.0, 901.0)
        // Col 4 (31-40)
        anchorMap[72] = AnchorPoint(72, 885.0, 566.0)
        anchorMap[73] = AnchorPoint(73, 1129.0, 566.0)
        anchorMap[74] = AnchorPoint(74, 1129.0, 901.0)
        anchorMap[75] = AnchorPoint(75, 885.0, 901.0)

        // 5. Khung Phần II (4 khối, mỗi khối 2 câu: 1-2, 3-4, 5-6, 7-8)
        // Block 1 (Câu 1-2)
        anchorMap[80] = AnchorPoint(80, 34.0, 943.0)
        anchorMap[81] = AnchorPoint(81, 279.0, 943.0)
        anchorMap[82] = AnchorPoint(82, 279.0, 1141.0)
        anchorMap[83] = AnchorPoint(83, 34.0, 1141.0)
        // Block 2 (Câu 3-4)
        anchorMap[84] = AnchorPoint(84, 316.0, 943.0)
        anchorMap[85] = AnchorPoint(85, 561.0, 943.0)
        anchorMap[86] = AnchorPoint(86, 561.0, 1141.0)
        anchorMap[87] = AnchorPoint(87, 316.0, 1141.0)
        // Block 3 (Câu 5-6)
        anchorMap[88] = AnchorPoint(88, 601.0, 943.0)
        anchorMap[89] = AnchorPoint(89, 845.0, 943.0)
        anchorMap[90] = AnchorPoint(90, 845.0, 1141.0)
        anchorMap[91] = AnchorPoint(91, 601.0, 1141.0)
        // Block 4 (Câu 7-8)
        anchorMap[92] = AnchorPoint(92, 885.0, 943.0)
        anchorMap[93] = AnchorPoint(93, 1129.0, 943.0)
        anchorMap[94] = AnchorPoint(94, 1129.0, 1141.0)
        anchorMap[95] = AnchorPoint(95, 885.0, 1141.0)

        // 6. Khung Phần III: Trả lời ngắn (6 khối, mỗi khối 1 câu: 1, 2, 3, 4, 5, 6)
        // Q1
        anchorMap[110] = AnchorPoint(110, 35.0, 1194.0)
        anchorMap[111] = AnchorPoint(111, 216.0, 1194.0)
        anchorMap[112] = AnchorPoint(112, 216.0, 1637.0)
        anchorMap[113] = AnchorPoint(113, 35.0, 1637.0)
        // Q2
        anchorMap[114] = AnchorPoint(114, 216.0, 1194.0)
        anchorMap[115] = AnchorPoint(115, 398.0, 1194.0)
        anchorMap[116] = AnchorPoint(116, 398.0, 1637.0)
        anchorMap[117] = AnchorPoint(117, 216.0, 1637.0)
        // Q3
        anchorMap[118] = AnchorPoint(118, 398.0, 1194.0)
        anchorMap[119] = AnchorPoint(119, 579.0, 1194.0)
        anchorMap[120] = AnchorPoint(120, 579.0, 1637.0)
        anchorMap[121] = AnchorPoint(121, 398.0, 1637.0)
        // Q4
        anchorMap[122] = AnchorPoint(122, 579.0, 1194.0)
        anchorMap[123] = AnchorPoint(123, 761.0, 1194.0)
        anchorMap[124] = AnchorPoint(124, 761.0, 1637.0)
        anchorMap[125] = AnchorPoint(125, 579.0, 1637.0)
        // Q5
        anchorMap[126] = AnchorPoint(126, 761.0, 1194.0)
        anchorMap[127] = AnchorPoint(127, 942.0, 1194.0)
        anchorMap[128] = AnchorPoint(128, 942.0, 1637.0)
        anchorMap[129] = AnchorPoint(129, 761.0, 1637.0)
        // Q6
        anchorMap[130] = AnchorPoint(130, 942.0, 1194.0)
        anchorMap[131] = AnchorPoint(131, 1124.0, 1194.0)
        anchorMap[132] = AnchorPoint(132, 1124.0, 1637.0)
        anchorMap[133] = AnchorPoint(133, 942.0, 1637.0)

        // Định nghĩa các khối quét
        val blockList = mutableListOf<BlockRegion>()

        // 1. Số báo danh (Chỉ quét khi scanStudentCode = true - 8 CỘT)
        blockList.add(
            BlockRegion(
                name = "SBD",
                bubbleType = BubbleType.STUDENT_ID,
                anchorIds = listOf(5, 7, 8, 6),
                margins = marginSbd,
                gridRows = 10,
                gridCols = 8,
                startQuestionIndex = 1,
                questionCount = 8,
                isEnabled = { cfg -> cfg.scanStudentCode }
            )
        )

        // 2. Mã đề thi (Luôn quét - 4 CỘT)
        blockList.add(
            BlockRegion(
                name = "MaDe",
                bubbleType = BubbleType.EXAM_CODE,
                anchorIds = listOf(50, 51, 52, 53),
                margins = marginQuiz,
                gridRows = 10,
                gridCols = 4,
                startQuestionIndex = 1,
                questionCount = 4,
                isEnabled = { true }
            )
        )

        // 3. Phần I (Tối đa 4 cột, mỗi cột 10 câu: 1-10, 11-20, 21-30, 31-40)
        blockList.add(
            BlockRegion(
                name = "P1_Col1",
                bubbleType = BubbleType.PART_1_CHOICE,
                anchorIds = listOf(60, 61, 62, 63),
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
                anchorIds = listOf(64, 65, 66, 67),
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
                anchorIds = listOf(68, 69, 70, 71),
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
                anchorIds = listOf(72, 73, 74, 75),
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
                anchorIds = listOf(80, 81, 82, 83),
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
                anchorIds = listOf(84, 85, 86, 87),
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
                anchorIds = listOf(88, 89, 90, 91),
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
                anchorIds = listOf(92, 93, 94, 95),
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
                anchorIds = listOf(110, 111, 112, 113),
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
                anchorIds = listOf(114, 115, 116, 117),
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
                anchorIds = listOf(118, 119, 120, 121),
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
                anchorIds = listOf(122, 123, 124, 125),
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
                anchorIds = listOf(126, 127, 128, 129),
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
                anchorIds = listOf(130, 131, 132, 133),
                margins = marginPart3,
                gridRows = 12,
                gridCols = 4,
                startQuestionIndex = 6,
                questionCount = 1,
                isEnabled = { cfg -> cfg.numPart3 >= 6 }
            )
        )

        return SheetTemplate(
            id = "BO_GD_2025_CV1239_TL_4SO",
            name = "Bo GD 2025 - CV1239-TL (Mã đề 4 số)",
            description = "Phiếu Bộ GD 2025 (40 Trắc nghiệm - 8 Đúng/Sai - 6 Trả lời ngắn - Mã đề 4 số)",
            refWidth = 1185.0,
            refHeight = 1671.0,
            marginOffsetPx = 30.0,
            anchors = anchorMap,
            blocks = blockList,
            numberedBubbles = true,
            anchorRefineMode = com.chamthi.tn2025.core.template.AnchorRefineMode.CORNER_ONLY,
            part3InnerCore = false,
            minAnchors = 0,
            examCodeWidthFromAnchor = false
        )
    }
}
