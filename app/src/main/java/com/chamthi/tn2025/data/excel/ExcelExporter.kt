package com.chamthi.tn2025.data.excel

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.widget.Toast
import androidx.core.content.FileProvider
import com.chamthi.tn2025.data.db.GradedStudent
import com.chamthi.tn2025.data.db.Quiz
import com.chamthi.tn2025.util.AppLogger
import java.io.File
import java.io.FileOutputStream

object ExcelExporter {

    private fun csvEscape(value: String): String {
        return if (value.contains(',') || value.contains('"') || value.contains('\n')) {
            "\"" + value.replace("\"", "\"\"") + "\""
        } else {
            value
        }
    }

    /**
     * Xuất bảng điểm ra file CSV tương thích 100% Microsoft Excel (có UTF-8 BOM tiếng Việt chuẩn),
     * đồng thời lưu vào thư mục Downloads của điện thoại (MediaStore trên Android 10+) và mở bảng chọn chia sẻ (Zalo, Gmail, Drive...).
     */
    fun exportAndShareQuizResults(context: Context, quiz: Quiz, gradedList: List<GradedStudent>) {
        if (gradedList.isEmpty()) {
            Toast.makeText(context, "⚠️ Chưa có bài thi nào được chấm để xuất bảng điểm!", Toast.LENGTH_SHORT).show()
            return
        }

        try {
            val safeName = quiz.name.replace(Regex("[\\\\/:*?\"<>|]"), "_").replace(" ", "_")
            val fileName = "BangDiem_${safeName}.csv"

            // 1. Lưu file vào bộ nhớ chia sẻ của ứng dụng (hỗ trợ FileProvider trên Android 8 - 15)
            val exportDir = context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS)
                ?: context.getExternalFilesDir(null)
                ?: context.filesDir
            if (!exportDir.exists()) exportDir.mkdirs()
            val shareFile = File(exportDir, fileName)

            FileOutputStream(shareFile).bufferedWriter(Charsets.UTF_8).use { writer ->
                // Ghi BOM UTF-8 (\uFEFF) để Microsoft Excel hiển thị đúng tiếng Việt có dấu
                writer.write("\uFEFF")
                writer.write("STT,Số Báo Danh,Mã Đề,Điểm Phần I,Điểm Phần II,Điểm Phần III,Tổng Điểm,Thời Gian Chấm\n")

                val timeFormat = java.text.SimpleDateFormat("dd/MM/yyyy HH:mm:ss", java.util.Locale.getDefault())
                gradedList.forEachIndexed { index, student ->
                    val sbd = if (student.studentCode.isNotEmpty()) student.studentCode else "(Rọc phách)"
                    val timeStr = timeFormat.format(java.util.Date(student.timestamp))
                    val line = "${index + 1},${csvEscape(sbd)},${csvEscape(student.keyCode)},${student.scorePart1},${student.scorePart2},${student.scorePart3},${student.totalScore},${csvEscape(timeStr)}\n"
                    writer.write(line)
                }
                writer.flush()
            }

            // 2. Lưu thêm 1 bản trực tiếp vào thư mục Downloads của điện thoại (MediaStore trên API 29+)
            val savedInDownloads = AppLogger.saveFileToDownloads(context, shareFile, fileName, "text/csv") != null

            // 3. Mở hộp thoại Chia sẻ hệ thống (Zalo, Gmail, Drive, Telegram, Cloud...)
            val fileUri: Uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                shareFile
            )

            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/csv"
                putExtra(Intent.EXTRA_STREAM, fileUri)
                putExtra(Intent.EXTRA_SUBJECT, "Bảng điểm: ${quiz.name}")
                val infoText = StringBuilder()
                infoText.append("📊 Bảng điểm: ${quiz.name}\n")
                infoText.append("📝 Tổng số bài đã chấm: ${gradedList.size}\n")
                if (savedInDownloads) {
                    infoText.append("💾 File cũng đã được lưu tại thư mục 'Tải về' (Downloads) của máy.\n")
                }
                putExtra(Intent.EXTRA_TEXT, infoText.toString())
                clipData = android.content.ClipData.newUri(context.contentResolver, "csv", fileUri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }

            val chooser = Intent.createChooser(shareIntent, "Chia sẻ bảng điểm (Zalo, Gmail, Drive...)")
            if (context !is android.app.Activity) chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(chooser)

            val msg = if (savedInDownloads) {
                "📤 Đang mở chia sẻ Zalo, Drive...\n💾 Đã lưu 1 bản vào mục Tải về (Downloads): $fileName"
            } else {
                "📤 Đang mở chia sẻ bảng điểm (Zalo, Drive, Gmail...)"
            }
            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()

        } catch (e: Exception) {
            AppLogger.logError("Lỗi xuất & chia sẻ bảng điểm", e)
            Toast.makeText(context, "❌ Lỗi xuất file: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    /**
     * Xuất và chia sẻ file mẫu đáp án chuẩn ra Zalo / máy tính.
     */
    fun exportAndShareSampleTemplate(context: Context) {
        try {
            val fileName = "Mau_Dap_An_Chuan.csv"
            val exportDir = context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS)
                ?: context.getExternalFilesDir(null)
                ?: context.filesDir
            if (!exportDir.exists()) exportDir.mkdirs()
            val shareFile = File(exportDir, fileName)

            FileOutputStream(shareFile).use { fos ->
                fos.write(ExcelAnswerParser.getSampleCsvContent().toByteArray(Charsets.UTF_8))
                fos.flush()
            }

            val savedInDownloads = AppLogger.saveFileToDownloads(context, shareFile, fileName, "text/csv") != null

            val fileUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                shareFile
            )

            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/csv"
                putExtra(Intent.EXTRA_STREAM, fileUri)
                putExtra(Intent.EXTRA_SUBJECT, "Mẫu Đáp Án Chuẩn (Excel)")
                putExtra(Intent.EXTRA_TEXT, "File mẫu đáp án trắc nghiệm chuẩn để nạp vào phần mềm.")
                clipData = android.content.ClipData.newUri(context.contentResolver, "csv", fileUri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }

            val chooser = Intent.createChooser(shareIntent, "Chia sẻ file mẫu (Zalo, Gmail, Drive...)")
            if (context !is android.app.Activity) chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(chooser)

            val msg = if (savedInDownloads) {
                "📤 Đang mở chia sẻ file mẫu (Zalo, Drive...)\n💾 Đã lưu vào mục Tải về (Downloads)"
            } else {
                "📤 Đang mở chia sẻ file mẫu (Zalo, Drive...)"
            }
            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()

        } catch (e: Exception) {
            AppLogger.logError("Lỗi xuất file mẫu", e)
            Toast.makeText(context, "❌ Lỗi xuất file mẫu: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }
}
