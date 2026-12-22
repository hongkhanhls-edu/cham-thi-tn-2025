package com.chamthi.tn2025.ui

import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Matrix
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import com.chamthi.tn2025.R
import com.chamthi.tn2025.core.omr.CornerDetector
import com.chamthi.tn2025.core.omr.DetailedScoreResult
import com.chamthi.tn2025.core.omr.ExamScoreCalculator
import com.chamthi.tn2025.core.omr.SheetEngine
import com.chamthi.tn2025.core.omr.SheetScanResult
import com.chamthi.tn2025.core.template.BubbleType
import com.chamthi.tn2025.core.template.ExamConfig
import com.chamthi.tn2025.core.template.TemplateRegistry
import com.chamthi.tn2025.data.db.GradedStudent
import com.chamthi.tn2025.data.db.KeyCode
import com.chamthi.tn2025.data.db.Quiz
import com.chamthi.tn2025.data.db.QuizDatabaseHelper
import com.chamthi.tn2025.util.AppLogger
import org.opencv.android.Utils
import org.opencv.core.Mat
import org.opencv.core.Point
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt

class ScannerActivity : AppCompatActivity() {

    private lateinit var previewView: PreviewView
    private lateinit var cornerOverlayView: CornerSquaresOverlayView
    private lateinit var ivGradedResult: ImageView
    private lateinit var tvGuide: TextView
    private lateinit var progressScanLock: ProgressBar
    private lateinit var tvFrozenSummary: TextView
    private lateinit var btnToggleAutoGrade: Button
    private lateinit var btnCapture: Button
    private lateinit var btnToggleSound: Button
    private lateinit var btnToggleSbd: Button
    private lateinit var btnCloseResult: Button
    private lateinit var btnPauseFromResult: Button
    private lateinit var layoutScanControls: LinearLayout
    private lateinit var layoutResultControls: LinearLayout

    private var camera: Camera? = null
    private var imageCapture: ImageCapture? = null
    private lateinit var cameraExecutor: ExecutorService
    private val mainHandler = Handler(Looper.getMainLooper())

    private lateinit var dbHelper: QuizDatabaseHelper
    private var quizId: String = ""
    private var currentQuiz: Quiz? = null

    @Volatile
    private var isFrozen: Boolean = false

    @Volatile
    private var isProcessing: Boolean = false

    @Volatile
    private var isScanSbdEnabled: Boolean = false

    /**
     * Chế độ Chờ / Căn chỉnh giá đỡ (false khi mới vào màn hình):
     * - Khi false: Chỉ kiểm tra 4 góc, độ phẳng và đọc thử Mã đề rồi báo "OK ✓" để giáo viên chỉnh giá đỡ và xấp giấy, KHÔNG TỰ ĐỘNG CHẤM.
     * - Khi true (sau khi giáo viên bấm [▶️ BẮT ĐẦU CHẤM]): Tự động lấy nét và chấm bài.
     */
    @Volatile
    private var isAutoGradingEnabled: Boolean = false

    @Volatile
    private var isSoundEnabled: Boolean = true

    @Volatile
    private var resumeScanTimestamp: Long = 0L

    // Trạng thái khóa 4 góc & lấy nét đa khung hình (giống cơ chế ổn định + đối chiếu 2 frame liên tiếp của QM2025 v1.5.8)
    private data class CandidateFrame(
        val scanResult: SheetScanResult,
        val matchedKey: KeyCode,
        val effectiveQuizCode: String
    ) {
        fun release() {
            scanResult.canonicalCanvas?.release()
        }
    }

    private sealed class FrameEvalOutcome {
        object NoCorners : FrameEvalOutcome()
        object MissingAnswerKeysInDb : FrameEvalOutcome()
        data class NotFlatOrBlurry(val anchorCount: Int) : FrameEvalOutcome()
        data class MultiFillExamCode(val rawCode: String) : FrameEvalOutcome()
        data class UnreadableExamCode(val partialCode: String) : FrameEvalOutcome()
        data class ExamCodeNotInQuiz(val scannedCode: String, val availableCodes: String) : FrameEvalOutcome()
        data class MultiFillStudentCode(val rawSbd: String, val examCode: String) : FrameEvalOutcome()
        data class IncompleteStudentCode(val partialSbd: String, val examCode: String) : FrameEvalOutcome()
        data class ValidCandidate(val candidate: CandidateFrame) : FrameEvalOutcome()
    }

    private var lockStartTimestamp: Long = 0L
    private var lastFocusTriggerTimestamp: Long = 0L
    private var missedCornerFrames: Int = 0
    private var lastCorners: List<Point>? = null
    private var previousCandidate: CandidateFrame? = null
    private var consecutiveMatchCount: Int = 0
    @Volatile
    private var cachedKeyCodes: List<KeyCode> = emptyList()
    private var manualCaptureRunnable: Runnable? = null
    private var manualPending: Boolean = false

    private fun runOnCamera(block: () -> Unit) {
        if (isDestroyed || isFinishing || cameraExecutor.isShutdown) return
        try {
            cameraExecutor.execute {
                try {
                    block()
                } catch (t: Throwable) {
                    AppLogger.logError("Lỗi luồng camera", t)
                }
            }
        } catch (_: java.util.concurrent.RejectedExecutionException) {
        }
    }

    companion object {
        // Thời gian tối thiểu từ lúc bắt được 4 góc đến khi cho phép chốt kết quả (~1.85 giây để Camera lấy nét AF/AE hoàn tất)
        private const val MIN_LOCK_DURATION_MS = 1850L
        // Thời gian đầu dành riêng cho ống kính Camera lấy nét trước khi bắt đầu chấm thử frame
        private const val AF_SETTLE_DELAY_MS = 650L
        private const val PREFS_NAME = "scanner_prefs"
        private const val KEY_SOUND_ENABLED = "sound_enabled"
    }

    private val autoScanRunnable = object : Runnable {
        override fun run() {
            if (!isFinishing && !isDestroyed) {
                tryAutoScanFromPreview()
                mainHandler.postDelayed(this, 260L)
            }
        }
    }

    private val requestCameraPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted: Boolean ->
        if (isGranted) {
            AppLogger.log("Đã cấp quyền Camera.")
            startCamera()
        } else {
            AppLogger.log("Người dùng từ chối quyền Camera.")
            Toast.makeText(this, "⚠️ Vui lòng cấp quyền Camera để quét chấm bài thi!", Toast.LENGTH_LONG).show()
            finish()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Giữ màn hình điện thoại luôn sáng tuyệt đối trong suốt quá trình căn chỉnh và chấm bài
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContentView(R.layout.activity_scanner)

        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        isSoundEnabled = prefs.getBoolean(KEY_SOUND_ENABLED, true)

        dbHelper = QuizDatabaseHelper(this)
        quizId = intent.getStringExtra("EXTRA_QUIZ_ID") ?: ""
        currentQuiz = dbHelper.getQuizById(quizId)

        title = if (currentQuiz != null) "Chấm bài: ${currentQuiz!!.name}" else "Quét Chấm Phiếu"

        previewView = findViewById(R.id.previewView)
        cornerOverlayView = findViewById(R.id.cornerOverlayView)
        ivGradedResult = findViewById(R.id.ivGradedResult)
        tvGuide = findViewById(R.id.tvGuide)
        progressScanLock = findViewById(R.id.progressScanLock)
        tvFrozenSummary = findViewById(R.id.tvFrozenSummary)
        btnToggleAutoGrade = findViewById(R.id.btnToggleAutoGrade)
        btnCapture = findViewById(R.id.btnCapture)
        btnToggleSound = findViewById(R.id.btnToggleSound)
        btnToggleSbd = findViewById(R.id.btnToggleSbd)
        btnCloseResult = findViewById(R.id.btnCloseResult)
        btnPauseFromResult = findViewById(R.id.btnPauseFromResult)
        layoutScanControls = findViewById(R.id.layoutScanControls)
        layoutResultControls = findViewById(R.id.layoutResultControls)

        val initTpl = TemplateRegistry.getTemplate(currentQuiz?.templateId?.ifEmpty { "QM_2025_A4" } ?: "QM_2025_A4")
        cornerOverlayView.setPaperRatio((initTpl.refWidth / initTpl.refHeight).toFloat())

        syncSbdStateFromQuiz()
        updateSoundButtonUi()
        updateSbdButtonUi()
        updateAutoGradeModeUi()

        cameraExecutor = Executors.newSingleThreadExecutor()

        if (ContextCompat.checkSelfPermission(this, android.Manifest.permission.CAMERA)
            == android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            startCamera()
        } else {
            requestCameraPermissionLauncher.launch(android.Manifest.permission.CAMERA)
        }

        btnToggleAutoGrade.setOnClickListener {
            setAutoGradingMode(!isAutoGradingEnabled)
        }

        btnCapture.setOnClickListener {
            if (!isFrozen && !isProcessing) {
                manualCaptureAndGrade()
            }
        }

        btnToggleSound.setOnClickListener {
            isSoundEnabled = !isSoundEnabled
            prefs.edit().putBoolean(KEY_SOUND_ENABLED, isSoundEnabled).apply()
            updateSoundButtonUi()
            val msg = if (isSoundEnabled) "🔊 Đã BẬT âm báo khi chấm xong" else "🔇 Đã TẮT âm báo khi chấm xong"
            Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
        }

        btnToggleSbd.setOnClickListener {
            toggleSbdMode()
        }

        btnCloseResult.setOnClickListener {
            unfreezeAndResumeScan(switchToAlignmentMode = false)
        }

        btnPauseFromResult.setOnClickListener {
            unfreezeAndResumeScan(switchToAlignmentMode = true)
        }
    }

