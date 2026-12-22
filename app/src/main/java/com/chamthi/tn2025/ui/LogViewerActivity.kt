package com.chamthi.tn2025.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import com.chamthi.tn2025.R
import com.chamthi.tn2025.util.AppLogger

class LogViewerActivity : AppCompatActivity() {

    private lateinit var tvLog: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_log_viewer)

        tvLog = findViewById(R.id.tvLogContent)
        refreshLog()

        findViewById<Button>(R.id.btnCopyLog).setOnClickListener {
            val content = tvLog.text.toString()
            val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText("Nhật Ký Chấm Thi", content))
            Toast.makeText(this, "✅ Đã sao chép toàn bộ nhật ký vào bộ nhớ tạm!", Toast.LENGTH_SHORT).show()
        }

        findViewById<Button>(R.id.btnShareLog).setOnClickListener {
            shareLogs()
        }

        findViewById<Button>(R.id.btnClearLog).setOnClickListener {
            AppLogger.clearLogs()
            refreshLog()
            Toast.makeText(this, "Đã xóa nhật ký", Toast.LENGTH_SHORT).show()
        }
    }

    private fun refreshLog() {
        val logs = AppLogger.getAllLogs()
        tvLog.text = logs.ifEmpty { "(Nhật ký hiện đang trống)" }
    }

    private fun shareLogs() {
        try {
            val content = AppLogger.getAllLogs()
            val logFile = AppLogger.getLogFile()

            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "Nhật ký hệ thống - App Chấm Thi")
                putExtra(Intent.EXTRA_TEXT, content)
                if (logFile != null && logFile.exists()) {
                    val uri: Uri = FileProvider.getUriForFile(
                        this@LogViewerActivity,
                        "${packageName}.fileprovider",
                        logFile
                    )
                    putExtra(Intent.EXTRA_STREAM, uri)
                    clipData = android.content.ClipData.newUri(contentResolver, "log", uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            }
            startActivity(Intent.createChooser(intent, "Gửi nhật ký qua Zalo / Mail / Ứng dụng khác"))
        } catch (e: Exception) {
            Toast.makeText(this, "Lỗi chia sẻ: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }
}
