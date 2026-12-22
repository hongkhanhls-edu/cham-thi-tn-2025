package com.chamthi.tn2025.ui

import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.ImageButton
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.chamthi.tn2025.R
import com.chamthi.tn2025.data.db.KeyCode
import com.chamthi.tn2025.data.db.Quiz
import com.chamthi.tn2025.data.db.QuizDatabaseHelper
import com.chamthi.tn2025.util.AppLogger
import java.util.UUID

class EditAnswerKeyActivity : AppCompatActivity() {

    private lateinit var dbHelper: QuizDatabaseHelper
    private var quizId: String = ""
    private var keyCodeId: String = ""
    private var currentQuiz: Quiz? = null
    private var currentKeyCode: KeyCode? = null

    // Dữ liệu đáp án đang chỉnh sửa
    private val part1Map = mutableMapOf<Int, String>()
    private val part2Map = mutableMapOf<Int, MutableMap<String, Boolean>>()
    private val part3Map = mutableMapOf<Int, String>()

    // UI elements
    private lateinit var etKeyCode: EditText
    private lateinit var tvQuizTitle: TextView
    private lateinit var tvTabGuide: TextView
    private lateinit var btnTabP1: Button
    private lateinit var btnTabP2: Button
    private lateinit var btnTabP3: Button
    private lateinit var recyclerP1: RecyclerView
    private lateinit var recyclerP2: RecyclerView
    private lateinit var recyclerP3: RecyclerView