    override fun onResume() {
        super.onResume()
        currentQuiz = dbHelper.getQuizById(quizId)
        cachedKeyCodes = dbHelper.getKeyCodes(quizId)
        val resumeTpl = TemplateRegistry.getTemplate(currentQuiz?.templateId?.ifEmpty { "QM_2025_A4" } ?: "QM_2025_A4")
        cornerOverlayView.setPaperRatio((resumeTpl.refWidth / resumeTpl.refHeight).toFloat())
        syncSbdStateFromQuiz()
        updateSbdButtonUi()
        if (camera != null && !isFrozen) {
            mainHandler.removeCallbacks(autoScanRunnable)
            mainHandler.postDelayed(autoScanRunnable, 300L)
        }
    }

    override fun onPause() {
        super.onPause()
        mainHandler.removeCallbacks(autoScanRunnable)
        manualCaptureRunnable?.let {
            mainHandler.removeCallbacks(it)
            manualCaptureRunnable = null
        }
        if (manualPending) {
            manualPending = false
            isProcessing = false
            if (::btnCapture.isInitialized) {
                btnCapture.isEnabled = true
            }
        }
    }

    private fun syncSbdStateFromQuiz() {
        val quiz = currentQuiz
        val templateId = quiz?.templateId?.ifEmpty { "QM_2025_A4" } ?: "QM_2025_A4"
        val template = TemplateRegistry.getTemplate(templateId)
        val hasSbdBlock = template.blocks.any { it.bubbleType == BubbleType.STUDENT_ID }

        if (!hasSbdBlock) {
            isScanSbdEnabled = false
        } else {
            isScanSbdEnabled = quiz?.hasStdCode ?: intent.getBooleanExtra("EXTRA_SCAN_SBD", true)
        }
    }

    private fun updateSbdButtonUi() {
        val quiz = currentQuiz
        val templateId = quiz?.templateId?.ifEmpty { "QM_2025_A4" } ?: "QM_2025_A4"
        val template = TemplateRegistry.getTemplate(templateId)
        val hasSbdBlock = template.blocks.any { it.bubbleType == BubbleType.STUDENT_ID }

        if (!hasSbdBlock) {
            btnToggleSbd.isEnabled = false
            btnToggleSbd.text = "SBD: KHÔNG"
            btnToggleSbd.setTextColor(Color.parseColor("#9E9E9E"))
        } else if (isScanSbdEnabled) {
            btnToggleSbd.isEnabled = true
            btnToggleSbd.text = "SBD: BẬT"
            btnToggleSbd.setTextColor(Color.parseColor("#1B5E20"))
        } else {
            btnToggleSbd.isEnabled = true
            btnToggleSbd.text = "SBD: TẮT"
            btnToggleSbd.setTextColor(Color.parseColor("#D32F2F"))
        }
    }

    private fun toggleSbdMode() {
        val quiz = currentQuiz ?: return
        val templateId = quiz.templateId.ifEmpty { "QM_2025_A4" }
        val template = TemplateRegistry.getTemplate(templateId)
        val hasSbdBlock = template.blocks.any { it.bubbleType == BubbleType.STUDENT_ID }

        if (!hasSbdBlock) {
            Toast.makeText(this, "ℹ️ Mẫu phiếu này không có ô Số báo danh (Chế độ Rọc phách)", Toast.LENGTH_SHORT).show()
            return
        }

        isScanSbdEnabled = !isScanSbdEnabled
        val updatedQuiz = quiz.copy(hasStdCode = isScanSbdEnabled)
        currentQuiz = updatedQuiz
        dbHelper.insertQuiz(updatedQuiz)

        updateSbdButtonUi()
        runOnCamera {
            resetLockStateOnWorker(resetUi = false)
        }

        if (isScanSbdEnabled) {
            Toast.makeText(this, "✅ Đã BẬT quét Số báo danh (Kiểm tra đủ SBD)", Toast.LENGTH_SHORT).show()
            setGuideStyle(
                text = "✅ Đã BẬT quét Số báo danh (Kiểm tra đủ SBD)",
                bgHex = "#E8F5E9",
                textHex = "#1B5E20"
            )
        } else {
            Toast.makeText(this, "✅ Đã TẮT quét Số báo danh (Chế độ Rọc phách)", Toast.LENGTH_SHORT).show()
            setGuideStyle(
                text = "✅ Đã TẮT quét Số báo danh (Chế độ Rọc phách - Bỏ qua SBD)",
                bgHex = "#FFF8E1",
                textHex = "#E65100"
            )
        }
    }

    private fun updateSoundButtonUi() {
        if (isSoundEnabled) {
            btnToggleSound.text = "🔊 BẬT"
            btnToggleSound.setTextColor(Color.parseColor("#1B5E20"))
        } else {
            btnToggleSound.text = "🔇 TẮT"
            btnToggleSound.setTextColor(Color.parseColor("#757575"))
        }
    }

    private fun setAutoGradingMode(enabled: Boolean) {
        isAutoGradingEnabled = enabled
        runOnCamera {
            resetLockStateOnWorker(resetUi = false)
        }
        triggerCameraAutoFocus(force = true)
        resumeScanTimestamp = System.currentTimeMillis() + 450L
        updateAutoGradeModeUi()
    }

    private fun setGuideStyle(text: String, bgHex: String, textHex: String) {
        tvGuide.text = text
        tvGuide.setBackgroundColor(Color.parseColor(bgHex))
        tvGuide.setTextColor(Color.parseColor(textHex))
    }

    private fun updateAutoGradeModeUi() {
        progressScanLock.progress = 0
        progressScanLock.visibility = View.GONE
        if (isAutoGradingEnabled) {
            btnToggleAutoGrade.text = "⏸️ CĂN CHỈNH LẠI"
            btnToggleAutoGrade.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#FB8C00"))
            setGuideStyle(
                text = "🎯 ĐANG CHẤM TỰ ĐỘNG: Đưa 4 ô đen ở 4 góc phiếu vào 4 ô xanh!",
                bgHex = "#E8F5E9",
                textHex = "#1B5E20"
            )
            cornerOverlayView.setCornerLockState(false)
        } else {
            btnToggleAutoGrade.text = "▶️ BẮT ĐẦU CHẤM"
            btnToggleAutoGrade.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#00C853"))
            setGuideStyle(
                text = "📐 CHẾ ĐỘ CĂN CHỈNH: Chỉnh giá đỡ & xấp giấy cho 4 góc báo OK rồi bấm [▶️ BẮT ĐẦU CHẤM]",
                bgHex = "#FFF8E1",
                textHex = "#E65100"
            )
            cornerOverlayView.setCornerLockState(false)
        }
    }

    private fun startCamera() {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(this)
        cameraProviderFuture.addListener({
            val cameraProvider: ProcessCameraProvider = cameraProviderFuture.get()
            val preview = Preview.Builder().build().also {
                it.setSurfaceProvider(previewView.surfaceProvider)
            }

            imageCapture = ImageCapture.Builder()
                .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                .build()

            val cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA

            try {
                cameraProvider.unbindAll()
                camera = cameraProvider.bindToLifecycle(
                    this, cameraSelector, preview, imageCapture
                )
                triggerCameraAutoFocus(force = true)
                resumeScanTimestamp = System.currentTimeMillis() + 600L
                mainHandler.removeCallbacks(autoScanRunnable)
                mainHandler.postDelayed(autoScanRunnable, 500L)
            } catch (exc: Exception) {
                Toast.makeText(this, "Lỗi khởi tạo camera: ${exc.message}", Toast.LENGTH_SHORT).show()
            }
        }, ContextCompat.getMainExecutor(this))
    }

