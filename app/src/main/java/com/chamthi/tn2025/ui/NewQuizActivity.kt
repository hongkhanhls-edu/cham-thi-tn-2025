package com.chamthi.tn2025.ui

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.chamthi.tn2025.R
import com.chamthi.tn2025.core.template.TemplateRegistry
import com.chamthi.tn2025.data.db.Quiz
import com.chamthi.tn2025.data.db.QuizDatabaseHelper
import com.google.android.material.switchmaterial.SwitchMaterial
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

class NewQuizActivity : AppCompatActivity() {

    private lateinit var dbHelper: QuizDatabaseHelper

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_new_quiz)

        dbHelper = QuizDatabaseHelper(this)

        val tvHeader = findViewById<TextView>(R.id.tvNewQuizHeader)
        val edtName = findViewById<EditText>(R.id.edtQuizName)
        val spinnerTemplate = findViewById<Spinner>(R.id.spinnerTemplate)
        val switchSbd = findViewById<SwitchMaterial>(R.id.switchHasStdCode)
        val tvSbdNote = findViewById<TextView>(R.id.tvSbdNote)

        // Switch và layout cho 3 phần
        val switchP1 = findViewById<SwitchMaterial>(R.id.switchHasPart1)
        val layoutP1 = findViewById<LinearLayout>(R.id.layoutPart1Settings)
        val tvP1Disabled = findViewById<TextView>(R.id.tvPart1Disabled)
        val edtNumP1 = findViewById<EditText>(R.id.edtNumP1)
        val edtScoreP1 = findViewById<EditText>(R.id.edtScoreP1)

        val switchP2 = findViewById<SwitchMaterial>(R.id.switchHasPart2)
        val layoutP2 = findViewById<LinearLayout>(R.id.layoutPart2Settings)
        val tvP2Disabled = findViewById<TextView>(R.id.tvPart2Disabled)
        val edtNumP2 = findViewById<EditText>(R.id.edtNumP2)
        val edtScoreP2_1 = findViewById<EditText>(R.id.edtScoreP2_1)
        val edtScoreP2_2 = findViewById<EditText>(R.id.edtScoreP2_2)
        val edtScoreP2_3 = findViewById<EditText>(R.id.edtScoreP2_3)
        val edtScoreP2_4 = findViewById<EditText>(R.id.edtScoreP2_4)

        val switchP3 = findViewById<SwitchMaterial>(R.id.switchHasPart3)
        val layoutP3 = findViewById<LinearLayout>(R.id.layoutPart3Settings)
        val tvP3Disabled = findViewById<TextView>(R.id.tvPart3Disabled)
        val edtNumP3 = findViewById<EditText>(R.id.edtNumP3)
        val edtScoreP3 = findViewById<EditText>(R.id.edtScoreP3)

        val btnSave = findViewById<Button>(R.id.btnSaveQuiz)

        // Setup Template Spinner
        val templates = TemplateRegistry.getAllTemplates()
        val templateNames = templates.map { it.name }
        val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, templateNames)
        spinnerTemplate.adapter = adapter

        val btnPreviewTemplate = findViewById<Button>(R.id.btnPreviewTemplate)
        val btnDownloadTemplatePdf = findViewById<Button>(R.id.btnDownloadTemplatePdf)

        btnPreviewTemplate.setOnClickListener {
            val selectedIndex = spinnerTemplate.selectedItemPosition
            val tpl = templates[selectedIndex.coerceIn(0, templates.size - 1)]
            com.chamthi.tn2025.core.template.TemplateHelper.showTemplatePreviewDialog(this, tpl.id, tpl.name)
        }

        btnDownloadTemplatePdf.setOnClickListener {
            val selectedIndex = spinnerTemplate.selectedItemPosition
            val tpl = templates[selectedIndex.coerceIn(0, templates.size - 1)]
            com.chamthi.tn2025.core.template.TemplateHelper.exportAndShareTemplatePdf(this, tpl.id, tpl.name)
        }

        // Bật/tắt quét Số báo danh
        switchSbd.setOnCheckedChangeListener { _, isChecked ->
            if (isChecked) {
                tvSbdNote.text = "BẬT: Phiếu có khung tô SBD (6 hoặc 8 chữ số)"
            } else {
                tvSbdNote.text = "TẮT: Dành riêng cho phiếu Rọc Phách (không có ô SBD)"
            }
        }

        // Bật/tắt Phần I (ABCD)
        switchP1.setOnCheckedChangeListener { _, isChecked ->
            layoutP1.visibility = if (isChecked) View.VISIBLE else View.GONE
            tvP1Disabled.visibility = if (isChecked) View.GONE else View.VISIBLE
        }

        // Bật/tắt Phần II (Đúng/Sai)
        switchP2.setOnCheckedChangeListener { _, isChecked ->
            layoutP2.visibility = if (isChecked) View.VISIBLE else View.GONE
            tvP2Disabled.visibility = if (isChecked) View.GONE else View.VISIBLE
        }

        // Bật/tắt Phần III (Trả lời ngắn)
        switchP3.setOnCheckedChangeListener { _, isChecked ->
            layoutP3.visibility = if (isChecked) View.VISIBLE else View.GONE
            tvP3Disabled.visibility = if (isChecked) View.GONE else View.VISIBLE
        }

        // Kiểm tra chế độ Chỉnh sửa (EXTRA_EDIT_QUIZ_ID) hoặc Sao chép cấu hình sang bài mới (EXTRA_COPY_FROM_QUIZ_ID)
        val editQuizId = intent.getStringExtra("EXTRA_EDIT_QUIZ_ID")
        val copyFromQuizId = intent.getStringExtra("EXTRA_COPY_FROM_QUIZ_ID")
        val editingQuiz = if (!editQuizId.isNullOrEmpty()) dbHelper.getQuizById(editQuizId) else null
        val copyingQuiz = if (!copyFromQuizId.isNullOrEmpty()) dbHelper.getQuizById(copyFromQuizId) else null
        val prefillQuiz = editingQuiz ?: copyingQuiz

        if (prefillQuiz != null) {
            val tplIdx = templates.indexOfFirst { it.id == prefillQuiz.templateId }
            if (tplIdx >= 0) spinnerTemplate.setSelection(tplIdx)

            val tpl = templates[if (tplIdx >= 0) tplIdx else 0]
            val hasSbdBlock = tpl.blocks.any { it.bubbleType == com.chamthi.tn2025.core.template.BubbleType.STUDENT_ID }
            if (!hasSbdBlock) {
                switchSbd.isChecked = false
                switchSbd.isEnabled = false
                tvSbdNote.text = "TẮT: Mẫu phiếu này không có ô SBD (Phiếu Rọc Phách)"
            } else {
                switchSbd.isEnabled = true
                switchSbd.isChecked = prefillQuiz.hasStdCode
            }

            if (prefillQuiz.numPart1 > 0) {
                switchP1.isChecked = true
                edtNumP1.setText(prefillQuiz.numPart1.toString())
                edtScoreP1.setText(prefillQuiz.scorePerPart1.toString())
            } else {
                switchP1.isChecked = false
            }

            if (prefillQuiz.numPart2 > 0) {
                switchP2.isChecked = true
                edtNumP2.setText(prefillQuiz.numPart2.toString())
                edtScoreP2_1.setText(prefillQuiz.scorePart2_1.toString())
                edtScoreP2_2.setText(prefillQuiz.scorePart2_2.toString())
                edtScoreP2_3.setText(prefillQuiz.scorePart2_3.toString())
                edtScoreP2_4.setText(prefillQuiz.scorePart2_4.toString())
            } else {
                switchP2.isChecked = false
            }

            if (prefillQuiz.numPart3 > 0) {
                switchP3.isChecked = true
                edtNumP3.setText(prefillQuiz.numPart3.toString())
                edtScoreP3.setText(prefillQuiz.scorePerPart3.toString())
            } else {
                switchP3.isChecked = false
            }

            if (editingQuiz != null) {
                title = "Chỉnh sửa bài chấm"
                tvHeader.text = "✏️ CHỈNH SỬA CÀI ĐẶT BÀI CHẤM"
                edtName.setText(editingQuiz.name)
                btnSave.text = "💾 LƯU CẬP NHẬT BÀI CHẤM"
            } else if (copyingQuiz != null) {
                title = "Tạo bài tương tự (Lớp khác)"
                tvHeader.text = "📋 TẠO BÀI MỚI CÙNG CẤU HÌNH"
                edtName.setText("${copyingQuiz.name} (Lớp mới)")
                edtName.selectAll()
                edtName.requestFocus()
                btnSave.text = "💾 TẠO BÀI & NHẬP ĐÁP ÁN MỚI"
            }
        }

        var isFirstSpinnerLoad = true
        spinnerTemplate.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                val tpl = templates[position.coerceIn(0, templates.size - 1)]
                val hasSbdBlock = tpl.blocks.any { it.bubbleType == com.chamthi.tn2025.core.template.BubbleType.STUDENT_ID }

                if (!hasSbdBlock) {
                    switchSbd.isChecked = false
                    switchSbd.isEnabled = false
                    tvSbdNote.text = "TẮT: Mẫu phiếu này không có ô SBD (Phiếu Rọc Phách)"
                } else {
                    switchSbd.isEnabled = true
                    if (isFirstSpinnerLoad && prefillQuiz != null) {
                        switchSbd.isChecked = prefillQuiz.hasStdCode
                    } else if (isFirstSpinnerLoad && prefillQuiz == null) {
                        switchSbd.isChecked = true
                    }
                }

                // Điền thông số mặc định cho từng mẫu khi tạo bài mới
                if (prefillQuiz == null) {
                    if (tpl.id == "QM_2025_A4_PHACH_STT_30_04_00") {
                        switchP1.isChecked = true
                        edtNumP1.setText("30")
                        edtScoreP1.setText("0.25")
                        switchP2.isChecked = true
                        edtNumP2.setText("4")
                        switchP3.isChecked = false
                        edtNumP3.setText("0")
                    } else if (tpl.id == "KT_15P_TOAN") {
                        switchP1.isChecked = true
                        edtNumP1.setText("12")
                        edtScoreP1.setText("0.25")
                        switchP2.isChecked = true
                        edtNumP2.setText("4")
                        switchP3.isChecked = true
                        edtNumP3.setText("6")
                    } else if (tpl.id == "PHIEU_TN_12_HOA_BINH") {
                        switchP1.isChecked = true
                        edtNumP1.setText("18")
                        edtScoreP1.setText("0.25")
                        switchP2.isChecked = true
                        edtNumP2.setText("4")
                        switchP3.isChecked = true
                        edtNumP3.setText("6")
                    } else if (isFirstSpinnerLoad) {
                        switchP1.isChecked = true
                        edtNumP1.setText("40")
                        edtScoreP1.setText("0.25")
                        switchP2.isChecked = true
                        edtNumP2.setText("8")
                        switchP3.isChecked = true
                        edtNumP3.setText("6")
                    }
                }
                isFirstSpinnerLoad = false
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        btnSave.setOnClickListener {
            val name = edtName.text.toString().trim()
            if (name.isEmpty()) {
                edtName.error = "Vui lòng nhập tên bài chấm (VD: Tin 6, Tin 7)"
                return@setOnClickListener
            }

            val numP1 = if (switchP1.isChecked) (edtNumP1.text.toString().toIntOrNull() ?: 40) else 0
            val scoreP1 = if (switchP1.isChecked) (edtScoreP1.text.toString().toDoubleOrNull() ?: 0.25) else 0.0

            val numP2 = if (switchP2.isChecked) (edtNumP2.text.toString().toIntOrNull() ?: 8) else 0
            val scoreP2_1 = if (switchP2.isChecked) (edtScoreP2_1.text.toString().toDoubleOrNull() ?: 0.1) else 0.0
            val scoreP2_2 = if (switchP2.isChecked) (edtScoreP2_2.text.toString().toDoubleOrNull() ?: 0.25) else 0.0
            val scoreP2_3 = if (switchP2.isChecked) (edtScoreP2_3.text.toString().toDoubleOrNull() ?: 0.5) else 0.0
            val scoreP2_4 = if (switchP2.isChecked) (edtScoreP2_4.text.toString().toDoubleOrNull() ?: 1.0) else 0.0

            val numP3 = if (switchP3.isChecked) (edtNumP3.text.toString().toIntOrNull() ?: 6) else 0
            val scoreP3 = if (switchP3.isChecked) (edtScoreP3.text.toString().toDoubleOrNull() ?: 0.5) else 0.0

            if (numP1 == 0 && numP2 == 0 && numP3 == 0) {
                Toast.makeText(this, "⚠️ Vui lòng BẬT ít nhất một phần thi (Phần I, Phần II hoặc Phần III)!", Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }

            val selectedIndex = spinnerTemplate.selectedItemPosition
            val selectedTemplate = templates[selectedIndex.coerceIn(0, templates.size - 1)]
            val (maxP1, maxP2, maxP3) = selectedTemplate.maxCapacity()
            if (numP1 > maxP1 || numP2 > maxP2 || numP3 > maxP3) {
                Toast.makeText(
                    this,
                    "⚠️ Mẫu phiếu \"${selectedTemplate.name}\" chỉ hỗ trợ tối đa: P1=$maxP1 câu, P2=$maxP2 câu, P3=$maxP3 câu!",
                    Toast.LENGTH_LONG
                ).show()
                return@setOnClickListener
            }

            if ((switchP1.isChecked && (numP1 <= 0 || scoreP1 <= 0.0)) ||
                (switchP2.isChecked && numP2 <= 0) ||
                (switchP3.isChecked && (numP3 <= 0 || scoreP3 <= 0.0))) {
                Toast.makeText(this, "⚠️ Số câu và điểm của các phần đã bật phải lớn hơn 0!", Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }

            val hasSbdBlock = selectedTemplate.blocks.any { it.bubbleType == com.chamthi.tn2025.core.template.BubbleType.STUDENT_ID }
            val effectiveHasStdCode = if (!hasSbdBlock) false else switchSbd.isChecked

            if (editingQuiz != null) {
                val updatedQuiz = editingQuiz.copy(
                    name = name,
                    templateId = selectedTemplate.id,
                    hasStdCode = effectiveHasStdCode,
                    numPart1 = numP1,
                    scorePerPart1 = scoreP1,
                    numPart2 = numP2,
                    scorePart2_1 = scoreP2_1,
                    scorePart2_2 = scoreP2_2,
                    scorePart2_3 = scoreP2_3,
                    scorePart2_4 = scoreP2_4,
                    numPart3 = numP3,
                    scorePerPart3 = scoreP3
                )
                val structureChanged = editingQuiz.templateId != selectedTemplate.id ||
                    editingQuiz.numPart1 != numP1 || editingQuiz.numPart2 != numP2 || editingQuiz.numPart3 != numP3
                if (structureChanged && (dbHelper.getKeyCodes(editingQuiz.id).isNotEmpty() || dbHelper.getGradedStudents(editingQuiz.id).isNotEmpty())) {
                    android.app.AlertDialog.Builder(this)
                        .setTitle("Cảnh báo thay đổi cấu trúc")
                        .setMessage("Bài chấm này đã có đáp án hoặc bài đã chấm. Việc đổi mẫu phiếu hoặc số câu có thể làm lệch cấu trúc cũ. Bạn vẫn muốn lưu?")
                        .setPositiveButton("Lưu cập nhật") { _, _ ->
                            dbHelper.insertQuiz(updatedQuiz)
                            Toast.makeText(this, "✅ Đã cập nhật bài chấm: $name", Toast.LENGTH_SHORT).show()
                            finish()
                        }
                        .setNegativeButton("Hủy", null)
                        .show()
                    return@setOnClickListener
                }
                dbHelper.insertQuiz(updatedQuiz)
                Toast.makeText(this, "✅ Đã cập nhật bài chấm: $name", Toast.LENGTH_SHORT).show()
                finish()
                return@setOnClickListener
            }

            val quizId = UUID.randomUUID().toString()
            val nowMs = System.currentTimeMillis()
            val dateFormat = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
            val dateStr = dateFormat.format(Date(nowMs))

            val quiz = Quiz(
                id = quizId,
                name = name,
                templateId = selectedTemplate.id,
                hasStdCode = effectiveHasStdCode,
                numPart1 = numP1,
                scorePerPart1 = scoreP1,
                numPart2 = numP2,
                scorePart2_1 = scoreP2_1,
                scorePart2_2 = scoreP2_2,
                scorePart2_3 = scoreP2_3,
                scorePart2_4 = scoreP2_4,
                numPart3 = numP3,
                scorePerPart3 = scoreP3,
                createdAt = dateStr,
                createdAtMs = nowMs
            )

            dbHelper.insertQuiz(quiz)
            Toast.makeText(this, "✅ Đã tạo bài chấm: $name", Toast.LENGTH_SHORT).show()

            val intent = Intent(this, QuizDetailActivity::class.java)
            intent.putExtra("EXTRA_QUIZ_ID", quizId)
            startActivity(intent)
            finish()
        }
    }
}
