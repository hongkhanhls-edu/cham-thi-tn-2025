package com.chamthi.tn2025.core.template

data class AnchorPoint(
    val id: Int,
    val x: Double,
    val y: Double
)

enum class BubbleType {
    PART_1_CHOICE,     // Trắc nghiệm ABCD (Phần I)
    PART_2_TRUE_FALSE, // Đúng / Sai 4 ý a, b, c, d (Phần II)
    PART_3_NUMBER,     // Trả lời ngắn số -, 0..9 (Phần III)
    EXAM_CODE,         // Mã đề thi 3 chữ số
    STUDENT_ID         // Số báo danh 6 chữ số
}

data class Margins(
    val leftRatio: Double,
    val rightRatio: Double,
    val topRatio: Double,
    val bottomRatio: Double
)

data class ExamConfig(
    val numPart1: Int = 40,      // Số câu phần I (tối đa 40)
    val numPart2: Int = 8,       // Số câu phần II (tối đa 8 câu, mỗi câu a, b, c, d)
    val numPart3: Int = 6,       // Số câu phần III (tối đa 6 câu)
    val scanStudentCode: Boolean = true // Bật/Tắt quét SBD (Cho phép chấm phiếu Phách)
)

data class BlockRegion(
    val name: String,
    val bubbleType: BubbleType,
    val anchorIds: List<Int>,     // 4 điểm neo [TopLeft, TopRight, BottomRight, BottomLeft]
    val margins: Margins,
    val gridRows: Int,
    val gridCols: Int,
    val startQuestionIndex: Int = 1,
    val questionCount: Int = 1,
    val isEnabled: (config: ExamConfig) -> Boolean = { true }
)

enum class AnchorRefineMode {
    GRID_QM,
    CORNER_ONLY,
    GRID_15P
}

data class SheetTemplate(
    val id: String,
    val name: String,
    val description: String,
    val refWidth: Double = 1185.0,
    val refHeight: Double = 1671.0,
    val marginOffsetPx: Double = 30.0,
    val anchors: Map<Int, AnchorPoint>,
    val blocks: List<BlockRegion>,
    val numberedBubbles: Boolean = false,
    val anchorRefineMode: AnchorRefineMode = AnchorRefineMode.GRID_QM,
    val part3InnerCore: Boolean = false,
    val minAnchors: Int = 4,
    val examCodeWidthFromAnchor: Boolean = true
) {
    fun maxCapacity(): Triple<Int, Int, Int> {
        val maxP1 = blocks.filter { it.bubbleType == BubbleType.PART_1_CHOICE }.sumOf { it.questionCount }
        val maxP2 = blocks.filter { it.bubbleType == BubbleType.PART_2_TRUE_FALSE }.sumOf { it.questionCount }
        val maxP3 = blocks.filter { it.bubbleType == BubbleType.PART_3_NUMBER }.sumOf { it.questionCount }
        return Triple(maxP1, maxP2, maxP3)
    }
}