    /**
     * Kích hoạt lấy nét tự động (AF) và đo sáng tự động (AE) tập trung vào vùng trung tâm phiếu & vùng Mã đề (góc trên phải).
     */
    private fun triggerCameraAutoFocus(force: Boolean = false) {
        val now = System.currentTimeMillis()
        if (!force && now - lastFocusTriggerTimestamp < 1400L) return
        lastFocusTriggerTimestamp = now

        mainHandler.post {
            try {
                val cam = camera ?: return@post
                if (previewView.width <= 0 || previewView.height <= 0) return@post
                val factory = previewView.meteringPointFactory
                val centerPoint = factory.createPoint(previewView.width * 0.50f, previewView.height * 0.50f)
                val codePoint = factory.createPoint(previewView.width * 0.76f, previewView.height * 0.24f)

                val action = FocusMeteringAction.Builder(
                    centerPoint,
                    FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE
                )
                    .addPoint(codePoint, FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE)
                    .setAutoCancelDuration(3, TimeUnit.SECONDS)
                    .build()

                cam.cameraControl.startFocusAndMetering(action)
            } catch (_: Throwable) {
            }
        }
    }

    private fun resetLockStateOnWorker(resetUi: Boolean = true) {
        lockStartTimestamp = 0L
        missedCornerFrames = 0
        lastCorners = null
        consecutiveMatchCount = 0
        previousCandidate?.release()
        previousCandidate = null

        if (resetUi) {
            mainHandler.post {
                if (!isFrozen) {
                    cornerOverlayView.setCornerLockState(false)
                    progressScanLock.progress = 0
                    progressScanLock.visibility = View.GONE
                    if (isAutoGradingEnabled) {
                        setGuideStyle(
                            text = "🎯 ĐANG CHẤM: Đưa 4 góc đen vào 4 ô xanh & duỗi phẳng phiếu!",
                            bgHex = "#E8F5E9",
                            textHex = "#1B5E20"
                        )
                    } else {
                        setGuideStyle(
                            text = "📐 CHẾ ĐỘ CĂN CHỈNH: Chỉnh giá đỡ & xấp giấy cho 4 góc báo OK rồi bấm [▶️ BẮT ĐẦU CHẤM]",
                            bgHex = "#FFF8E1",
                            textHex = "#E65100"
                        )
                    }
                }
            }
        }
    }

    /**
     * Kiểm tra xem 4 góc của frame hiện tại có giữ yên (không bị rung tay mạnh) so với frame trước hay không.
     */
    private fun areCornersStable(prev: List<Point>?, curr: List<Point>, maxShiftPx: Double): Boolean {
        if (prev == null || prev.size != 4 || curr.size != 4) return true
        for (i in 0..3) {
            val dist = hypot(curr[i].x - prev[i].x, curr[i].y - prev[i].y)
            if (dist > maxShiftPx) return false
        }
        return true
    }

    /**
     * Đối chiếu 2 kết quả quét liên tiếp giống hệt hàm compareAnswerSheetResults của QM2025 v1.5.8:
     * Chỉ chốt kết quả khi 2 frame liên tiếp đọc ra CÙNG Mã đề, SBD, và toàn bộ đáp án Phần I, Phần II, Phần III.
     */
    private fun isSameScanResult(a: CandidateFrame, b: CandidateFrame): Boolean {
        if (a.effectiveQuizCode != b.effectiveQuizCode) return false
        if (isScanSbdEnabled && a.scanResult.studentCode != b.scanResult.studentCode) return false
        if (a.scanResult.part1Answers != b.scanResult.part1Answers) return false
        if (a.scanResult.part2Answers != b.scanResult.part2Answers) return false
        if (a.scanResult.part3Answers != b.scanResult.part3Answers) return false
        if (a.scanResult.part3ColAnswers != b.scanResult.part3ColAnswers) return false
        return true
    }

