package com.chamthi.tn2025.ui

import android.content.Intent
import android.os.Bundle
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.chamthi.tn2025.R
import com.chamthi.tn2025.core.template.TemplateHelper
import com.chamthi.tn2025.core.template.TemplateRegistry
import com.chamthi.tn2025.data.db.Quiz
import com.chamthi.tn2025.data.db.QuizDatabaseHelper
import com.chamthi.tn2025.data.excel.ExcelExporter
import com.google.android.material.card.MaterialCardView
import java.io.File
import java.io.FileOutputStream

class QuizDetailActivity : AppCompatActivity() {

    private lateinit var dbHelper: QuizDatabaseHelper
    private var quizId: String = ""
    private var currentQuiz: Quiz? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_quiz_detail)

        dbHelper = QuizDatabaseHelper(this)
        quizId = intent.getStringExtra("EXTRA_QUIZ_ID") ?: ""

        val cardAnswerKeys = findViewById<MaterialCardView>(R.id.cardAnswerKeys)
        val cardStartScan = findViewById<MaterialCardView>(R.id.cardStartScan)
        val cardGradedList = findViewById<MaterialCardView>(R.id.cardGradedList)
        val cardExportExcel = findViewById<MaterialCardView>(R.id.cardExportExcel)
        val btnEditConfig = findViewById<android.widget.Button>(R.id.btnEditQuizConfig)
        val btnDuplicateConfig = findViewById<android.widget.Button>(R.id.btnDuplicateQuizConfig)
        val btnViewTemplate = findViewById<android.widget.Button>(R.id.btnViewTemplateFromDetail)

        btnViewTemplate.setOnClickListener {
            val quiz = currentQuiz ?: return@setOnClickListener
            val template = TemplateRegistry.getTemplate(quiz.templateId.ifEmpty { "QM_2025_A4" })
            TemplateHelper.showTemplatePreviewDialog(this, template.id, template.name)
        }

        btnEditConfig.setOnClickListener {
            val intent = Intent(this, NewQuizActivity::class.java)
            intent.putExtra("EXTRA_EDIT_QUIZ_ID", quizId)
            startActivity(intent)
        }

        btnDuplicateConfig.setOnClickListener {
            val intent = Intent(this, NewQuizActivity::class.java)
            intent.putExtra("EXTRA_COPY_FROM_QUIZ_ID", quizId)
            startActivity(intent)
        }

        cardAnswerKeys.setOnClickListener {
            val intent = Intent(this, AnswerKeyListActivity::class.java)
            intent.putExtra("EXTRA_QUIZ_ID", quizId)
            startActivity(intent)
        }

        cardStartScan.setOnClickListener {
            val keyCodes = dbHelper.getKeyCodes(quizId)
            if (keyCodes.isEmpty()) {
                Toast.makeText(this, "Chưa có đáp án! Vui lòng nạp ít nhất 1 mã đề trước khi chấm.", Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }
            val hasAnyAnswer = keyCodes.any { it.part1Keys.isNotEmpty() || it.part2Keys.isNotEmpty() || it.part3Keys.isNotEmpty() }
            if (!hasAnyAnswer) {
                Toast.makeText(this, "⚠️ Các mã đề hiện tại chưa có đáp án câu nào! Vui lòng nhập đáp án trước khi chấm.", Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }
            val intent = Intent(this, ScannerActivity::class.java)
            intent.putExtra("EXTRA_QUIZ_ID", quizId)
            intent.putExtra("EXTRA_SCAN_SBD", currentQuiz?.hasStdCode ?: true)
            startActivity(intent)
        }

        cardGradedList.setOnClickListener {
            val intent = Intent(this, GradedListActivity::class.java)
            intent.putExtra("EXTRA_QUIZ_ID", quizId)
            startActivity(intent)
        }

        cardExportExcel.setOnClickListener {
            exportExcelFile()
        }
    }

    override fun onResume() {
        super.onResume()
        loadQuizDetails()
    }

    private fun loadQuizDetails() {
        currentQuiz = dbHelper.getQuizById(quizId)
        val quiz = currentQuiz ?: return

        findViewById<TextView>(R.id.tvQuizTitle).text = quiz.name
        findViewById<TextView>(R.id.tvQuizDate).text = "Ngày tạo: ${quiz.createdAt}"

        val tpl = TemplateRegistry.getTemplate(quiz.templateId.ifEmpty { "QM_2025_A4" })
        val sbdCols = tpl.blocks.firstOrNull { it.bubbleType == com.chamthi.tn2025.core.template.BubbleType.STUDENT_ID }?.gridCols ?: 6
        val examCodeCols = tpl.blocks.firstOrNull { it.bubbleType == com.chamthi.tn2025.core.template.BubbleType.EXAM_CODE }?.gridCols ?: 3
        val sbdText = if (quiz.hasStdCode) "BẬT ($sbdCols chữ số)" else "TẮT (Phiếu Rọc Phách)"
        val sb = StringBuilder()
        sb.append("Cấu trúc bài chấm:\n")
        if (quiz.numPart1 > 0) {
            sb.append("• Phần I (ABCD): ${quiz.numPart1} câu (${quiz.scorePerPart1}đ/câu)\n")
        } else {
            sb.append("• Phần I: Đã TẮT\n")
        }
        if (quiz.numPart2 > 0) {
            sb.append("• Phần II (Đúng/Sai): ${quiz.numPart2} câu (Đúng 4 ý = ${quiz.scorePart2_4}đ)\n")
        } else {
            sb.append("• Phần II: Đã TẮT\n")
        }
        if (quiz.numPart3 > 0) {
            sb.append("• Phần III (Điền số): ${quiz.numPart3} câu (${quiz.scorePerPart3}đ/câu)\n")
        } else {
            sb.append("• Phần III: Đã TẮT\n")
        }
        sb.append("• Quét Số Báo Danh: $sbdText | Mã đề: $examCodeCols chữ số")
        findViewById<TextView>(R.id.tvQuizStructure).text = sb.toString()

        val keyCodes = dbHelper.getKeyCodes(quizId)
        val gradedList = dbHelper.getGradedStudents(quizId)
        findViewById<TextView>(R.id.tvStatsSummary).text = "Số mã đề đã nạp: ${keyCodes.size} | Đã chấm: ${gradedList.size} bài"
    }

    private fun exportExcelFile() {
        val quiz = currentQuiz ?: return
        val gradedList = dbHelper.getGradedStudents(quizId)
        ExcelExporter.exportAndShareQuizResults(this, quiz, gradedList)
    }
}
