package com.chamthi.tn2025.util

import android.content.Context
import android.os.Build
import android.os.Environment
import android.util.Log
import java.io.File
import java.io.FileOutputStream
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object AppLogger {

    private const val TAG = "ChamThiTN"
    private val memoryLogs = mutableListOf<String>()
    private var logFile: File? = null
    private val dateFormat = SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale.getDefault())

    fun init(context: Context) {
        try {
            val logDir = File(context.getExternalFilesDir(null), "logs")
            if (!logDir.exists()) logDir.mkdirs()
            logFile = File(logDir, "ChamThi_NhatKy.txt")
            log("=== KHỞI ĐỘNG ỨNG DỤNG ===")
            log("Thiết bị: ${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE}, API ${Build.VERSION.SDK_INT})")
        } catch (e: Exception) {
            Log.e(TAG, "Không thể khởi tạo file log: ${e.message}")
        }
    }

    @Synchronized
    fun log(message: String) {
        val time = dateFormat.format(Date())
        val line = "[$time] $message"
        Log.i(TAG, line)
        memoryLogs.add(line)
        if (memoryLogs.size > 500) memoryLogs.removeAt(0)

        writeToFile(line)
    }

    @Synchronized
    fun logError(title: String, throwable: Throwable? = null) {
        val time = dateFormat.format(Date())
        val sb = StringBuilder()
        sb.append("[$time] [LỖI] ").append(title)
        if (throwable != null) {
            val sw = StringWriter()
            val pw = PrintWriter(sw)
            throwable.printStackTrace(pw)
            sb.append("\nChi tiết lỗi:\n").append(sw.toString())
        }
        val line = sb.toString()
        Log.e(TAG, line)
        memoryLogs.add(line)
        if (memoryLogs.size > 500) memoryLogs.removeAt(0)

        writeToFile(line)
    }

    private fun writeToFile(text: String) {
        val file = logFile ?: return
        try {
            if (file.exists() && file.length() > 2 * 1024 * 1024) {
                val backup = File(file.parentFile, "ChamThi_NhatKy_old.txt")
                if (backup.exists()) backup.delete()
                file.renameTo(backup)
            }
            FileOutputStream(file, true).use { fos ->
                fos.write((text + "\n").toByteArray(Charsets.UTF_8))
            }
        } catch (_: Exception) {}
    }

    fun getAllLogs(): String {
        val file = logFile
        return if (file != null && file.exists()) {
            try {
                file.readText(Charsets.UTF_8)
            } catch (e: Exception) {
                memoryLogs.joinToString("\n")
            }
        } else {
            memoryLogs.joinToString("\n")
        }
    }

    fun clearLogs() {
        memoryLogs.clear()
        logFile?.delete()
        log("Đã xóa sạch nhật ký lỗi.")
    }

    fun getLogFile(): File? = logFile

    fun saveFileToDownloads(context: Context, sourceFile: File, displayName: String, mimeType: String): String? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = android.content.ContentValues().apply {
                    put(android.provider.MediaStore.Downloads.DISPLAY_NAME, displayName)
                    put(android.provider.MediaStore.Downloads.MIME_TYPE, mimeType)
                    put(android.provider.MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: return null
                resolver.openOutputStream(uri)?.use { out ->
                    sourceFile.inputStream().use { inp -> inp.copyTo(out) }
                } ?: return null
                "Downloads/$displayName"
            } else {
                val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                if (downloadsDir.exists() || downloadsDir.mkdirs()) {
                    val downloadFile = File(downloadsDir, displayName)
                    sourceFile.copyTo(downloadFile, overwrite = true)
                    downloadFile.absolutePath
                } else null
            }
        } catch (e: Exception) {
            log("Không thể lưu $displayName ra Downloads: ${e.message}")
            null
        }
    }

    fun exportToDownloads(context: Context): String? {
        return try {
            val content = getAllLogs()
            val tempDir = context.getExternalFilesDir(null) ?: context.filesDir
            val tempFile = File(tempDir, "ChamThi_NhatKy_Loi.txt")
            FileOutputStream(tempFile).use { fos ->
                fos.write(content.toByteArray(Charsets.UTF_8))
            }
            saveFileToDownloads(context, tempFile, "ChamThi_NhatKy_Loi.txt", "text/plain")
        } catch (e: Exception) {
            logError("Lỗi xuất nhật ký ra Downloads", e)
            null
        }
    }
}