    /**
     * Vòng lặp kiểm tra khung hình:
     * - Nếu đang ở CHẾ ĐỘ CĂN CHỈNH / CHỜ (`!isAutoGradingEnabled`):
     *   Kiểm tra 4 góc độc lập, độ vuông góc, độ phẳng và đọc thử Mã đề để hiển thị "OK ✓" trực quan giúp giáo viên cố định giá đỡ & xếp tập giấy, TUYỆT ĐỐI CHƯA CHẤM.
     * - Nếu đang ở CHẾ ĐỘ ĐANG CHẤM (`isAutoGradingEnabled`):
     *   Thực hiện lấy nét AF/AE, kiểm tra 4 điều kiện Mã đề / SBD và đối chiếu 2 frame liên tiếp trước khi chấm.
     */
    private fun tryAutoScanFromPreview() {
        if (isFrozen || isProcessing || System.currentTimeMillis() < resumeScanTimestamp) return
        val previewBitmap = previewView.bitmap ?: return

        isProcessing = true
        cameraExecutor.execute {
            var mat: Mat? = null
            try {
                mat = Mat()
                Utils.bitmapToMat(previewBitmap, mat)
                val activeTpl = TemplateRegistry.getTemplate(currentQuiz?.templateId?.ifEmpty { "QM_2025_A4" } ?: "QM_2025_A4")
                val activePaperRatio = (activeTpl.refWidth / activeTpl.refHeight).toFloat()
                val alignStatus = CornerDetector.inspectCornersInCornerBoxes(mat, 0.14, activePaperRatio)

                // =========================================================================
                // NHÁNH 1: CHẾ ĐỘ CĂN CHỈNH GIÁ ĐỠ & XẤP GIẤY (CHỜ BẤM [▶️ BẮT ĐẦU CHẤM])
                // =========================================================================
                if (!isAutoGradingEnabled) {
                    if (!alignStatus.allFourValid) {
                        mat.release()
                        mainHandler.post {
                            if (!isFrozen && !isAutoGradingEnabled) {
                                cornerOverlayView.updateCornerAlignment(alignStatus.cornerFound, "")
                                progressScanLock.visibility = View.GONE
                                setGuideStyle(
                                    text = "📐 CĂN CHỈNH: ${alignStatus.geometryHint} (Chưa chấm)",
                                    bgHex = "#FFF8E1",
                                    textHex = "#E65100"
                                )
                            }
                        }
                        isProcessing = false
                        return@execute
                    }

                    // Đã vào đủ 4 góc hợp lệ trong Chế độ Căn chỉnh -> Kiểm tra thêm độ nét/mã đề tờ trên cùng (bỏ qua P1/P2/P3 & SBD)
                    triggerCameraAutoFocus(force = false)
                    val outcome = evaluateFrame(mat, onlyExamCode = true)
                    mat.release()

                    when (outcome) {
                        is FrameEvalOutcome.ValidCandidate -> {
                            val code = outcome.candidate.effectiveQuizCode
                            val anchors = outcome.candidate.scanResult.detectedAnchorCount
                            outcome.candidate.release()
                            mainHandler.post {
                                if (!isFrozen && !isAutoGradingEnabled) {
                                    cornerOverlayView.updateCornerAlignment(
                                        alignStatus.cornerFound,
                                        "✓ CĂN CHỈNH OK! BẤM [BẮT ĐẦU CHẤM]"
                                    )
                                    progressScanLock.visibility = View.GONE
                                    setGuideStyle(
                                        text = "✅ CĂN CHỈNH OK! (4/4 góc chuẩn • Đọc rõ Mã đề $code • $anchors/23 mốc) 👉 Bấm [▶️ BẮT ĐẦU CHẤM]!",
                                        bgHex = "#E8F5E9",
                                        textHex = "#1B5E20"
                                    )
                                }
                            }
                        }
                        is FrameEvalOutcome.MultiFillExamCode -> {
                            mainHandler.post {
                                if (!isFrozen && !isAutoGradingEnabled) {
                                    cornerOverlayView.updateCornerAlignment(
                                        alignStatus.cornerFound,
                                        "⚠️ MÃ ĐỀ TÔ THỪA NHIỀU Ô (${outcome.rawCode})"
                                    )
                                    progressScanLock.visibility = View.GONE
                                    setGuideStyle(
                                        text = "❌ 4 góc OK nhưng tờ trên cùng TÔ THỪA NHIỀU Ô ở Mã đề (${outcome.rawCode})!",
                                        bgHex = "#FFEBEE",
                                        textHex = "#C62828"
                                    )
                                }
                            }
                        }
                        is FrameEvalOutcome.ExamCodeNotInQuiz -> {
                            mainHandler.post {
                                if (!isFrozen && !isAutoGradingEnabled) {
                                    cornerOverlayView.updateCornerAlignment(
                                        alignStatus.cornerFound,
                                        "✓ 4 GÓC OK (Chưa có Mã đề ${outcome.scannedCode})"
                                    )
                                    progressScanLock.visibility = View.GONE
                                    setGuideStyle(
                                        text = "📐 4/4 góc OK! Nhưng tờ trên cùng có Mã đề [${outcome.scannedCode}] chưa có trong Đáp án (${outcome.availableCodes})",
                                        bgHex = "#FFF3E0",
                                        textHex = "#E65100"
                                    )
                                }
                            }
                        }
                        is FrameEvalOutcome.UnreadableExamCode -> {
                            val pCode = outcome.partialCode.ifEmpty { "..." }
                            mainHandler.post {
                                if (!isFrozen && !isAutoGradingEnabled) {
                                    cornerOverlayView.updateCornerAlignment(
                                        alignStatus.cornerFound,
                                        "✓ 4 GÓC OK (Mã đề thiếu/mờ: $pCode)"
                                    )
                                    progressScanLock.visibility = View.GONE
                                    setGuideStyle(
                                        text = "📐 Khung 4 góc OK! (Mã đề đang thấy: $pCode — Kiểm tra tô thiếu cột hoặc bấm [▶️ BẮT ĐẦU CHẤM])",
                                        bgHex = "#FFF8E1",
                                        textHex = "#E65100"
                                    )
                                }
                            }
                        }
                        is FrameEvalOutcome.MultiFillStudentCode -> {
                            mainHandler.post {
                                if (!isFrozen && !isAutoGradingEnabled) {
                                    cornerOverlayView.updateCornerAlignment(
                                        alignStatus.cornerFound,
                                        "⚠️ SBD TÔ THỪA NHIỀU Ô (${outcome.rawSbd})"
                                    )
                                    progressScanLock.visibility = View.GONE
                                    setGuideStyle(
                                        text = "❌ 4 góc OK nhưng tờ trên cùng TÔ THỪA NHIỀU Ô ở SBD (${outcome.rawSbd})!",
                                        bgHex = "#FFEBEE",
                                        textHex = "#C62828"
                                    )
                                }
                            }
                        }
                        is FrameEvalOutcome.IncompleteStudentCode -> {
                            mainHandler.post {
                                if (!isFrozen && !isAutoGradingEnabled) {
                                    cornerOverlayView.updateCornerAlignment(
                                        alignStatus.cornerFound,
                                        "✓ 4 GÓC OK (Mã đề ${outcome.examCode})"
                                    )
                                    progressScanLock.visibility = View.GONE
                                    setGuideStyle(
                                        text = "✅ 4/4 góc OK (Mã đề ${outcome.examCode}, SBD đang thấy: ${outcome.partialSbd}) 👉 Bấm [▶️ BẮT ĐẦU CHẤM] khi sẵn sàng",
                                        bgHex = "#E8F5E9",
                                        textHex = "#1B5E20"
                                    )
                                }
                            }
                        }
                        else -> {
                            mainHandler.post {
                                if (!isFrozen && !isAutoGradingEnabled) {
                                    cornerOverlayView.updateCornerAlignment(
                                        alignStatus.cornerFound,
                                        "✓ 4 GÓC ĐÃ KHỚP"
                                    )
                                    progressScanLock.visibility = View.GONE
                                    setGuideStyle(
                                        text = "📐 Đã khớp 4 góc (${alignStatus.geometryHint}) — Giữ phẳng phiếu rồi bấm [▶️ BẮT ĐẦU CHẤM]",
                                        bgHex = "#E8F5E9",
                                        textHex = "#1B5E20"
                                    )
                                }
                            }
                        }
                    }
                    isProcessing = false
                    return@execute
                }

                // =========================================================================
                // NHÁNH 2: CHẾ ĐỘ ĐANG CHẤM TỰ ĐỘNG (isAutoGradingEnabled == true)
                // =========================================================================
                if (!alignStatus.allFourValid) {
                    mat.release()
                    if (lockStartTimestamp > 0L) {
                        missedCornerFrames++
                        if (missedCornerFrames >= 2) {
                            resetLockStateOnWorker(resetUi = true)
                        }
                    } else {
                        mainHandler.post {
                            if (!isFrozen && isAutoGradingEnabled) {
                                cornerOverlayView.updateCornerAlignment(alignStatus.cornerFound, "")
                            }
                        }
                    }
                    isProcessing = false
                    return@execute
                }

                val corners = alignStatus.points.filterNotNull()
                missedCornerFrames = 0
                val now = System.currentTimeMillis()

                // Nếu vừa mới bắt được 4 góc: Kích hoạt lấy nét AF/AE ngay lập tức và bắt đầu chu kỳ ~2 giây
                if (lockStartTimestamp == 0L) {
                    lockStartTimestamp = now
                    lastCorners = corners
                    triggerCameraAutoFocus(force = true)
                    mat.release()
                    mainHandler.post {
                        if (!isFrozen && isAutoGradingEnabled) {
                            cornerOverlayView.setCornerLockState(true)
                            progressScanLock.visibility = View.VISIBLE
                            progressScanLock.progress = 20
                            setGuideStyle(
                                text = "🎯 Đã bắt 4 góc! Giữ yên để lấy nét & đọc Mã đề...",
                                bgHex = "#E8F5E9",
                                textHex = "#1B5E20"
                            )
                        }
                    }
                    isProcessing = false
                    return@execute
                }

                // Kiểm tra độ ổn định tay cầm / sự dịch chuyển tờ giấy (nếu đang rút/đặt tờ giấy mới > 3.5% chiều rộng thì chờ giấy nằm yên)
                val maxAllowedShift = mat.cols() * 0.035
                val stableHand = areCornersStable(lastCorners, corners, maxAllowedShift)
                lastCorners = corners
                if (!stableHand) {
                    lockStartTimestamp = maxOf(lockStartTimestamp, now - 450L)
                    previousCandidate?.release()
                    previousCandidate = null
                    consecutiveMatchCount = 0
                    mat.release()
                    mainHandler.post {
                        if (!isFrozen && isAutoGradingEnabled) {
                            cornerOverlayView.setCornerLockState(true)
                            progressScanLock.visibility = View.VISIBLE
                            progressScanLock.progress = 30
                            setGuideStyle(
                                text = "✋ Giữ yên phiếu dưới khung để Camera lấy nét chuẩn...",
                                bgHex = "#E8F5E9",
                                textHex = "#1B5E20"
                            )
                        }
                    }
                    isProcessing = false
                    return@execute
                }

                val elapsed = now - lockStartTimestamp
                val timeProgress = ((elapsed.toDouble() / MIN_LOCK_DURATION_MS) * 85.0).roundToInt().coerceIn(20, 90)

                // Trong 650ms đầu tiên: Dành trọn cho thấu kính Camera hoàn tất lấy nét (AF settle)
                if (elapsed < AF_SETTLE_DELAY_MS) {
                    mat.release()
                    mainHandler.post {
                        if (!isFrozen && isAutoGradingEnabled) {
                            cornerOverlayView.setCornerLockState(true)
                            progressScanLock.visibility = View.VISIBLE
                            progressScanLock.progress = timeProgress
                            setGuideStyle(
                                text = "🎯 Đang lấy nét tự động & cân sáng...",
                                bgHex = "#E8F5E9",
                                textHex = "#1B5E20"
                            )
                        }
                    }
                    isProcessing = false
                    return@execute
                }

                // Sau 650ms: Bắt đầu phân tích phiếu, kiểm tra nghiêm ngặt Mã đề & SBD
                val outcome = evaluateFrame(mat)
                mat.release()

                when (outcome) {
                    is FrameEvalOutcome.NoCorners -> {
                        mainHandler.post {
                            if (!isFrozen && isAutoGradingEnabled) {
                                progressScanLock.visibility = View.VISIBLE
                                progressScanLock.progress = timeProgress
                                setGuideStyle(
                                    text = "🔍 Đang căn phẳng mặt phiếu...",
                                    bgHex = "#E8F5E9",
                                    textHex = "#1B5E20"
                                )
                            }
                        }
                        isProcessing = false
                        return@execute
                    }

                    is FrameEvalOutcome.MissingAnswerKeysInDb -> {
                        previousCandidate?.release()
                        previousCandidate = null
                        consecutiveMatchCount = 0
                        mainHandler.post {
                            if (!isFrozen) {
                                progressScanLock.visibility = View.GONE
                                setGuideStyle(
                                    text = "⚠️ Bài kiểm tra chưa có Mã đề nào! Hãy vào mục Đáp án để thêm mã đề trước.",
                                    bgHex = "#FFEBEE",
                                    textHex = "#C62828"
                                )
                            }
                        }
                        isProcessing = false
                        return@execute
                    }

                    is FrameEvalOutcome.NotFlatOrBlurry -> {
                        previousCandidate?.release()
                        previousCandidate = null
                        consecutiveMatchCount = 0
                        triggerCameraAutoFocus(force = false)
                        mainHandler.post {
                            if (!isFrozen && isAutoGradingEnabled) {
                                progressScanLock.visibility = View.VISIBLE
                                progressScanLock.progress = timeProgress.coerceAtMost(60)
                                setGuideStyle(
                                    text = "🔍 Đang lấy nét & căn phẳng phiếu (tránh bóng che ô đen)...",
                                    bgHex = "#FFF8E1",
                                    textHex = "#E65100"
                                )
                            }
                        }
                        isProcessing = false
                        return@execute
                    }

                    is FrameEvalOutcome.MultiFillExamCode -> {
                        previousCandidate?.release()
                        previousCandidate = null
                        consecutiveMatchCount = 0
                        triggerCameraAutoFocus(force = false)
                        mainHandler.post {
                            if (!isFrozen && isAutoGradingEnabled) {
                                progressScanLock.visibility = View.VISIBLE
                                progressScanLock.progress = 40
                                setGuideStyle(
                                    text = "❌ LỖI MÃ ĐỀ (${outcome.rawCode}): Học sinh TÔ THỪA NHIỀU Ô trên cùng 1 cột! Không chấm.",
                                    bgHex = "#FFEBEE",
                                    textHex = "#C62828"
                                )
                            }
                        }
                        isProcessing = false
                        return@execute
                    }

                    is FrameEvalOutcome.UnreadableExamCode -> {
                        previousCandidate?.release()
                        previousCandidate = null
                        consecutiveMatchCount = 0
                        triggerCameraAutoFocus(force = false)
                        val displayPartial = outcome.partialCode.ifEmpty { "???" }
                        mainHandler.post {
                            if (!isFrozen && isAutoGradingEnabled) {
                                progressScanLock.visibility = View.VISIBLE
                                progressScanLock.progress = timeProgress.coerceAtMost(55)
                                setGuideStyle(
                                    text = "⚠️ LỖI MÃ ĐỀ ($displayPartial): Học sinh TÔ THIẾU cột hoặc chưa rõ nét! Không chấm.",
                                    bgHex = "#FFF8E1",
                                    textHex = "#E65100"
                                )
                            }
                        }
                        isProcessing = false
                        return@execute
                    }

                    is FrameEvalOutcome.ExamCodeNotInQuiz -> {
                        previousCandidate?.release()
                        previousCandidate = null
                        consecutiveMatchCount = 0
                        triggerCameraAutoFocus(force = false)
                        mainHandler.post {
                            if (!isFrozen && isAutoGradingEnabled) {
                                progressScanLock.visibility = View.VISIBLE
                                progressScanLock.progress = 45
                                setGuideStyle(
                                    text = "❌ LỖI MÃ ĐỀ [${outcome.scannedCode}]: Tô SAI mã đề (Đáp án chỉ có: ${outcome.availableCodes})! Không chấm.",
                                    bgHex = "#FFEBEE",
                                    textHex = "#C62828"
                                )
                            }
                        }
                        isProcessing = false
                        return@execute
                    }

                    is FrameEvalOutcome.MultiFillStudentCode -> {
                        previousCandidate?.release()
                        previousCandidate = null
                        consecutiveMatchCount = 0
                        triggerCameraAutoFocus(force = false)
                        mainHandler.post {
                            if (!isFrozen && isAutoGradingEnabled) {
                                progressScanLock.visibility = View.VISIBLE
                                progressScanLock.progress = 45
                                setGuideStyle(
                                    text = "❌ LỖI SBD (${outcome.rawSbd}): Học sinh TÔ THỪA NHIỀU Ô trên 1 cột SBD! Không chấm.",
                                    bgHex = "#FFEBEE",
                                    textHex = "#C62828"
                                )
                            }
                        }
                        isProcessing = false
                        return@execute
                    }

                    is FrameEvalOutcome.IncompleteStudentCode -> {
                        previousCandidate?.release()
                        previousCandidate = null
                        consecutiveMatchCount = 0
                        triggerCameraAutoFocus(force = false)
                        mainHandler.post {
                            if (!isFrozen && isAutoGradingEnabled) {
                                progressScanLock.visibility = View.VISIBLE
                                progressScanLock.progress = timeProgress.coerceAtMost(60)
                                setGuideStyle(
                                    text = "⚠️ LỖI SBD (${outcome.partialSbd}): Học sinh TÔ THIẾU cột Số báo danh! Không chấm.",
                                    bgHex = "#FFF8E1",
                                    textHex = "#E65100"
                                )
                            }
                        }
                        isProcessing = false
                        return@execute
                    }

                    is FrameEvalOutcome.ValidCandidate -> {
                        val candidate = outcome.candidate
                        val prev = previousCandidate
                        if (prev != null && isSameScanResult(prev, candidate)) {
                            consecutiveMatchCount++
                            // Giữ lại frame nào có độ sắc nét (sharpnessScore) và số điểm neo nội bộ cao hơn!
                            val prevQuality = prev.scanResult.sharpnessScore + prev.scanResult.detectedAnchorCount * 1.5
                            val currQuality = candidate.scanResult.sharpnessScore + candidate.scanResult.detectedAnchorCount * 1.5
                            if (currQuality >= prevQuality) {
                                prev.release()
                                previousCandidate = candidate
                            } else {
                                candidate.release()
                            }
                        } else {
                            prev?.release()
                            previousCandidate = candidate
                            consecutiveMatchCount = 1
                        }

                        // Điều kiện chốt bài chấm: Đã lấy nét đủ thời gian (~1.85s) + Mã đề hợp lệ trong CSDL + 2 frame liên tiếp khớp 100%!
                        val bestCandidate = previousCandidate
                        if (elapsed >= MIN_LOCK_DURATION_MS && consecutiveMatchCount >= 2 && bestCandidate != null) {
                            previousCandidate = null
                            mainHandler.post {
                                if (!isFrozen) {
                                    progressScanLock.progress = 100
                                }
                            }
                            AppLogger.log(
                                "Auto-scan chốt frame tốt nhất: Mã đề=${bestCandidate.effectiveQuizCode}, " +
                                    "neo=${bestCandidate.scanResult.detectedAnchorCount}/23, " +
                                    "độ nét=${String.format(Locale.US, "%.1f", bestCandidate.scanResult.sharpnessScore)}, " +
                                    "thời gian=${elapsed}ms"
                            )
                            finalizeAndShowCandidate(bestCandidate)
                        } else {
                            val codeHint = bestCandidate?.effectiveQuizCode ?: "..."
                            val pct = if (consecutiveMatchCount >= 2) 95 else timeProgress
                            mainHandler.post {
                                if (!isFrozen && isAutoGradingEnabled) {
                                    cornerOverlayView.setCornerLockState(true)
                                    progressScanLock.visibility = View.VISIBLE
                                    progressScanLock.progress = pct
                                    setGuideStyle(
                                        text = "✅ Đã nhận Mã đề $codeHint — Đang khóa nét chuẩn để chấm...",
                                        bgHex = "#E8F5E9",
                                        textHex = "#1B5E20"
                                    )
                                }
                            }
                            isProcessing = false
                        }
                    }
                }
            } catch (e: Throwable) {
                mat?.release()
                isProcessing = false
            }
        }
    }

