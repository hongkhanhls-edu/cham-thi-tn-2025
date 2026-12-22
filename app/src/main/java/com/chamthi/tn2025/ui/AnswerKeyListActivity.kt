package com.chamthi.tn2025.ui

import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.chamthi.tn2025.R
import com.chamthi.tn2025.data.db.KeyCode
import com.chamthi.tn2025.data.db.Quiz
import com.chamthi.tn2025.data.db.QuizDatabaseHelper
import com.chamthi.tn2025.data.excel.ExcelAnswerParser
import com.chamthi.tn2025.data.excel.ExcelExporter
import com.chamthi.tn2025.util.AppLogger
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

class AnswerKeyListActivity : AppCompatActivity() {

    private lateinit var dbHelper: QuizDatabaseHelper
    private var quizId: String = ""
    private var currentQuiz: Quiz? = null
    private lateinit var recyclerView: RecyclerView
    private lateinit var tvEmpty: TextView

    // Bộ chọn file Excel / CSV từ bộ nhớ điện thoại
    private val selectExcelFileLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            importExcelFromUri(uri)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_answer_key_list)

        dbHelper = QuizDatabaseHelper(this)
        quizId = intent.getStringExtra("EXTRA_QUIZ_ID") ?: ""
        currentQuiz = dbHelper.getQuizById(quizId)

        recyclerView = findViewById(R.id.recyclerKeyCodes)
        tvEmpty = findViewById(R.id.tvEmptyCodes)
        recyclerView.layoutManager = LinearLayoutManager(this)

        findViewById<Button>(R.id.btnImportExcel).setOnClickListener {
            // Mở bộ chọn file (hỗ trợ .xlsx, .xls, .csv)
            selectExcelFileLauncher.launch("*/*")
        }

        findViewById<Button>(R.id.btnExportSample).setOnClickListener {
            exportSampleTemplate()
        }

        findViewById<Button>(R.id.btnAddCode).setOnClickListener {
            showAddCodeDialog()
        }

        findViewById<Button>(R.id.btnQuickDefaultCodes).setOnClickListener {
            generateQuickDefaultCodes()
        }

        loadKeyCodes()
    }

    override fun onResume() {
        super.onResume()
        loadKeyCodes()
    }

    private fun loadKeyCodes() {
        val list = dbHelper.getKeyCodes(quizId)
        if (list.isEmpty()) {
            tvEmpty.visibility = View.VISIBLE
            recyclerView.visibility = View.GONE
        } else {
            tvEmpty.visibility = View.GONE
            recyclerView.visibility = View.VISIBLE
            recyclerView.adapter = KeyCodeAdapter(list)
        }
    }

    private fun importExcelFromUri(uri: Uri) {
        Toast.makeText(this, "⏳ Đang đọc và nạp file đáp án...", Toast.LENGTH_SHORT).show()
        lifecycleScope.launch {
            try {
                val (fileName, keyCodes) = withContext(Dispatchers.IO) {
                    var name = "dap_an.xlsx"
                    contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                        val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (cursor.moveToFirst() && nameIndex != -1) {
                            name = cursor.getString(nameIndex)
                        }
                    }

                    val parsed = contentResolver.openInputStream(uri)?.use { stream ->
                        ExcelAnswerParser.parseExcelOrCsv(stream, name, quizId)
                    } ?: throw IllegalStateException("Không thể đọc file đã chọn!")

                    if (parsed.isNotEmpty()) {
                        dbHelper.insertKeyCodesBatch(parsed)
                    }
                    Pair(name, parsed)
                }

                if (keyCodes.isEmpty()) {
                    Toast.makeText(this@AnswerKeyListActivity, "Không tìm thấy dữ liệu đáp án trong file! Hãy kiểm tra lại cấu trúc file.", Toast.LENGTH_LONG).show()
                    return@launch
                }

                Toast.makeText(this@AnswerKeyListActivity, "✅ Đã nạp thành công ${keyCodes.size} mã đề từ file:\n$fileName", Toast.LENGTH_LONG).show()
                loadKeyCodes()
            } catch (e: Exception) {
                AppLogger.logError("Lỗi đọc file Excel từ Uri", e)
                Toast.makeText(this@AnswerKeyListActivity, "Lỗi đọc file Excel: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun exportSampleTemplate() {
        ExcelExporter.exportAndShareSampleTemplate(this)
    }

    private fun showAddCodeDialog() {
        val template = com.chamthi.tn2025.core.template.TemplateRegistry.getTemplate(currentQuiz?.templateId.orEmpty())
        val examCodeBlock = template.blocks.firstOrNull { it.bubbleType == com.chamthi.tn2025.core.template.BubbleType.EXAM_CODE }
        val expectedLen = examCodeBlock?.gridCols ?: 3

        val input = EditText(this)
        input.hint = "Nhập mã đề $expectedLen chữ số (VD: ${if (expectedLen == 4) "1001" else "101"})"
        input.inputType = android.text.InputType.TYPE_CLASS_NUMBER

        AlertDialog.Builder(this)
            .setTitle("Thêm Mã Đề Thi Mới")
            .setView(input)
            .setPositiveButton("Tiếp tục") { _, _ ->
                val code = input.text.toString().trim()
                if (code.length != expectedLen || !code.all { it.isDigit() }) {
                    Toast.makeText(this, "Mã đề thi phải gồm đúng $expectedLen chữ số (VD: ${if (expectedLen == 4) "1001" else "101"})!", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                // Mở ngay màn hình nhập đáp án cho mã đề mới
                val intent = Intent(this, EditAnswerKeyActivity::class.java).apply {
                    putExtra("EXTRA_QUIZ_ID", quizId)
                    putExtra("EXTRA_KEY_CODE", code)
                }
                startActivity(intent)
            }
            .setNegativeButton("Hủy", null)
            .show()
    }

    private fun generateQuickDefaultCodes() {
        val template = com.chamthi.tn2025.core.template.TemplateRegistry.getTemplate(currentQuiz?.templateId.orEmpty())
        val examCodeBlock = template.blocks.firstOrNull { it.bubbleType == com.chamthi.tn2025.core.template.BubbleType.EXAM_CODE }
        val expectedLen = examCodeBlock?.gridCols ?: 3
        val codes = if (expectedLen == 4) {
            listOf("1001", "1002", "1003", "1004")
        } else {
            listOf("101", "102", "103", "104")
        }
        for (c in codes) {
            saveDefaultKeyCode(c)
        }
        Toast.makeText(this, "⚠️ Đã tạo 4 mã đề MẪU (${codes.joinToString(", ")}). Vui lòng bấm Sửa để nhập đáp án thật trước khi chấm!", Toast.LENGTH_LONG).show()
        loadKeyCodes()
    }

    private fun saveDefaultKeyCode(code: String) {
        val quiz = currentQuiz ?: return

        val p1Map = mutableMapOf<Int, String>()
        val choices = listOf("A", "B", "C", "D")
        for (i in 1..quiz.numPart1) {
            p1Map[i] = choices[(i - 1) % 4]
        }

        val p2Map = mutableMapOf<Int, Map<String, Boolean>>()
        for (i in 1..quiz.numPart2) {
            p2Map[i] = mapOf(
                "a" to (i % 2 == 1),
                "b" to (i % 2 == 0),
                "c" to (i % 2 == 1),
                "d" to (i % 2 == 0)
            )
        }

        val p3Map = mutableMapOf<Int, String>()
        for (i in 1..quiz.numPart3) {
            p3Map[i] = com.chamthi.tn2025.core.omr.ExamScoreCalculator.canonicalPart3Key((i * 2.5).toString()).replace(",", ".")
        }

        val keyCode = KeyCode(
            id = UUID.randomUUID().toString(),
            quizId = quiz.id,
            code = code,
            part1Keys = p1Map,
            part2Keys = p2Map,
            part3Keys = p3Map
        )
        dbHelper.insertKeyCode(keyCode)
        loadKeyCodes()
    }

    inner class KeyCodeAdapter(private val items: List<KeyCode>) : RecyclerView.Adapter<KeyCodeAdapter.ViewHolder>() {

        inner class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
            val root: View = view
            val tvTitle: TextView = view.findViewById(R.id.tvKeyCodeTitle)
            val tvSummary: TextView = view.findViewById(R.id.tvKeySummary)
            val btnEdit: Button = view.findViewById(R.id.btnEditKey)
            val btnDelete: Button = view.findViewById(R.id.btnDeleteKey)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val view = LayoutInflater.from(parent.context).inflate(R.layout.item_key_code, parent, false)
            return ViewHolder(view)
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            val item = items[position]
            holder.tvTitle.text = "MÃ ĐỀ: ${item.code}"
            holder.tvSummary.text = "P1: ${item.part1Keys.size} câu | P2: ${item.part2Keys.size} câu | P3: ${item.part3Keys.size} câu"

            val openEditor = {
                val intent = Intent(this@AnswerKeyListActivity, EditAnswerKeyActivity::class.java).apply {
                    putExtra("EXTRA_QUIZ_ID", quizId)
                    putExtra("EXTRA_KEY_CODE_ID", item.id)
                }
                startActivity(intent)
            }

            holder.btnEdit.setOnClickListener { openEditor() }
            holder.root.setOnClickListener { openEditor() }

            holder.btnDelete.setOnClickListener {
                AlertDialog.Builder(this@AnswerKeyListActivity)
                    .setTitle("Xóa mã đề ${item.code}")
                    .setMessage("Bạn có chắc chắn muốn xóa đáp án mã đề ${item.code}?")
                    .setPositiveButton("Xóa") { _, _ ->
                        dbHelper.deleteKeyCode(item.id)
                        Toast.makeText(this@AnswerKeyListActivity, "Đã xóa mã đề ${item.code}", Toast.LENGTH_SHORT).show()
                        loadKeyCodes()
                    }
                    .setNegativeButton("Hủy", null)
                    .show()
            }
        }

        override fun getItemCount() = items.size
    }
}