    private var currentTab = 1 // 1: P1, 2: P2, 3: P3

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_edit_answer_key)

        dbHelper = QuizDatabaseHelper(this)
        quizId = intent.getStringExtra("EXTRA_QUIZ_ID") ?: ""
        keyCodeId = intent.getStringExtra("EXTRA_KEY_CODE_ID") ?: ""
        val initialCode = intent.getStringExtra("EXTRA_KEY_CODE") ?: "101"

        currentQuiz = dbHelper.getQuizById(quizId)
        if (currentQuiz == null) {
            Toast.makeText(this, "Không tìm thấy thông tin bài thi!", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        initViews()
        loadExistingData(initialCode)
        setupTabs()
        setupRecyclers()

        findViewById<ImageButton>(R.id.btnBack).setOnClickListener { finish() }
        findViewById<Button>(R.id.btnSaveTop).setOnClickListener { saveKeyData() }
        findViewById<Button>(R.id.btnSaveKeyBottom).setOnClickListener { saveKeyData() }
    }

    private fun initViews() {
        etKeyCode = findViewById(R.id.etKeyCode)
        tvQuizTitle = findViewById(R.id.tvQuizTitle)
        tvTabGuide = findViewById(R.id.tvTabGuide)
        btnTabP1 = findViewById(R.id.btnTabPart1)
        btnTabP2 = findViewById(R.id.btnTabPart2)
        btnTabP3 = findViewById(R.id.btnTabPart3)
        recyclerP1 = findViewById(R.id.recyclerEditP1)
        recyclerP2 = findViewById(R.id.recyclerEditP2)
        recyclerP3 = findViewById(R.id.recyclerEditP3)

        recyclerP1.layoutManager = LinearLayoutManager(this)
        recyclerP2.layoutManager = LinearLayoutManager(this)
        recyclerP3.layoutManager = LinearLayoutManager(this)

        val quiz = currentQuiz!!
        val partsDesc = mutableListOf<String>()
        if (quiz.numPart1 > 0) partsDesc.add("P1: ${quiz.numPart1}c")
        if (quiz.numPart2 > 0) partsDesc.add("P2: ${quiz.numPart2}c")
        if (quiz.numPart3 > 0) partsDesc.add("P3: ${quiz.numPart3}c")
        tvQuizTitle.text = "Bài: ${quiz.name} (${partsDesc.joinToString(" | ")})"
    }

    private fun loadExistingData(initialCode: String) {
        if (keyCodeId.isNotEmpty()) {
            currentKeyCode = dbHelper.getKeyCodeById(keyCodeId)
        }

        val kc = currentKeyCode
        if (kc != null) {
            etKeyCode.setText(kc.code)
            part1Map.putAll(kc.part1Keys)
            for ((q, map) in kc.part2Keys) {
                part2Map[q] = map.toMutableMap()
            }
            part3Map.putAll(kc.part3Keys)
        } else {
            etKeyCode.setText(initialCode)
        }
    }

    private fun setupTabs() {
        val quiz = currentQuiz ?: return
        btnTabP1.visibility = if (quiz.numPart1 > 0) View.VISIBLE else View.GONE
        btnTabP2.visibility = if (quiz.numPart2 > 0) View.VISIBLE else View.GONE
        btnTabP3.visibility = if (quiz.numPart3 > 0) View.VISIBLE else View.GONE

        btnTabP1.setOnClickListener { switchTab(1) }
        btnTabP2.setOnClickListener { switchTab(2) }
        btnTabP3.setOnClickListener { switchTab(3) }

        currentTab = when {
            quiz.numPart1 > 0 -> 1
            quiz.numPart2 > 0 -> 2
            quiz.numPart3 > 0 -> 3
            else -> 1
        }
        updateTabUI()
    }

    private fun switchTab(tab: Int) {
        currentTab = tab
        updateTabUI()
    }

    private fun updateTabUI() {
        val colorActiveBg = ColorStateList.valueOf(Color.parseColor("#1565C0"))
        val colorInactiveBg = ColorStateList.valueOf(Color.parseColor("#ECEFF1"))
        val colorActiveText = Color.parseColor("#FFFFFF")
        val colorInactiveText = Color.parseColor("#455A64")

        when (currentTab) {
            1 -> {
                btnTabP1.backgroundTintList = colorActiveBg
                btnTabP1.setTextColor(colorActiveText)
                btnTabP2.backgroundTintList = colorInactiveBg
                btnTabP2.setTextColor(colorInactiveText)
                btnTabP3.backgroundTintList = colorInactiveBg
                btnTabP3.setTextColor(colorInactiveText)

                recyclerP1.visibility = View.VISIBLE
                recyclerP2.visibility = View.GONE
                recyclerP3.visibility = View.GONE
                tvTabGuide.text = "Phần I: Chọn đáp án A, B, C hoặc D cho từng câu hỏi"
            }
            2 -> {
                btnTabP1.backgroundTintList = colorInactiveBg
                btnTabP1.setTextColor(colorInactiveText)
                btnTabP2.backgroundTintList = colorActiveBg
                btnTabP2.setTextColor(colorActiveText)
                btnTabP3.backgroundTintList = colorInactiveBg
                btnTabP3.setTextColor(colorInactiveText)

                recyclerP1.visibility = View.GONE
                recyclerP2.visibility = View.VISIBLE
                recyclerP3.visibility = View.GONE
                tvTabGuide.text = "Phần II: Chọn Đúng hoặc Sai cho mỗi ý a, b, c, d"
            }
            3 -> {
                btnTabP1.backgroundTintList = colorInactiveBg
                btnTabP1.setTextColor(colorInactiveText)
                btnTabP2.backgroundTintList = colorInactiveBg
                btnTabP2.setTextColor(colorInactiveText)
                btnTabP3.backgroundTintList = colorActiveBg
                btnTabP3.setTextColor(colorActiveText)

                recyclerP1.visibility = View.GONE
                recyclerP2.visibility = View.GONE
                recyclerP3.visibility = View.VISIBLE
                tvTabGuide.text = "Phần III: Nhập giá trị số (nguyên, âm hoặc số thập phân)"
            }
        }
    }

    private fun setupRecyclers() {
        val quiz = currentQuiz ?: return
        recyclerP1.adapter = Part1Adapter(quiz.numPart1)
        recyclerP2.adapter = Part2Adapter(quiz.numPart2)
        recyclerP3.adapter = Part3Adapter(quiz.numPart3)
    }

    private fun saveKeyData() {
        val code = etKeyCode.text.toString().trim()
        val tpl = com.chamthi.tn2025.core.template.TemplateRegistry.getTemplate(currentQuiz?.templateId?.ifEmpty { "QM_2025_A4" } ?: "QM_2025_A4")
        val expectedLength = tpl.blocks.firstOrNull { it.bubbleType == com.chamthi.tn2025.core.template.BubbleType.EXAM_CODE }?.gridCols ?: 3
        if (code.length !in 3..4 || !code.all { it.isDigit() }) {
            Toast.makeText(this, "Mã đề thi phải gồm 3 hoặc 4 chữ số (mẫu phiếu này chuẩn $expectedLength số)!", Toast.LENGTH_SHORT).show()
            etKeyCode.requestFocus()
            return
        }

        // Kiểm tra định dạng & độ dài Phần III (tối đa 4 ký tự trên phiếu tô)
        val p3Regex = Regex("^-?\\d*([.,]\\d+)?$")
        val invalidP3 = part3Map.filterValues { v ->
            val t = v.trim()
            t.isNotEmpty() && (!p3Regex.matches(t) || t.length > 4)
        }
        if (invalidP3.isNotEmpty()) {
            val qList = invalidP3.keys.sorted().joinToString(", ") { "Câu $it" }
            Toast.makeText(this, "⚠️ Lưu ý Phần III ($qList): Đáp án dài hơn 4 ký tự hoặc sai định dạng số!", Toast.LENGTH_LONG).show()
        }

        val existingWithCode = dbHelper.getKeyCodeByCode(quizId, code)
        if (existingWithCode != null && existingWithCode.id != keyCodeId) {
            android.app.AlertDialog.Builder(this)
                .setTitle("Mã đề $code đã tồn tại")
                .setMessage("Bạn có muốn ghi đè đáp án mới lên mã đề $code hiện có không?")
                .setPositiveButton("Ghi đè") { _, _ ->
                    dbHelper.deleteKeyCode(existingWithCode.id)
                    performSaveKeyCode(code)
                }
                .setNegativeButton("Hủy", null)
                .show()
            return
        }

        performSaveKeyCode(code)
    }

    private fun performSaveKeyCode(code: String) {
        val id = if (keyCodeId.isNotEmpty()) keyCodeId else UUID.randomUUID().toString()
        val cleanP2 = part2Map.filterValues { it.isNotEmpty() }
        val keyCode = KeyCode(
            id = id,
            quizId = quizId,
            code = code,
            part1Keys = part1Map,
            part2Keys = cleanP2,
            part3Keys = part3Map
        )

        dbHelper.insertKeyCode(keyCode)
        AppLogger.log("Đã lưu đáp án cho Mã đề: $code (P1: ${part1Map.size}c, P2: ${cleanP2.size}c, P3: ${part3Map.size}c)")
        Toast.makeText(this, "✅ Đã lưu đáp án thành công cho Mã đề: $code", Toast.LENGTH_SHORT).show()
        setResult(RESULT_OK)
        finish()
    }

    // --- ADAPTER CHO PHẦN I ---
    inner class Part1Adapter(private val count: Int) : RecyclerView.Adapter<Part1Adapter.ViewHolder>() {

        inner class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
            val tvNumber: TextView = view.findViewById(R.id.tvQuestionNumber)
            val btnA: Button = view.findViewById(R.id.btnOptA)
            val btnB: Button = view.findViewById(R.id.btnOptB)
            val btnC: Button = view.findViewById(R.id.btnOptC)
            val btnD: Button = view.findViewById(R.id.btnOptD)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val view = LayoutInflater.from(parent.context).inflate(R.layout.item_edit_key_p1, parent, false)
            return ViewHolder(view)
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            val qNum = position + 1
            holder.tvNumber.text = "Câu $qNum:"

            val selected = part1Map[qNum] ?: ""
            updateOptButton(holder.btnA, "A", selected == "A")
            updateOptButton(holder.btnB, "B", selected == "B")
            updateOptButton(holder.btnC, "C", selected == "C")
            updateOptButton(holder.btnD, "D", selected == "D")

            holder.btnA.setOnClickListener { onSelectOption(qNum, "A") }
            holder.btnB.setOnClickListener { onSelectOption(qNum, "B") }
            holder.btnC.setOnClickListener { onSelectOption(qNum, "C") }
            holder.btnD.setOnClickListener { onSelectOption(qNum, "D") }
        }

        private fun onSelectOption(qNum: Int, opt: String) {
            if (part1Map[qNum] == opt) {
                part1Map.remove(qNum)
            } else {
                part1Map[qNum] = opt
            }
            notifyItemChanged(qNum - 1)
        }

        private fun updateOptButton(btn: Button, text: String, isSelected: Boolean) {
            btn.text = text
            if (isSelected) {
                btn.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#1976D2"))
                btn.setTextColor(Color.WHITE)
            } else {
                btn.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#ECEFF1"))
                btn.setTextColor(Color.parseColor("#37474F"))
            }
        }

        override fun getItemCount() = count
    }

    // --- ADAPTER CHO PHẦN II ---
    inner class Part2Adapter(private val count: Int) : RecyclerView.Adapter<Part2Adapter.ViewHolder>() {

        inner class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
            val tvNumber: TextView = view.findViewById(R.id.tvQuestionNumberP2)
            val btnTrueA: Button = view.findViewById(R.id.btnTrueA)
            val btnFalseA: Button = view.findViewById(R.id.btnFalseA)
            val btnTrueB: Button = view.findViewById(R.id.btnTrueB)
            val btnFalseB: Button = view.findViewById(R.id.btnFalseB)
            val btnTrueC: Button = view.findViewById(R.id.btnTrueC)
            val btnFalseC: Button = view.findViewById(R.id.btnFalseC)
            val btnTrueD: Button = view.findViewById(R.id.btnTrueD)
            val btnFalseD: Button = view.findViewById(R.id.btnFalseD)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val view = LayoutInflater.from(parent.context).inflate(R.layout.item_edit_key_p2, parent, false)
            return ViewHolder(view)
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            val qNum = position + 1
            holder.tvNumber.text = "Câu $qNum:"

            val subMap = part2Map[qNum] ?: emptyMap()

            bindSubItem(holder.btnTrueA, holder.btnFalseA, subMap["a"]) { isTrue ->
                part2Map.getOrPut(qNum) { mutableMapOf() }["a"] = isTrue
                notifyItemChanged(qNum - 1)
            }

            bindSubItem(holder.btnTrueB, holder.btnFalseB, subMap["b"]) { isTrue ->
                part2Map.getOrPut(qNum) { mutableMapOf() }["b"] = isTrue
                notifyItemChanged(qNum - 1)
            }

            bindSubItem(holder.btnTrueC, holder.btnFalseC, subMap["c"]) { isTrue ->
                part2Map.getOrPut(qNum) { mutableMapOf() }["c"] = isTrue
                notifyItemChanged(qNum - 1)
            }

            bindSubItem(holder.btnTrueD, holder.btnFalseD, subMap["d"]) { isTrue ->
                part2Map.getOrPut(qNum) { mutableMapOf() }["d"] = isTrue
                notifyItemChanged(qNum - 1)
            }
        }

        private fun bindSubItem(btnTrue: Button, btnFalse: Button, value: Boolean?, onClick: (Boolean) -> Unit) {
            val colorGreen = Color.parseColor("#2E7D32")
            val colorRed = Color.parseColor("#C62828")
            val colorNeutral = Color.parseColor("#ECEFF1")

            if (value == true) {
                btnTrue.backgroundTintList = ColorStateList.valueOf(colorGreen)
                btnTrue.setTextColor(Color.WHITE)
                btnFalse.backgroundTintList = ColorStateList.valueOf(colorNeutral)
                btnFalse.setTextColor(Color.parseColor("#555555"))
            } else if (value == false) {
                btnTrue.backgroundTintList = ColorStateList.valueOf(colorNeutral)
                btnTrue.setTextColor(Color.parseColor("#555555"))
                btnFalse.backgroundTintList = ColorStateList.valueOf(colorRed)
                btnFalse.setTextColor(Color.WHITE)
            } else {
                btnTrue.backgroundTintList = ColorStateList.valueOf(colorNeutral)
                btnTrue.setTextColor(Color.parseColor("#555555"))
                btnFalse.backgroundTintList = ColorStateList.valueOf(colorNeutral)
                btnFalse.setTextColor(Color.parseColor("#555555"))
            }

            btnTrue.setOnClickListener { onClick(true) }
            btnFalse.setOnClickListener { onClick(false) }
        }

        override fun getItemCount() = count
    }

    // --- ADAPTER CHO PHẦN III ---
    inner class Part3Adapter(private val count: Int) : RecyclerView.Adapter<Part3Adapter.ViewHolder>() {

        inner class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
            val tvNumber: TextView = view.findViewById(R.id.tvQuestionNumberP3)
            val etValue: EditText = view.findViewById(R.id.etAnswerValueP3)
            var currentWatcher: TextWatcher? = null
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val view = LayoutInflater.from(parent.context).inflate(R.layout.item_edit_key_p3, parent, false)
            return ViewHolder(view)
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            val qNum = position + 1
            holder.tvNumber.text = "Câu $qNum:"

            // Gỡ bỏ watcher cũ để tránh recursion khi gán text
            holder.currentWatcher?.let { holder.etValue.removeTextChangedListener(it) }

            val currentValue = part3Map[qNum] ?: ""
            holder.etValue.setText(currentValue)

            val watcher = object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
                override fun afterTextChanged(s: Editable?) {
                    val str = s?.toString()?.trim() ?: ""
                    if (str.isNotEmpty()) {
                        part3Map[qNum] = str
                    } else {
                        part3Map.remove(qNum)
                    }
                }
            }
            holder.etValue.addTextChangedListener(watcher)
            holder.currentWatcher = watcher
        }

        override fun getItemCount() = count
    }
}