    /**
     * Phân tích 1 Mat và kiểm tra nghiêm ngặt các điều kiện bắt buộc:
     * 1. Phải bắt được 4 góc phiếu & lấy nét rõ (detectedAnchorCount >= 10).
     * 2. Không cột nào của Mã đề được tô thừa từ 2 ô trở lên ('X').
     * 3. Không cột nào của Mã đề bị bỏ trống / tô thiếu ('?').
     * 4. Mã đề 3 chữ số quét ra PHẢI tồn tại chính xác trong danh sách đáp án đã thêm (tuyệt đối không tự đoán hay chọn đại mã đề!).
     * 5. Nếu bài kiểm tra có bật Số báo danh (hasStdCode == true), phải tô đúng 1 ô/cột cho đủ 6 cột SBD.
     */
    private fun evaluateFrame(mat: Mat, onlyExamCode: Boolean = false): FrameEvalOutcome {
        val quiz = currentQuiz ?: return FrameEvalOutcome.NoCorners
        val templateId = quiz.templateId.ifEmpty { "QM_2025_A4" }
        val template = TemplateRegistry.getTemplate(templateId)

        val config = ExamConfig(
            numPart1 = quiz.numPart1,
            numPart2 = quiz.numPart2,
            numPart3 = quiz.numPart3,
            scanStudentCode = if (onlyExamCode) false else isScanSbdEnabled
        )

        val result = SheetEngine.processSheet(mat, template, config, onlyExamCode = onlyExamCode) ?: return FrameEvalOutcome.NoCorners
        var keepCanvas = false
        try {
            result.canonicalCanvas ?: return FrameEvalOutcome.NoCorners

            var keyCodes = cachedKeyCodes
            if (keyCodes.isEmpty()) {
                keyCodes = dbHelper.getKeyCodes(quiz.id)
                cachedKeyCodes = keyCodes
            }
            if (keyCodes.isEmpty()) {
                return FrameEvalOutcome.MissingAnswerKeysInDb
            }

            if (result.detectedAnchorCount < template.minAnchors) {
                return FrameEvalOutcome.NotFlatOrBlurry(result.detectedAnchorCount)
            }

            val examCodeBlock = template.blocks.firstOrNull { it.bubbleType == BubbleType.EXAM_CODE }
            val expectedCodeLength = examCodeBlock?.gridCols ?: 3

            val rawScannedCode = result.quizCode.trim()

            // Điều kiện 1: Kiểm tra học sinh TÔ THỪA NHIỀU Ô trên cùng 1 cột Mã đề (ký hiệu 'X')
            if (rawScannedCode.contains("X")) {
                return FrameEvalOutcome.MultiFillExamCode(rawScannedCode)
            }

            // Điều kiện 2: Kiểm tra học sinh TÔ THIẾU / BỎ TRỐNG cột Mã đề
            val isValidCodeFormat = if (expectedCodeLength == 4) {
                (rawScannedCode.length == 4 && rawScannedCode.all { it.isDigit() }) ||
                (rawScannedCode.length == 4 && (
                    (rawScannedCode.endsWith("?") && rawScannedCode.substring(0, 3).all { it.isDigit() }) ||
                    (rawScannedCode.startsWith("?") && rawScannedCode.substring(1, 4).all { it.isDigit() })
                ))
            } else {
                rawScannedCode.length == expectedCodeLength && rawScannedCode.all { it.isDigit() }
            }
            if (!isValidCodeFormat) {
                return FrameEvalOutcome.UnreadableExamCode(rawScannedCode)
            }

            // Điều kiện 3: Mã đề quét được PHẢI khớp với một mã đề trong danh sách đáp án (keyCodes)
            val cleanScannedCode = rawScannedCode.replace("?", "")
            val matchedKey = keyCodes.find { kc ->
                val keyCodeStr = kc.code.trim()
                keyCodeStr.equals(cleanScannedCode, ignoreCase = true) ||
                    keyCodeStr.equals(rawScannedCode, ignoreCase = true)
            } ?: keyCodes.find { kc ->
                val keyCodeStr = kc.code.trim()
                if (expectedCodeLength == 4) {
                    (cleanScannedCode.length == 4 && cleanScannedCode.endsWith("0") && keyCodeStr == cleanScannedCode.substring(0, 3)) ||
                    (cleanScannedCode.length == 4 && cleanScannedCode.startsWith("0") && keyCodeStr == cleanScannedCode.substring(1, 4)) ||
                    (cleanScannedCode.length == 3 && keyCodeStr.length == 4 && (
                        (keyCodeStr.endsWith("0") && keyCodeStr.substring(0, 3) == cleanScannedCode) ||
                        (keyCodeStr.startsWith("0") && keyCodeStr.substring(1, 4) == cleanScannedCode) ||
                        (keyCodeStr.endsWith(cleanScannedCode) && keyCodes.count { it.code.trim().endsWith(cleanScannedCode) } == 1) ||
                        (keyCodeStr.startsWith(cleanScannedCode) && keyCodes.count { it.code.trim().startsWith(cleanScannedCode) } == 1)
                    ))
                } else if (expectedCodeLength == 3 && cleanScannedCode.length == 3 && keyCodeStr.length == 4) {
                    (keyCodeStr.startsWith("0") && keyCodeStr.substring(1, 4) == cleanScannedCode) ||
                    (keyCodeStr.endsWith("0") && keyCodeStr.substring(0, 3) == cleanScannedCode && keyCodes.count { it.code.trim().startsWith(cleanScannedCode) } == 1) ||
                    (keyCodeStr.endsWith(cleanScannedCode) && keyCodes.count { it.code.trim().endsWith(cleanScannedCode) } == 1) ||
                    (keyCodeStr.startsWith(cleanScannedCode) && keyCodes.count { it.code.trim().startsWith(cleanScannedCode) } == 1)
                } else {
                    false
                }
            }

            if (matchedKey == null) {
                val availableList = keyCodes.joinToString(", ") { it.code.trim() }
                return FrameEvalOutcome.ExamCodeNotInQuiz(
                    scannedCode = cleanScannedCode,
                    availableCodes = availableList
                )
            }

            // Điều kiện 4: Chỉ kiểm tra SBD khi KHÔNG ở chế độ Căn chỉnh, người dùng BẬT SBD, và mẫu có ô SBD
            val sbdBlock = template.blocks.firstOrNull { it.bubbleType == BubbleType.STUDENT_ID }
            if (!onlyExamCode && isScanSbdEnabled && sbdBlock != null) {
                val expectedSbdLength = sbdBlock.gridCols
                val rawSbd = result.studentCode.trim()
                if (rawSbd.contains("X")) {
                    return FrameEvalOutcome.MultiFillStudentCode(
                        rawSbd = rawSbd.replace("_", ""),
                        examCode = matchedKey.code
                    )
                }
                val isValidSbd = if (expectedSbdLength == 8 && rawSbd.length == 8 && rawSbd.startsWith("__")) {
                    rawSbd.substring(2).all { it.isDigit() }
                } else {
                    rawSbd.length == expectedSbdLength && rawSbd.all { it.isDigit() }
                }
                if (!isValidSbd) {
                    return FrameEvalOutcome.IncompleteStudentCode(
                        partialSbd = rawSbd.replace("_", ""),
                        examCode = matchedKey.code
                    )
                }
            }

            keepCanvas = true
            return FrameEvalOutcome.ValidCandidate(
                CandidateFrame(
                    scanResult = result,
                    matchedKey = matchedKey,
                    effectiveQuizCode = matchedKey.code
                )
            )
        } finally {
            if (!keepCanvas) {
                result.canonicalCanvas?.release()
            }
        }
    }

