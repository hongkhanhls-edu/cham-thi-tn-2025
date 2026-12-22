# Kế hoạch Thực thi Hoàn chỉnh — `ChamThiTN2025 v1.5.0` (Phương án 1)

Kế hoạch này đã được rà soát chéo 2 vòng và cập nhật đầy đủ **2 điều chỉnh bắt buộc (`A-1`, `A-2`)**, **4 chốt thiết kế (`B-1`–`B-4`)**, và **các hạng mục bổ sung (`P4`, `P10`, `P13`, `Verification Plan`)** nhằm đảm bảo **zero-diff** trên 6 mẫu phiếu đang hoạt động ổn định.

---

## Quyết định đã chốt

1. **Phạm vi `v1.5.0` (Phương án 1)**:
   - **Làm ngay**: Đợt 1 (`C1–C10`), Đợt 3 (`P1–P13`), `A5a`, `A6`, `A10`.
   - **Hoãn sang đợt kiểm thử đối chứng riêng (test-gated)**: `A1`, `A2`, `A3`, `A5b`, `A7`, `A8`.
2. **C5 (năng lực mẫu phiếu)**: Chặn lưu và báo lỗi rõ số câu tối đa của mẫu phiếu đang chọn.
3. **A5a / A5b (Phần III)**: Giữ nguyên `DEVELOPMENT_RULES.md §3` (so khớp theo giá trị số, chấp nhận `",5" = 0,5`); thêm validate khi nhập (`≤ 4` ký tự, regex `^-?\d*([.,]\d+)?$`, cảnh báo nếu key Excel cũ > 4 ký tự).
4. **P12 (`CrashHandler`)**: Ghi file log lỗi trong `try/catch` rồi chuyển tiếp `defaultHandler?.uncaughtException(...)`, bỏ `startActivity` + `killProcess` liền.
5. **C9 (`created_at_ms`)**: Thêm `createdAtMs: Long` vào `Quiz`, `onCreate`, `onUpgrade` (v1 → v2, không `DROP TABLE`, backfill từ `created_at`), `insertQuiz`, `getAllQuizzes`, `getQuizById`, và `NewQuizActivity` (`editingQuiz.copy(...)`).
6. **P1 & P11**: Cache `@Volatile cachedKeyCodes` (nạp ở `onResume()` + fallback lazy nếu rỗng), và xóa file ảnh (`graded_*` + `raw_*`) ngay trong `deleteQuiz` trước khi xóa 3 bảng DB.

---

## Chi tiết thay đổi theo từng nhóm

### Nhóm 1 — An toàn luồng, bộ nhớ `Mat` & chống Crash (`C1`, `C2`, `C3`, `C10`, `A10`, `P2`, `P12`)
- **`ui/ScannerActivity.kt`**:
  - Tạo helper `runOnCamera(block: () -> Unit)` kiểm tra `!isDestroyed && !isFinishing && !cameraExecutor.isShutdown` + bắt `RejectedExecutionException`, áp dụng cho mọi điểm gọi `cameraExecutor.execute`.
  - Lưu `manualCaptureRunnable`, gọi `mainHandler.removeCallbacks(...)` trong `onDestroy()`.
  - Bọc `try / catch / finally` cho cả 2 nhánh `manualCaptureAndGrade()` (luôn `mat?.release()`, phục hồi `isProcessing = false`, `btnCapture.isEnabled = true`).
  - Bọc `evaluateFrame()` với `keepCanvas` để luôn `result.canonicalCanvas?.release()` khi thoát sớm/lỗi.
- **`core/omr/CornerBoxLayout.kt` & `core/omr/CornerDetector.kt` (`C10`)**:
  - Thêm tham số `boxHeightRatio: Float = 0.14f` vào `CornerBoxLayout.calculate(...)`.
  - Thay trần cứng `coerceIn(40f, 240f)` bằng trần tương đối `minDim * 0.45f` (ví dụ `coerceIn(40f, minDim * 0.45f)`) để fallback `0.28f` thực sự quét vùng rộng hơn trên mọi điện thoại hiện đại.
  - Đổi lần thử 1 trong `detectAndWarp` từ `0.15f` → `0.14f` cho khớp với khung xanh `CornerSquaresOverlayView` (`0.14f`); lần thử 2 dùng `0.28f` làm fallback nội bộ.
  - Bọc `Mat` trung gian trong `CornerDetector.kt`, `LocalAnchorFinder.kt`, `SheetEngine.kt` bằng `try / finally` (`Mat.use { }`).
- **`core/omr/SubBlockWarper.kt` (`A10`)**:
  - Kiểm tra giá trị trả về của `Core.invert(transform, invTransform)` (nếu `abs(det) < 1e-6`, giải phóng `Mat` và trả về `null`); `SheetEngine.processSheet` nếu nhận `null` từ bất kỳ khối nào thì giải phóng và trả về `null` (tránh chấm 0 âm thầm).
