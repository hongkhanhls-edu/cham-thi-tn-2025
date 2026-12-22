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
import java.io.File

class CrashReportActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_crash_report)

        val crashInfo = intent.getStringExtra("EXTRA_CRASH_INFO") ?: AppLogger.getAllLogs()
        val tvDetails = findViewById<TextView>(R.id.tvCrashDetails)
        tvDetails.text = crashInfo

        findViewById<Button>(R.id.btnCopyLog).setOnClickListener {
            val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val clip = ClipData.newPlainText("Lỗi Chấm Thi", crashInfo)
            clipboard.setPrimaryClip(clip)
            Toast.makeText(this, "✅ Đã sao chép nội dung lỗi vào bộ nhớ tạm! Bạn có thể dán vào khung chat.", Toast.LENGTH_LONG).show()
        }

        findViewById<Button>(R.id.btnShareZalo).setOnClickListener {
            shareLog(crashInfo)
        }

        findViewById<Button>(R.id.btnSaveLog).setOnClickListener {
            val savedPath = AppLogger.exportToDownloads(this)
            if (savedPath != null) {
                Toast.makeText(this, "💾 Đã lưu file lỗi tại:\n$savedPath", Toast.LENGTH_LONG).show()
            } else {
                Toast.makeText(this, "Không thể lưu vào thư mục Downloads", Toast.LENGTH_SHORT).show()
            }
        }

        findViewById<Button>(R.id.btnRestart).setOnClickListener {
            val intent = Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            }
            startActivity(intent)
            finish()
        }
    }

    private fun shareLog(crashText: String) {
        try {
            val logFile = AppLogger.getLogFile()
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "Báo cáo lỗi App Chấm Thi")
                putExtra(Intent.EXTRA_TEXT, crashText)
                if (logFile != null && logFile.exists()) {
                    val uri: Uri = FileProvider.getUriForFile(
                        this@CrashReportActivity,
                        "${packageName}.fileprovider",
                        logFile
                    )
                    putExtra(Intent.EXTRA_STREAM, uri)
                    clipData = ClipData.newUri(contentResolver, "log", uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            }
            startActivity(Intent.createChooser(shareIntent, "Gửi nhật ký lỗi qua Zalo / Mail / Ứng dụng khác"))
        } catch (e: Exception) {
            Toast.makeText(this, "Lỗi chia sẻ: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }
}
