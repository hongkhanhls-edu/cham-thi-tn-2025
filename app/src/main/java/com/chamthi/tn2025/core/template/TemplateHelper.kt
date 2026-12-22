package com.chamthi.tn2025.core.template

import android.app.Dialog
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import android.os.Environment
import android.view.Gravity
import android.view.ViewGroup
import android.view.Window
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.FileProvider
import com.chamthi.tn2025.util.AppLogger
import java.io.File
import java.io.FileOutputStream

object TemplateHelper {

    /**
     * Mở hộp thoại phóng to xem ảnh mẫu phiếu chuẩn.
     */
    fun showTemplatePreviewDialog(context: Context, templateId: String, templateName: String) {
        val assetPath = "templates/${templateId}.png"
        val bitmap = try {
            val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
            context.assets.open(assetPath).use { BitmapFactory.decodeStream(it, null, opts) }
        } catch (e: Exception) {
            AppLogger.log("Lỗi mở ảnh mẫu phiếu $assetPath: ${e.message}")
            null
        }

        if (bitmap == null) {
            Toast.makeText(context, "Chưa có ảnh xem trước cho mẫu này!", Toast.LENGTH_SHORT).show()
            return
        }

        val dialog = Dialog(context, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#121212"))
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        // Header bar
        val header = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(24, 24, 24, 24)
            setBackgroundColor(Color.parseColor("#1F1F1F"))
        }

        val tvTitle = TextView(context).apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f)
            text = "📄 Mẫu: $templateName"
            setTextColor(Color.WHITE)
            textSize = 15f
        }

        val btnSharePdf = Button(context).apply {
            text = "🖨️ Tải / In PDF"
            textSize = 12f
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.parseColor("#00897B"))
            setOnClickListener {
                exportAndShareTemplatePdf(context, templateId, templateName)
            }
        }

        val btnClose = Button(context).apply {
            text = "✕ Đóng"
            textSize = 12f
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.parseColor("#424242"))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { marginStart = 16 }
            setOnClickListener { dialog.dismiss() }
        }

        header.addView(tvTitle)
        header.addView(btnSharePdf)
        header.addView(btnClose)
        root.addView(header)

        // Scrollable ImageView
        val scrollView = ScrollView(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1.0f
            )
        }

        val imageView = ImageView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            adjustViewBounds = true
            setImageBitmap(bitmap)
        }

        scrollView.addView(imageView)
        root.addView(scrollView)

        dialog.setContentView(root)
        dialog.show()
    }

    /**
     * Xuất và chia sẻ file PDF của mẫu phiếu để in ấn trực tiếp hoặc gửi qua Zalo / máy tính.
     */
    fun exportAndShareTemplatePdf(context: Context, templateId: String, templateName: String) {
        if (templateId == "PHIEU_TN_12_HOA_BINH") {
            val options = arrayOf(
                "🌸 Bản Màu Hồng (Chuẩn gốc)",
                "⚫ Bản Đen Trắng (Tiết kiệm mực / Photo)"
            )
            android.app.AlertDialog.Builder(context)
                .setTitle("Chọn bản PDF muốn tải / in")
                .setItems(options) { _, which ->
                    if (which == 0) {
                        doExportAndSharePdf(context, "templates/PHIEU_TN_12_HOA_BINH.pdf", "${templateName} (Mau Hong)")
                    } else {
                        doExportAndSharePdf(context, "templates/PHIEU_TN_12_HOA_BINH_BW.pdf", "${templateName} (Den Trang)")
                    }
                }
                .setNegativeButton("Hủy", null)
                .show()
            return
        }
        doExportAndSharePdf(context, "templates/${templateId}.pdf", templateName)
    }

    private fun doExportAndSharePdf(context: Context, assetPath: String, templateName: String) {
        val safeName = templateName.replace(Regex("[\\\\/:*?\"<>|]"), "_").replace(" ", "_")
        val fileName = "MauPhieu_${safeName}.pdf"

        try {
            val exportDir = context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS)
                ?: context.getExternalFilesDir(null)
                ?: context.filesDir
            if (!exportDir.exists()) exportDir.mkdirs()
            val shareFile = File(exportDir, fileName)

            // Copy file từ Assets ra bộ nhớ ngoài ứng dụng
            context.assets.open(assetPath).use { input ->
                FileOutputStream(shareFile).use { output ->
                    input.copyTo(output)
                }
            }

            // Copy vào Downloads chung của điện thoại (hỗ trợ MediaStore trên Android 10+)
            val savedInDownloads = AppLogger.saveFileToDownloads(context, shareFile, fileName, "application/pdf") != null

            // Mở bảng chia sẻ của Android
            val fileUri: Uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                shareFile
            )

            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, fileUri)
                putExtra(Intent.EXTRA_SUBJECT, "Mẫu phiếu chấm: $templateName")
                val textMsg = StringBuilder()
                textMsg.append("📄 Mẫu phiếu trắc nghiệm: $templateName\n")
                textMsg.append("🖨️ File PDF chuẩn khổ A4 để in hoặc photo cho học sinh dùng thi.\n")
                if (savedInDownloads) {
                    textMsg.append("💾 File cũng đã được lưu tại thư mục 'Tải về' (Downloads) của máy.\n")
                }
                putExtra(Intent.EXTRA_TEXT, textMsg.toString())
                clipData = android.content.ClipData.newUri(context.contentResolver, "pdf", fileUri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }

            val chooser = Intent.createChooser(shareIntent, "In hoặc Chia sẻ phiếu PDF (Zalo, Drive, In...)")
            if (context !is android.app.Activity) chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(chooser)

            val msg = if (savedInDownloads) {
                "📤 Đang mở chia sẻ PDF (Zalo, Máy in, Drive...)\n💾 Đã lưu vào mục Tải về (Downloads): $fileName"
            } else {
                "📤 Đang mở chia sẻ file PDF (Zalo, Máy in...)"
            }
            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()

        } catch (e: Exception) {
            AppLogger.logError("Lỗi xuất file PDF mẫu phiếu $assetPath", e)
            Toast.makeText(context, "❌ Chưa có file PDF cho mẫu này hoặc lỗi sao chép!", Toast.LENGTH_SHORT).show()
        }
    }
}