- **`util/CrashHandler.kt` (`P12`)**: Bọc `AppLogger.logError` trong `try/catch` rồi chuyển tiếp `defaultHandler?.uncaughtException(thread, throwable)`.

---

### Nhóm 2 — Sửa sai điểm âm thầm & cấu trúc mẫu phiếu (`C4`, `C5`, `C6`, `C7`, `C8`, `A5a`, `A6`)
- **`core/template/SheetTemplate.kt` & các module mẫu phiếu (`A6`, `C5`)**:
  - Thêm `enum class AnchorRefineMode { CORNER_ONLY, GRID_QM, GRID_15P }` và các thuộc tính trên `SheetTemplate`:
    - `QM_2025_A4`, `QM_2025_A4_DS_TL_NG`, `QM_2025_A4_PHACH_STT_30_04_00`: `numberedBubbles=false`, `GRID_QM`, `part3InnerCore=false`, `minAnchors=4`, `examCodeWidthFromAnchor=true`.
    - `BO_GD_2025_CV1239_TL_4SO`, `PHIEU_TN_12_HOA_BINH`: `numberedBubbles=true`, `CORNER_ONLY`, `part3InnerCore=false`, `minAnchors=0`, `examCodeWidthFromAnchor=false` (giữ nguyên `detectedAnchorCount = 20` để zero-diff).
    - `KT_15P_TOAN`: `numberedBubbles=false`, `GRID_15P`, `part3InnerCore=true`, `minAnchors=12`, `examCodeWidthFromAnchor=false`.
  - Thêm `SheetTemplate.maxCapacity()` trả về `(maxP1, maxP2, maxP3)` suy từ `blocks`.
- **`core/omr/BubbleGraders.kt` & `core/omr/SheetEngine.kt` (`C4`)**:
  - Truyền `physicalRows = block.gridRows` vào `gradePart1(...)`, tính `d = thresh.rows() / physicalRows.toDouble()`, clamp `questionCount.coerceAtMost(physicalRows)`.
  - Bọc `try / finally` cho `Mat` trong các hàm `gradePart*`, `gradeCode`, `gradeNumberedCode`.
- **`ui/NewQuizActivity.kt` (`C5`, `P10`)**:
  - Chặn lưu và báo lỗi rõ nếu `numP1/numP2/numP3` vượt `maxCapacity()` hoặc bật phần thi không có trên mẫu phiếu; validate `numP* > 0` và `score* > 0` khi switch bật; cảnh báo xác nhận nếu sửa cấu hình mẫu phiếu/số câu của bài đã có đáp án hoặc bài chấm.
- **`data/excel/ExcelAnswerParser.kt` (`C6`, `P13`)**:
  - Gom `parseBool(raw)` dùng chung cho multi-sheet, single-sheet và CSV (`TRUE_TOKENS = {"Đ","D","TRUE","T","1","ĐÚNG","DUNG","CÓ"}`, `FALSE_TOKENS = {"S","SAI","FALSE","F","0","KHONG"}`; token lạ → `null` + log, không tự gán `false`).
  - Dùng `Normalizer.Form.NFD` bỏ dấu tiếng Việt khi nhận diện tên sheet; quét 3 dòng đầu tìm header; `.use { }` cho `ZipInputStream`; kiểm tra magic bytes `PK` để báo lỗi rõ khi người dùng chọn nhầm file `.xls` cũ; hỗ trợ dấu ngoặc kép CSV.
- **`ui/EditAnswerKeyActivity.kt` (`C7`, `C8`, `A5a`) & `ui/AnswerKeyListActivity.kt` / `ui/QuizDetailActivity.kt` (`P10`)**:
  - `Part2Adapter.onBindViewHolder`: đọc `part2Map[qNum] ?: emptyMap()`, chỉ `getOrPut` khi click, lọc bỏ map con rỗng khi lưu (`C8`).
  - Kiểm tra trùng mã đề (`dup.id != keyCodeId`) trước khi lưu, hỏi xác nhận ghi đè và xóa bản ghi bị ghi đè (`C7`).
  - Cảnh báo Phần III nếu không khớp `^-?\d*([.,]\d+)?$` hoặc dài > 4 ký tự (`A5a`).
  - `AnswerKeyListActivity`: dialog thêm mã dùng đúng `expectedLen` của mẫu; nút tạo nhanh 4 mã đề gắn cảnh báo rõ *"Đây là đáp án mẫu — cần sửa trước khi chấm"*.
  - `QuizDetailActivity`: cảnh báo nếu mã đề đã nạp nhưng chưa có đáp án câu nào.

---

