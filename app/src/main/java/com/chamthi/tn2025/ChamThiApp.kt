package com.chamthi.tn2025

import android.app.Application
import com.chamthi.tn2025.util.AppLogger
import com.chamthi.tn2025.util.CrashHandler
import org.opencv.android.OpenCVLoader

class ChamThiApp : Application() {

    override fun onCreate() {
        super.onCreate()

        // 1. Khởi tạo bộ ghi nhật ký và bắt lỗi hệ thống (Crash Handler)
        AppLogger.init(this)
        CrashHandler.init(this)

        // 2. Khởi tạo OpenCV Native Library
        try {
            System.loadLibrary("opencv_java4")
            AppLogger.log("✅ Nạp native library libopencv_java4.so thành công!")
        } catch (e: Throwable) {
            AppLogger.logError("Cảnh báo: Không thể load trực tiếp opencv_java4, thử initDebug...", e)
            try {
                if (OpenCVLoader.initDebug()) {
                    AppLogger.log("✅ OpenCVLoader.initDebug() thành công!")
                } else {
                    AppLogger.logError("❌ OpenCVLoader.initDebug() trả về false!")
                }
            } catch (e2: Throwable) {
                AppLogger.logError("❌ Thất bại hoàn toàn khi khởi tạo OpenCV", e2)
            }
        }
    }
}