    /**
     * Vẽ kết quả lên ảnh chuẩn của CandidateFrame tốt nhất, lưu vào CSDL và dừng màn hình.
     */
    private fun finalizeAndShowCandidate(candidate: CandidateFrame) {
        try {
            val quiz = currentQuiz ?: run {
                candidate.release()
                isProcessing = false
                return
            }
            val result = candidate.scanResult
            val canonical = result.canonicalCanvas ?: run {
                isProcessing = false
                return
            }
            val matchedKey = candidate.matchedKey
            val effectiveQuizCode = candidate.effectiveQuizCode
            val rawScannedCode = result.quizCode.trim()

            val scoreDetail = ExamScoreCalculator.calculateScore(result, quiz, matchedKey)

            val dir = getExternalFilesDir("graded_images")
            if (dir != null && !dir.exists()) dir.mkdirs()
            val ts = System.currentTimeMillis()

            // Lưu thêm bản ảnh gốc chưa khoanh màu (raw) để phục vụ kiểm tra mẫu phiếu khi cần
            val rawImageFile = File(dir, "raw_${ts}.jpg")
            try {
                val rawBitmap = Bitmap.createBitmap(
                    canonical.cols(),
                    canonical.rows(),
                    Bitmap.Config.ARGB_8888
                )
                Utils.matToBitmap(canonical, rawBitmap)
                FileOutputStream(rawImageFile).use { fos ->
                    rawBitmap.compress(Bitmap.CompressFormat.JPEG, 92, fos)
                }
                rawBitmap.recycle()
            } catch (e: Exception) {
                AppLogger.logError("Không lưu được file ảnh gốc", e)
            }

            // Vẽ trực tiếp vòng tròn Xanh/Đỏ/Vàng & điểm P1, P2, P3, Tong lên tờ phiếu chuẩn
            ExamScoreCalculator.drawGradedOverlay(canonical, result, quiz, matchedKey, scoreDetail)

            val annotatedBitmap = Bitmap.createBitmap(
                canonical.cols(),
                canonical.rows(),
                Bitmap.Config.ARGB_8888
            )
            Utils.matToBitmap(canonical, annotatedBitmap)
            canonical.release()

            // Lưu ảnh kết quả đã vẽ vòng tròn & điểm để xem lại trong mục "Bài đã chấm"
            val imageFile = File(dir, "graded_${ts}.jpg")
            try {
                FileOutputStream(imageFile).use { fos ->
                    annotatedBitmap.compress(Bitmap.CompressFormat.JPEG, 92, fos)
                }
            } catch (e: Exception) {
                AppLogger.logError("Không lưu được file ảnh bài chấm", e)
            }

            val template = TemplateRegistry.getTemplate(quiz.templateId.ifEmpty { "QM_2025_A4" })
            val sbdBlock = template.blocks.firstOrNull { it.bubbleType == BubbleType.STUDENT_ID }
            val sbd = if (isScanSbdEnabled && sbdBlock != null) {
                result.studentCode.replace("_", "").ifEmpty { "?" }
            } else {
                "Rọc phách"
            }

            val gradedItem = GradedStudent(
                id = UUID.randomUUID().toString(),
                quizId = quiz.id,
                studentCode = sbd,
                studentName = "",
                keyCode = effectiveQuizCode,
                scorePart1 = scoreDetail.scorePart1,
                scorePart2 = scoreDetail.scorePart2,
                scorePart3 = scoreDetail.scorePart3,
                totalScore = scoreDetail.totalScore,
                imagePath = imageFile.absolutePath,
                timestamp = System.currentTimeMillis()
            )
            dbHelper.insertGradedStudent(gradedItem)

            AppLogger.log("Chấm xong: SBD=$sbd, Mã đề=$effectiveQuizCode (quét gốc: $rawScannedCode, đáp án: ${matchedKey.code}), Tổng=${scoreDetail.totalScore}")

            resetLockStateOnWorker(resetUi = false)
            mainHandler.post {
                playBeep()
                showFrozenResult(
                    annotatedBitmap = annotatedBitmap,
                    displayCode = effectiveQuizCode,
                    scoreDetail = scoreDetail
                )
            }
        } catch (e: Throwable) {
            candidate.release()
            AppLogger.logError("Lỗi khi lưu kết quả chấm", e)
            mainHandler.post {
                isProcessing = false
                btnCapture.isEnabled = true
                tvGuide.text = "Duỗi thật phẳng tờ phiếu!"
            }
        }
    }