### Nhóm 3 — Database, Hiệu năng, Scoped Storage & UX (`C9`, `P1`, `P3`, `P4`, `P5–P9`, `P11`, `P13`)
- **`data/db/QuizDatabaseHelper.kt` (`C9`, `P11`, `P13`)**:
  - Giữ `applicationContext` trong `QuizDatabaseHelper`.
  - Nâng `DATABASE_VERSION = 2`; `onCreate` và `Quiz` có sẵn `created_at_ms INTEGER DEFAULT 0` (`createdAtMs: Long`); `onUpgrade` dùng `ALTER TABLE quizzes ADD COLUMN created_at_ms INTEGER DEFAULT 0` + backfill bằng `SimpleDateFormat("dd/MM/yyyy HH:mm")` (không `DROP TABLE`); sắp xếp `ORDER BY created_at_ms DESC, rowid DESC`.
  - `NewQuizActivity.kt`: bài mới gán `System.currentTimeMillis()`, sửa bài dùng `editingQuiz.copy(...)` giữ nguyên `createdAtMs`.
  - Tạo helper dùng chung `getRawCounterpartFile(gradedFile)` cho cả `GradedListActivity` và `deleteQuiz(quizId)` (truy vấn `image_path` trước khi xóa 3 bảng).
  - Bọc `Cursor.use { }` và thêm index `idx_key_codes_quiz_id`, `idx_graded_quiz_id`.
- **`ui/ScannerActivity.kt` (`P1`, `P13`)**:
  - Cache `@Volatile cachedKeyCodes` (nạp ở `onResume()`, fallback lazy 1 lần nếu rỗng).
  - Thêm `onlyExamCode: Boolean = false` vào `SheetEngine.processSheet` cho chế độ Căn chỉnh (bỏ qua P1/P2/P3, giữ kiểm tra DB keys).
  - Thêm `onPause()` dừng `autoScanRunnable`; trong `onResume()` gọi `removeCallbacks` rồi khởi động lại nếu `!isFrozen`.
  - Thêm `part3ColAnswers` vào `isSameScanResult()`.
- **`core/omr/BubbleGraders.kt` (`P4`)**:
  - Dùng chung `graySub` trong `gradePart1`/`gradePart2`; gom `transformPointToLargeImage` theo lô bằng `Core.perspectiveTransform`; tối ưu `computeBubbleScore` bằng histogram 256 mức thay cho `IntArray.sort()`.
- **`ui/GradedListActivity.kt` & `core/template/TemplateHelper.kt` (`P3`)**:
  - Decode ảnh bằng `inSampleSize` phù hợp kích thước hiển thị + giải phóng `Bitmap` cũ khi recycle.
- **Scoped Storage, FileProvider, Chia sẻ & Excel (`P5`, `P6`, `P7`, `P8`, `P9`, `P13`)**:
  - Lưu Downloads qua `MediaStore.Downloads` trên API 29+ (giữ `File` cho API 26–28); đổi chữ ký `AppLogger.exportToDownloads` trả về đường dẫn/thông báo hiển thị (`String?`) và cập nhật `CrashReportActivity.kt`.
  - Thu hẹp `res/xml/file_paths.xml` (bỏ `<external-path path="."/>`).
  - Thêm `ClipData` cho mọi `Intent.ACTION_SEND` chia sẻ file qua Zalo; dùng `.use { }`, `sep=,`, và quote CSV trong `ExcelExporter.kt`.
  - Đưa import Excel trong `AnswerKeyListActivity.kt` lên `lifecycleScope.launch(Dispatchers.IO)` + SQLite transaction.
  - Bổ sung thread-safe timestamp & xoay log dung lượng cho `AppLogger.kt`.

---

## Verification Plan
1. **Biên dịch**: Chạy `build_apk.bat assembleDebug` → `BUILD SUCCESSFUL`.
2. **Migration DB**: Cài `v1.4.2` → tạo quiz/đáp án/chấm bài → cài đè `v1.5.0` → còn nguyên dữ liệu, sửa quiz không tụt xuống cuối.
3. **Zero-diff 6 mẫu phiếu**: Đối chứng log trên `New folder (4)`, `New folder (5)` giữa `v1.4.2` và `v1.5.0`.
4. **Kịch bản sửa lỗi**: CHẤM LẺ + Back < 550ms; KT_15P `numPart1 < 12`; Excel/CSV có `"Đúng"/"Sai"` & file `.xls`; Android 10–14 Downloads & Zalo `ClipData`; CrashHandler.
5. **Phát hành `v1.5.0`**: Cập nhật `app/build.gradle` (`versionCode 148`, `versionName "1.5.0"`), `activity_main.xml`, `README.md`, `docs/*`, xuất `ChamThiTracNghiem_v1.5.0.apk` và `ChamThiTN2025_backup_v1.5.0.zip`.
