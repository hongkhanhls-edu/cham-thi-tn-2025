package com.chamthi.tn2025.ui

import android.app.Dialog
import android.content.ClipData
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.widget.Button
import android.widget.CheckBox
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.chamthi.tn2025.R
import com.chamthi.tn2025.data.db.GradedStudent
import com.chamthi.tn2025.data.db.QuizDatabaseHelper
import com.chamthi.tn2025.data.excel.ExcelExporter
import com.chamthi.tn2025.util.AppLogger
import java.io.File
import java.text.SimpleDateFormat
import java.util.ArrayList
import java.util.Date
import java.util.Locale

class GradedListActivity : AppCompatActivity() {

    private lateinit var dbHelper: QuizDatabaseHelper
    private var quizId: String = ""
    private lateinit var recyclerView: RecyclerView
    private lateinit var tvEmpty: TextView
    private lateinit var layoutImageShareControls: LinearLayout
    private lateinit var btnSelectAllImages: Button
    private lateinit var btnShareSelectedImages: Button

    private var currentList: List<GradedStudent> = emptyList()
    private val selectedIds = mutableSetOf<String>()
    private var adapter: GradedAdapter? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_graded_list)

        dbHelper = QuizDatabaseHelper(this)
        quizId = intent.getStringExtra("EXTRA_QUIZ_ID") ?: ""
        val quiz = dbHelper.getQuizById(quizId)
        title = if (quiz != null) "Bài đã chấm: ${quiz.name}" else "Danh sách bài đã chấm"

        recyclerView = findViewById(R.id.recyclerGraded)
        tvEmpty = findViewById(R.id.tvEmptyGraded)
        layoutImageShareControls = findViewById(R.id.layoutImageShareControls)
        btnSelectAllImages = findViewById(R.id.btnSelectAllImages)
        btnShareSelectedImages = findViewById(R.id.btnShareSelectedImages)

        recyclerView.layoutManager = LinearLayoutManager(this)

        findViewById<Button>(R.id.btnShareExcel).setOnClickListener {
            val q = dbHelper.getQuizById(quizId)
            if (q == null) {
                Toast.makeText(this, "Không tìm thấy thông tin bài thi!", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val list = dbHelper.getGradedStudents(quizId)
            ExcelExporter.exportAndShareQuizResults(this, q, list)
        }

        btnSelectAllImages.setOnClickListener {
            if (currentList.isEmpty()) return@setOnClickListener
            if (selectedIds.size == currentList.size) {
                selectedIds.clear()
            } else {
                selectedIds.clear()
                currentList.forEach { selectedIds.add(it.id) }
            }
            updateSelectionUi()
            adapter?.notifyDataSetChanged()
        }

        btnShareSelectedImages.setOnClickListener {
            if (currentList.isEmpty()) {
                Toast.makeText(this, "Chưa có ảnh bài chấm nào để chia sẻ!", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val selectedItems = currentList.filter { selectedIds.contains(it.id) }
            if (selectedItems.isNotEmpty()) {
                promptAndShareImages(selectedItems)
            } else {
                AlertDialog.Builder(this)
                    .setTitle("Chia sẻ ảnh bài chấm qua Zalo")
                    .setMessage("Bạn chưa tích chọn bài nào ở danh sách bên dưới.\n\nBạn có muốn chia sẻ TẤT CẢ ${currentList.size} ảnh bài đã chấm lên Zalo luôn không?")
                    .setPositiveButton("📤 Chia sẻ tất cả (${currentList.size} ảnh)") { _, _ ->
                        promptAndShareImages(currentList)
                    }
                    .setNegativeButton("Để tôi tích chọn", null)
                    .show()
            }
        }

        loadGradedStudents()
    }

    private fun updateSelectionUi() {
        val count = selectedIds.size
        if (currentList.isNotEmpty() && count == currentList.size) {
            btnSelectAllImages.text = "⬜ Bỏ chọn (${count})"
        } else {
            btnSelectAllImages.text = "☑️ Chọn tất cả (${currentList.size})"
        }

        if (count > 0) {
            btnShareSelectedImages.text = "📤 Chia sẻ $count ảnh đã chọn (Zalo)"
        } else {
            btnShareSelectedImages.text = "📤 Chia sẻ ảnh bài chấm (Zalo)"
        }
    }

    private fun getRawCounterpartFile(gradedFile: File): File {
        return QuizDatabaseHelper.getRawCounterpartFile(gradedFile)
    }

    private fun promptAndShareImages(items: List<GradedStudent>) {
        val hasAnyRaw = items.any {
            val gf = File(it.imagePath)
            val rf = getRawCounterpartFile(gf)
            rf.exists() && rf.length() > 0
        }

        if (!hasAnyRaw) {
            executeShareImages(items, preferRaw = false)
            return
        }

        val options = arrayOf(
            "🖼️ Ảnh đã chấm (có khoanh đáp án & điểm)",
            "📄 Ảnh phiếu gốc chưa khoanh (dùng để gửi kiểm tra mẫu)"
        )
        AlertDialog.Builder(this)
            .setTitle("Chọn loại ảnh muốn chia sẻ (${items.size} bài)")
            .setItems(options) { _, which ->
                val preferRaw = (which == 1)
                executeShareImages(items, preferRaw = preferRaw)
            }
            .setNegativeButton("Hủy", null)
            .show()
    }

    private fun executeShareImages(items: List<GradedStudent>, preferRaw: Boolean) {
        try {
            val uris = ArrayList<Uri>()
            for (item in items) {
                val gradedFile = File(item.imagePath)
                val rawFile = getRawCounterpartFile(gradedFile)
                val targetFile = if (preferRaw && rawFile.exists() && rawFile.length() > 0) {
                    rawFile
                } else {
                    gradedFile
                }

                if (targetFile.exists() && targetFile.length() > 0) {
                    val uri = FileProvider.getUriForFile(
                        this,
                        "${packageName}.fileprovider",
                        targetFile
                    )
                    uris.add(uri)
                }
            }

            if (uris.isEmpty()) {
                Toast.makeText(this, "Không tìm thấy file ảnh trên máy!", Toast.LENGTH_SHORT).show()
                return
            }

            val shareIntent = if (uris.size == 1) {
                Intent(Intent.ACTION_SEND).apply {
                    type = "image/jpeg"
                    putExtra(Intent.EXTRA_STREAM, uris[0])
                    clipData = ClipData.newRawUri("", uris[0])
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            } else {
                Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                    type = "image/jpeg"
                    putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                    val clip = ClipData.newRawUri("", uris[0])
                    for (i in 1 until uris.size) {
                        clip.addItem(ClipData.Item(uris[i]))
                    }
                    clipData = clip
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            }

            val chooser = Intent.createChooser(
                shareIntent,
                "Chia sẻ ${uris.size} ảnh bài chấm (Zalo, Drive, Gmail...)"
            )
            startActivity(chooser)
        } catch (e: Exception) {
            AppLogger.logError("Lỗi chia sẻ ảnh bài chấm", e)
            Toast.makeText(this, "Lỗi chia sẻ ảnh: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun loadGradedStudents() {
        currentList = dbHelper.getGradedStudents(quizId)
        selectedIds.retainAll(currentList.map { it.id }.toSet())

        if (currentList.isEmpty()) {
            tvEmpty.visibility = View.VISIBLE
            recyclerView.visibility = View.GONE
            layoutImageShareControls.visibility = View.GONE
        } else {
            tvEmpty.visibility = View.GONE
            recyclerView.visibility = View.VISIBLE
            layoutImageShareControls.visibility = View.VISIBLE
            adapter = GradedAdapter(currentList)
            recyclerView.adapter = adapter
            updateSelectionUi()
        }
    }

    private fun showFullGradedPaperDialog(item: GradedStudent) {
        val imgFile = File(item.imagePath)
        if (!imgFile.exists()) {
            Toast.makeText(this, "Không tìm thấy file ảnh bài chấm!", Toast.LENGTH_SHORT).show()
            return
        }
        val bmp = BitmapFactory.decodeFile(imgFile.absolutePath) ?: return

        val dialog = Dialog(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#121212"))
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        val tvHeader = TextView(this).apply {
            text = String.format(
                Locale.US,
                "Mã đề: %s  |  Tổng điểm: %.2f đ (P1: %.2f, P2: %.2f, P3: %.2f)",
                item.keyCode,
                item.totalScore,
                item.scorePart1,
                item.scorePart2,
                item.scorePart3
            )
            setTextColor(Color.WHITE)
            textSize = 14f
            gravity = Gravity.CENTER
            setPadding(24, 24, 24, 16)
        }
        root.addView(tvHeader)

        val ivFull = ImageView(this).apply {
            setImageBitmap(bmp)
            scaleType = ImageView.ScaleType.FIT_CENTER
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        }
        root.addView(ivFull)

        val bottomBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(16, 16, 16, 28)
        }

        val btnShareOne = Button(this).apply {
            text = "📤 Chia sẻ (Zalo)"
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.parseColor("#1E88E5"))
            setPadding(28, 16, 28, 16)
            setOnClickListener {
                promptAndShareImages(listOf(item))
            }
        }

        val spacer1 = View(this).apply {
            layoutParams = LinearLayout.LayoutParams(16, 1)
        }

        val btnDelete = Button(this).apply {
            text = "🗑️ Xóa"
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.parseColor("#757575"))
            setPadding(28, 16, 28, 16)
            setOnClickListener {
                AlertDialog.Builder(this@GradedListActivity)
                    .setTitle("Xóa bài chấm?")
                    .setMessage("Bạn có chắc muốn xóa bài chấm Mã đề ${item.keyCode} (${item.totalScore} đ) không?")
                    .setPositiveButton("Xóa") { _, _ ->
                        dbHelper.deleteGradedStudent(item.id)
                        try {
                            val rawFile = getRawCounterpartFile(imgFile)
                            if (rawFile.exists()) rawFile.delete()
                            imgFile.delete()
                        } catch (_: Exception) {}
                        dialog.dismiss()
                        loadGradedStudents()
                    }
                    .setNegativeButton("Hủy", null)
                    .show()
            }
        }

        val spacer2 = View(this).apply {
            layoutParams = LinearLayout.LayoutParams(16, 1)
        }

        val btnClose = Button(this).apply {
            text = "✕ ĐÓNG"
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.parseColor("#E53935"))
            setPadding(36, 16, 36, 16)
            setOnClickListener { dialog.dismiss() }
        }

        bottomBar.addView(btnShareOne)
        bottomBar.addView(spacer1)
        bottomBar.addView(btnDelete)
        bottomBar.addView(spacer2)
        bottomBar.addView(btnClose)
        root.addView(bottomBar)

        dialog.setContentView(root)
        dialog.show()
    }

    inner class GradedAdapter(private val items: List<GradedStudent>) :
        RecyclerView.Adapter<GradedAdapter.ViewHolder>() {

        private val sdf = SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale.getDefault())

        inner class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
            val cbSelect: CheckBox = view.findViewById(R.id.cbSelectStudent)
            val ivHeaderThumb: ImageView = view.findViewById(R.id.ivHeaderThumb)
            val tvCode: TextView = view.findViewById(R.id.tvStudentCode)
            val tvDetails: TextView = view.findViewById(R.id.tvStudentDetails)
            val tvTime: TextView = view.findViewById(R.id.tvTimestamp)
            val tvTotal: TextView = view.findViewById(R.id.tvTotalScore)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val view = LayoutInflater.from(parent.context)
                .inflate(R.layout.item_graded_student, parent, false)
            return ViewHolder(view)
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            val item = items[position]
            val sbdPart = if (item.studentCode.isNotEmpty() && item.studentCode != "?" && item.studentCode != "Rọc phách") {
                "SBD: ${item.studentCode}  |  "
            } else {
                ""
            }
            holder.tvCode.text = "${sbdPart}Mã đề: ${item.keyCode}"
            holder.tvDetails.text = String.format(
                Locale.US,
                "Điểm: %.2f  (P1: %.2f | P2: %.2f | P3: %.2f)",
                item.totalScore,
                item.scorePart1,
                item.scorePart2,
                item.scorePart3
            )
            holder.tvTime.text = "${sdf.format(Date(item.timestamp))}  •  Chạm xem ảnh / Tích ô để chia sẻ"
            holder.tvTotal.text = String.format(Locale.US, "%.2f", item.totalScore)

            holder.cbSelect.setOnCheckedChangeListener(null)
            holder.cbSelect.isChecked = selectedIds.contains(item.id)
            holder.cbSelect.setOnCheckedChangeListener { _, isChecked ->
                if (isChecked) {
                    selectedIds.add(item.id)
                } else {
                    selectedIds.remove(item.id)
                }
                updateSelectionUi()
            }

            // Cắt phần Họ tên & Lớp trên đầu phiếu giống QM2025 v1.5.8 (dùng inSampleSize=2 tiết kiệm RAM)
            val imgFile = File(item.imagePath)
            if (imgFile.exists()) {
                try {
                    val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
                    val fullBmp = BitmapFactory.decodeFile(imgFile.absolutePath, opts)
                    if (fullBmp != null) {
                        val cropX = (fullBmp.width * 0.03).toInt()
                        val cropY = (fullBmp.height * 0.13).toInt()
                        val cropW = (fullBmp.width * 0.65).toInt().coerceAtMost(fullBmp.width - cropX)
                        val cropH = (fullBmp.height * 0.14).toInt().coerceAtMost(fullBmp.height - cropY)
                        if (cropW > 20 && cropH > 20) {
                            val headerBmp = Bitmap.createBitmap(fullBmp, cropX, cropY, cropW, cropH)
                            holder.ivHeaderThumb.setImageBitmap(headerBmp)
                            holder.ivHeaderThumb.visibility = View.VISIBLE
                        } else {
                            holder.ivHeaderThumb.visibility = View.GONE
                        }
                        fullBmp.recycle()
                    } else {
                        holder.ivHeaderThumb.visibility = View.GONE
                    }
                } catch (_: Exception) {
                    holder.ivHeaderThumb.visibility = View.GONE
                }
            } else {
                holder.ivHeaderThumb.visibility = View.GONE
            }

            holder.itemView.setOnClickListener {
                showFullGradedPaperDialog(item)
            }

            holder.itemView.setOnLongClickListener {
                val newState = !selectedIds.contains(item.id)
                if (newState) selectedIds.add(item.id) else selectedIds.remove(item.id)
                holder.cbSelect.isChecked = newState
                updateSelectionUi()
                true
            }
        }

        override fun getItemCount() = items.size
    }
}