    private fun handleManualEvalOutcome(outcome: FrameEvalOutcome) {
        when (outcome) {
            is FrameEvalOutcome.ValidCandidate -> {
                finalizeAndShowCandidate(outcome.candidate)
            }
            is FrameEvalOutcome.NoCorners -> {
                mainHandler.post {
                    isProcessing = false
                    btnCapture.isEnabled = true
                    setGuideStyle(
                        text = "❌ Chưa bắt được 4 ô vuông đen ở 4 góc phiếu! Không chấm.",
                        bgHex = "#FFEBEE",
                        textHex = "#C62828"
                    )
                    Toast.makeText(
                        this,
                        "❌ Không nhận diện được 4 ô vuông đen ở 4 góc phiếu! Hãy đưa 4 góc vào 4 ô xanh.",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
            is FrameEvalOutcome.MissingAnswerKeysInDb -> {
                mainHandler.post {
                    isProcessing = false
                    btnCapture.isEnabled = true
                    setGuideStyle(
                        text = "⚠️ Chưa nhập đáp án cho bài kiểm tra này! Không chấm.",
                        bgHex = "#FFEBEE",
                        textHex = "#C62828"
                    )
                    Toast.makeText(
                        this,
                        "⚠️ Bài kiểm tra chưa có Mã đề nào! Vui lòng vào mục Đáp án để thêm trước khi chấm.",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
            is FrameEvalOutcome.NotFlatOrBlurry -> {
                mainHandler.post {
                    isProcessing = false
                    btnCapture.isEnabled = true
                    setGuideStyle(
                        text = "⚠️ Ảnh chưa lấy nét rõ hoặc bị bóng che (${outcome.anchorCount}/23 mốc)! Không chấm.",
                        bgHex = "#FFF8E1",
                        textHex = "#E65100"
                    )
                    Toast.makeText(
                        this,
                        "⚠️ Ảnh chưa lấy nét rõ hoặc tờ phiếu bị cong/bóng che! Vui lòng giữ máy lấy nét lại.",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
            is FrameEvalOutcome.MultiFillExamCode -> {
                mainHandler.post {
                    isProcessing = false
                    btnCapture.isEnabled = true
                    setGuideStyle(
                        text = "❌ LỖI MÃ ĐỀ (${outcome.rawCode}): Học sinh TÔ THỪA NHIỀU Ô trên cùng 1 cột! Không chấm.",
                        bgHex = "#FFEBEE",
                        textHex = "#C62828"
                    )
                    Toast.makeText(
                        this,
                        "❌ LỖI MÃ ĐỀ (${outcome.rawCode}): Học sinh tô thừa nhiều ô trong cùng 1 cột Mã đề! Không chấm.",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
            is FrameEvalOutcome.UnreadableExamCode -> {
                val displayPartial = outcome.partialCode.ifEmpty { "???" }
                mainHandler.post {
                    isProcessing = false
                    btnCapture.isEnabled = true
                    setGuideStyle(
                        text = "❌ LỖI MÃ ĐỀ ($displayPartial): Học sinh TÔ THIẾU cột hoặc chưa rõ nét! Không chấm.",
                        bgHex = "#FFEBEE",
                        textHex = "#C62828"
                    )
                    Toast.makeText(
                        this,
                        "❌ LỖI MÃ ĐỀ ($displayPartial): Học sinh tô thiếu cột Mã đề hoặc ảnh chưa rõ nét! Không chấm.",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
            is FrameEvalOutcome.ExamCodeNotInQuiz -> {
                mainHandler.post {
                    isProcessing = false
                    btnCapture.isEnabled = true
                    setGuideStyle(
                        text = "❌ LỖI MÃ ĐỀ [${outcome.scannedCode}]: Tô SAI mã đề (Đáp án chỉ có: ${outcome.availableCodes})! Không chấm.",
                        bgHex = "#FFEBEE",
                        textHex = "#C62828"
                    )
                    Toast.makeText(
                        this,
                        "❌ LỖI MÃ ĐỀ [${outcome.scannedCode}]: Mã đề này không có trong đáp án (Chỉ có: ${outcome.availableCodes})! Không chấm.",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
            is FrameEvalOutcome.MultiFillStudentCode -> {
                mainHandler.post {
                    isProcessing = false
                    btnCapture.isEnabled = true
                    setGuideStyle(
                        text = "❌ LỖI SBD (${outcome.rawSbd}): Học sinh TÔ THỪA NHIỀU Ô trên cùng 1 cột SBD! Không chấm.",
                        bgHex = "#FFEBEE",
                        textHex = "#C62828"
                    )
                    Toast.makeText(
                        this,
                        "❌ LỖI SỐ BÁO DANH (${outcome.rawSbd}): Học sinh tô thừa nhiều ô trong cùng 1 cột SBD! Không chấm.",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
            is FrameEvalOutcome.IncompleteStudentCode -> {
                mainHandler.post {
                    isProcessing = false
                    btnCapture.isEnabled = true
                    setGuideStyle(
                        text = "❌ LỖI SBD (${outcome.partialSbd}): Học sinh TÔ THIẾU cột Số báo danh! Không chấm.",
                        bgHex = "#FFEBEE",
                        textHex = "#C62828"
                    )
                    Toast.makeText(
                        this,
                        "❌ LỖI SỐ BÁO DANH (${outcome.partialSbd}): Học sinh tô thiếu cột SBD! Không chấm.",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
    }

    private fun manualCaptureAndGrade() {
        isProcessing = true
        btnCapture.isEnabled = false
        tvGuide.text = "🎯 Đang lấy nét & kiểm tra Mã đề..."
        triggerCameraAutoFocus(force = true)

        manualCaptureRunnable?.let { mainHandler.removeCallbacks(it) }
        manualPending = true
        val task = Runnable {
            manualPending = false
            if (isDestroyed || isFinishing) return@Runnable
            val previewBitmap = previewView.bitmap
            if (previewBitmap != null) {
                runOnCamera {
                    var mat: Mat? = null
                    try {
                        resetLockStateOnWorker(resetUi = false)
                        mat = Mat()
                        Utils.bitmapToMat(previewBitmap, mat)
                        val outcome = evaluateFrame(mat)
                        handleManualEvalOutcome(outcome)
                    } catch (t: Throwable) {
                        AppLogger.logError("Lỗi chấm lẻ từ preview", t)
                        mainHandler.post {
                            if (!isDestroyed && !isFinishing) {
                                isProcessing = false
                                btnCapture.isEnabled = true
                                setGuideStyle("❌ Lỗi xử lý ảnh — hãy thử lại", "#FFEBEE", "#C62828")
                            }
                        }
                    } finally {
                        mat?.release()
                    }
                }
                return@Runnable
            }

            val capture = imageCapture ?: run {
                isProcessing = false
                btnCapture.isEnabled = true
                return@Runnable
            }

            capture.takePicture(
                ContextCompat.getMainExecutor(this),
                object : ImageCapture.OnImageCapturedCallback() {
                    override fun onCaptureSuccess(image: ImageProxy) {
                        val bmp = imageProxyToCroppedBitmap(image)
                        image.close()
                        if (bmp != null) {
                            runOnCamera {
                                val mat = Mat()
                                try {
                                    resetLockStateOnWorker(resetUi = false)
                                    Utils.bitmapToMat(bmp, mat)
                                    val outcome = evaluateFrame(mat)
                                    handleManualEvalOutcome(outcome)
                                } catch (t: Throwable) {
                                    AppLogger.logError("Lỗi chấm lẻ từ ImageCapture", t)
                                    mainHandler.post {
                                        if (!isDestroyed && !isFinishing) {
                                            isProcessing = false
                                            btnCapture.isEnabled = true
                                            setGuideStyle("❌ Lỗi xử lý ảnh — hãy thử lại", "#FFEBEE", "#C62828")
                                        }
                                    }
                                } finally {
                                    mat.release()
                                }
                            }
                        } else {
                            isProcessing = false
                            btnCapture.isEnabled = true
                            tvGuide.text = "Duỗi thật phẳng tờ phiếu!"
                        }
                    }

                    override fun onError(exception: ImageCaptureException) {
                        isProcessing = false
                        btnCapture.isEnabled = true
                        tvGuide.text = "Duỗi thật phẳng tờ phiếu!"
                        Toast.makeText(applicationContext, "Lỗi chụp ảnh: ${exception.message}", Toast.LENGTH_SHORT).show()
                    }
                }
            )
        }
        manualCaptureRunnable = task
        // Cho Camera 550ms để khóa nét trước khi chụp thủ công
        mainHandler.postDelayed(task, 550L)
    }

    private fun imageProxyToCroppedBitmap(image: ImageProxy): Bitmap? {
        return try {
            val buffer = image.planes[0].buffer
            val bytes = ByteArray(buffer.remaining())
            buffer.get(bytes)

            var bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
            val rotationDegrees = image.imageInfo.rotationDegrees
            if (rotationDegrees != 0) {
                val matrix = Matrix()
                matrix.postRotate(rotationDegrees.toFloat())
                bitmap = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
            }

            val viewW = previewView.width
            val viewH = previewView.height
            if (viewW > 0 && viewH > 0) {
                val viewRatio = viewW.toFloat() / viewH.toFloat()
                val bmpRatio = bitmap.width.toFloat() / bitmap.height.toFloat()
                if (bmpRatio > viewRatio) {
                    val targetW = min(bitmap.width, (bitmap.height * viewRatio).toInt())
                    val startX = (bitmap.width - targetW) / 2
                    bitmap = Bitmap.createBitmap(bitmap, startX, 0, targetW, bitmap.height)
                } else {
                    val targetH = min(bitmap.height, (bitmap.width / viewRatio).toInt())
                    val startY = (bitmap.height - targetH) / 2
                    bitmap = Bitmap.createBitmap(bitmap, 0, startY, bitmap.width, targetH)
                }
            }
            bitmap
        } catch (_: Throwable) {
            null
        }
    }

    /**
     * Dừng màn hình và hiển thị trực tiếp tờ phiếu đã khoanh Xanh/Đỏ/Vàng + Điểm số giống QM2025 v1.5.8
     * để giáo viên tích đúng/sai và ghi điểm vào phiếu giấy trước khi bấm [X] quét tờ tiếp theo.
     */
    private fun showFrozenResult(
        annotatedBitmap: Bitmap,
        displayCode: String,
        scoreDetail: DetailedScoreResult
    ) {
        isFrozen = true
        isProcessing = false
        btnCapture.isEnabled = true

        cornerOverlayView.setCornerLockState(false)
        progressScanLock.progress = 0
        progressScanLock.visibility = View.GONE

        ivGradedResult.setImageBitmap(annotatedBitmap)
        ivGradedResult.visibility = View.VISIBLE
        cornerOverlayView.visibility = View.GONE

        layoutScanControls.visibility = View.GONE
        layoutResultControls.visibility = View.VISIBLE

        setGuideStyle(
            text = "✅ Đã chấm xong (Mã đề: $displayCode)! Ghi điểm vào phiếu rồi bấm [ĐÓNG / CHẤM TIẾP]",
            bgHex = "#E8F5E9",
            textHex = "#1B5E20"
        )
        tvFrozenSummary.text = String.format(
            Locale.US,
            "Mã đề: %s  |  P1: %.2f   P2: %.2f   P3: %.2f  |  Tổng: %.2f đ",
            displayCode,
            scoreDetail.scorePart1,
            scoreDetail.scorePart2,
            scoreDetail.scorePart3,
            scoreDetail.totalScore
        )
    }

    private fun unfreezeAndResumeScan(switchToAlignmentMode: Boolean = false) {
        if (switchToAlignmentMode) {
            isAutoGradingEnabled = false
        }
        ivGradedResult.visibility = View.GONE
        cornerOverlayView.visibility = View.VISIBLE
        cornerOverlayView.setCornerLockState(false)
        progressScanLock.progress = 0
        progressScanLock.visibility = View.GONE
        layoutResultControls.visibility = View.GONE
        layoutScanControls.visibility = View.VISIBLE
        updateAutoGradeModeUi()

        runOnCamera {
            resetLockStateOnWorker(resetUi = false)
        }
        triggerCameraAutoFocus(force = true)

        // Tạm trễ 1100ms sau khi đóng để giáo viên rút tờ phiếu cũ ra và Camera lấy nét lại tờ mới
        resumeScanTimestamp = System.currentTimeMillis() + 1100L
        isFrozen = false
        isProcessing = false
    }

    private fun playBeep() {
        if (!isSoundEnabled) return
        try {
            val toneGen = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 100)
            toneGen.startTone(ToneGenerator.TONE_PROP_BEEP, 150)
            mainHandler.postDelayed({ toneGen.release() }, 250L)
        } catch (_: Exception) {
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        mainHandler.removeCallbacks(autoScanRunnable)
        manualCaptureRunnable?.let { mainHandler.removeCallbacks(it) }
        manualPending = false
        try {
            if (!cameraExecutor.isShutdown) {
                cameraExecutor.execute {
                    resetLockStateOnWorker(resetUi = false)
                }
            } else {
                previousCandidate?.release()
                previousCandidate = null
            }
        } catch (_: Exception) {
            previousCandidate?.release()
            previousCandidate = null
        }
        cameraExecutor.shutdown()
    }
}
