package com.chamthi.tn2025.ui

import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.util.TypedValue
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.chamthi.tn2025.R
import com.chamthi.tn2025.data.db.Quiz
import com.chamthi.tn2025.data.db.QuizDatabaseHelper

class MainActivity : AppCompatActivity() {

    private lateinit var dbHelper: QuizDatabaseHelper
    private lateinit var recyclerView: RecyclerView
    private lateinit var tvEmpty: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        dbHelper = QuizDatabaseHelper(this)

        recyclerView = findViewById(R.id.recyclerQuizzes)
        tvEmpty = findViewById(R.id.tvEmptyQuizzes)
        recyclerView.layoutManager = LinearLayoutManager(this)

        findViewById<Button>(R.id.btnViewLogs).setOnClickListener {
            val intent = Intent(this, LogViewerActivity::class.java)
            startActivity(intent)
        }

        findViewById<Button>(R.id.btnCreateNewQuiz).setOnClickListener {
            val intent = Intent(this, NewQuizActivity::class.java)
            startActivity(intent)
        }

        findViewById<Button>(R.id.btnUserGuide).setOnClickListener {
            showUserGuideDialog()
        }
    }

    private fun showUserGuideDialog() {
        val density = resources.displayMetrics.density
        val pad = (16 * density).toInt()
        val itemPad = (14 * density).toInt()
        val marginB = (10 * density).toInt()

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad / 2)
        }

        fun createGuideItem(text: String, textColor: String, bgColor: String, onClick: () -> Unit): TextView {
            return TextView(this).apply {
                this.text = text
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(Color.parseColor(textColor))
                setBackgroundColor(Color.parseColor(bgColor))
                setPadding(itemPad, itemPad, itemPad, itemPad)
                val lp = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
                lp.bottomMargin = marginB
                layoutParams = lp
                setOnClickListener { onClick() }
            }
        }

        // Dòng 1: Liên hệ Zalo tác giả Hồng Khánh
        container.addView(
            createGuideItem(
                text = "💬 Liên hệ Zalo tác giả Hồng Khánh:\n0396 888 984",
                textColor = "#0D47A1",
                bgColor = "#E3F2FD"
            ) {
                openUrlSafely("https://zalo.me/0396888984")
            }
        )

        // Dòng 2: Link video hướng dẫn sử dụng app chấm thi
        container.addView(
            createGuideItem(
                text = "▶️ Video hướng dẫn sử dụng App Chấm Thi",
                textColor = "#B71C1C",
                bgColor = "#FFEBEE"
            ) {
                openUrlSafely("https://www.youtube.com/watch?v=1HmDElzmPv4")
            }
        )

        // Dòng 3: Link video app ký sổ đầu bài
        container.addView(
            createGuideItem(
                text = "▶️ Video giới thiệu App Ký Sổ Đầu Bài",
                textColor = "#1B5E20",
                bgColor = "#E8F5E9"
            ) {
                openUrlSafely("https://www.youtube.com/watch?v=JeAv-ix6WqM&t=46s")
            }
        )

        AlertDialog.Builder(this)
            .setTitle("📖 Hướng dẫn sử dụng")
            .setView(container)
            .setPositiveButton("Đóng", null)
            .show()
    }

    private fun openUrlSafely(url: String) {
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            startActivity(intent)
        } catch (e: Exception) {
            Toast.makeText(this, "Không thể mở liên kết: $url", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onResume() {
        super.onResume()
        loadQuizzes()
    }

    private fun loadQuizzes() {
        val list = dbHelper.getAllQuizzes()
        if (list.isEmpty()) {
            tvEmpty.visibility = View.VISIBLE
            recyclerView.visibility = View.GONE
        } else {
            tvEmpty.visibility = View.GONE
            recyclerView.visibility = View.VISIBLE
            recyclerView.adapter = QuizAdapter(list)
        }
    }

    inner class QuizAdapter(private val items: List<Quiz>) : RecyclerView.Adapter<QuizAdapter.ViewHolder>() {

        inner class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
            val tvTitle: TextView = view.findViewById(R.id.tvCardTitle)
            val tvDate: TextView = view.findViewById(R.id.tvCardDate)
            val tvSubtitle: TextView = view.findViewById(R.id.tvCardSubtitle)
            val btnOpen: Button = view.findViewById(R.id.btnOpenQuiz)
            val btnEdit: Button = view.findViewById(R.id.btnEditQuiz)
            val btnCopy: Button = view.findViewById(R.id.btnCopyQuiz)
            val btnDelete: Button = view.findViewById(R.id.btnDeleteQuiz)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val view = LayoutInflater.from(parent.context).inflate(R.layout.item_quiz_card, parent, false)
            return ViewHolder(view)
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            val quiz = items[position]
            holder.tvTitle.text = quiz.name
            holder.tvDate.text = quiz.createdAt
            val parts = mutableListOf<String>()
            if (quiz.numPart1 > 0) parts.add("P1: ${quiz.numPart1} câu (${quiz.scorePerPart1}đ)")
            if (quiz.numPart2 > 0) parts.add("P2: ${quiz.numPart2} câu")
            if (quiz.numPart3 > 0) parts.add("P3: ${quiz.numPart3} câu")
            val sbdText = if (quiz.hasStdCode) "BẬT" else "TẮT (Rọc phách)"
            val template = com.chamthi.tn2025.core.template.TemplateRegistry.getTemplate(quiz.templateId.ifEmpty { "QM_2025_A4" })
            val partsStr = if (parts.isEmpty()) "Không có câu hỏi" else parts.joinToString(" | ")
            holder.tvSubtitle.text = "Mẫu: ${template.name}\n$partsStr | SBD: $sbdText"

            holder.btnOpen.setOnClickListener {
                val intent = Intent(this@MainActivity, QuizDetailActivity::class.java)
                intent.putExtra("EXTRA_QUIZ_ID", quiz.id)
                startActivity(intent)
            }

            holder.btnEdit.setOnClickListener {
                val intent = Intent(this@MainActivity, NewQuizActivity::class.java)
                intent.putExtra("EXTRA_EDIT_QUIZ_ID", quiz.id)
                startActivity(intent)
            }

            holder.btnCopy.setOnClickListener {
                val intent = Intent(this@MainActivity, NewQuizActivity::class.java)
                intent.putExtra("EXTRA_COPY_FROM_QUIZ_ID", quiz.id)
                startActivity(intent)
            }

            holder.btnDelete.setOnClickListener {
                AlertDialog.Builder(this@MainActivity)
                    .setTitle("Xóa bài chấm")
                    .setMessage("Bạn có chắc chắn muốn xóa bài '${quiz.name}' và toàn bộ kết quả đã chấm?")
                    .setPositiveButton("Xóa") { _, _ ->
                        dbHelper.deleteQuiz(quiz.id)
                        loadQuizzes()
                    }
                    .setNegativeButton("Hủy", null)
                    .show()
            }
        }

        override fun getItemCount() = items.size
    }
}
