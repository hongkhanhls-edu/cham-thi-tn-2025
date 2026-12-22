# Lịch sử phát triển & Cải tiến phần mềm (`CHANGELOG.md`)

Ghi lại toàn bộ quá trình nâng cấp, tối ưu thuật toán và sửa lỗi của ứng dụng **ChamThiTN2025**.

---

## [v1.5.0] — 2026-12-18
### Sửa lỗi nghiêm trọng & Rò rỉ bộ nhớ (Đợt 1)
- **Chống treo nút CHẤM LẺ & `RejectedExecutionException`** (`ScannerActivity`):
  - Bọc `try / catch / finally` cho cả 2 nhánh xử lý của `manualCaptureAndGrade()`, luôn `mat?.release()` và phục hồi trạng thái nút bấm khi có lỗi.
  - Thêm helper `runOnCamera`, lưu `manualCaptureRunnable` để hủy đúng lúc trong `onPause()` / `onDestroy()`.
  - Bọc `evaluateFrame()` với `keepCanvas` và `SheetEngine.processSheet()`, `CornerDetector`, `BubbleGraders` bằng `try / finally` giải phóng toàn bộ OpenCV `Mat`.
- **Sửa lỗi lưới Phần I phiếu 15 phút (`C4`)**: `BubbleGraders.gradePart1` nhận `physicalRows = block.gridRows` riêng biệt với `questionCount` để không lệch lưới khi đặt `numPart1 < 12`.
- **Chặn cấu hình vượt năng lực mẫu (`C5`)**: Thêm `SheetTemplate.maxCapacity()` và kiểm tra tại `NewQuizActivity`, chặn lưu nếu vượt số câu tối đa của mẫu phiếu hoặc bật phần không có trên mẫu (như Phần III trên phiếu Rọc Phách).
- **Sửa lỗi đọc chữ "ĐÚNG" thành SAI trong Excel 1-sheet & CSV (`C6`)**: Gom `parseBool()` chuẩn hóa bỏ dấu (NFD) dùng chung cho multi-sheet, single-sheet và CSV; kiểm tra magic bytes file `.xls` cũ; hỗ trợ dấu ngoặc kép CSV và tên sheet có dấu.
- **Sửa lỗi trùng Mã đề & sinh đáp án rỗng Phần II (`C7`, `C8`)**:
  - `EditAnswerKeyActivity.Part2Adapter`: bỏ `getOrPut` trong `onBindViewHolder`, lọc bỏ map con rỗng khi lưu.
  - Kiểm tra trùng mã đề trước khi lưu và hỏi xác nhận ghi đè; validate đáp án Phần III (`≤ 4` ký tự, đúng định dạng số).
- **Sửa sắp xếp ngày tạo bài (`C9`)**: Nâng `QuizDatabaseHelper` lên `version = 2` với migration giữ nguyên dữ liệu (`ALTER TABLE quizzes ADD COLUMN created_at_ms` + backfill từ `created_at`), bổ sung `Quiz.createdAtMs` và bảo toàn khi sửa bài.
- **Sửa fallback tìm góc `0.28` (`C10`) & ma trận suy biến (`A10`)**:
  - Giữ nguyên layout `0.14` khớp khung xanh overlay, dùng cơ chế mở rộng đồng tâm (`expand-around-centers`) cho fallback `0.28`.
  - `SubBlockWarper` kiểm tra `Core.invert` (`abs(det) >= 1e-6`), trả `null` để bỏ qua frame suy biến.

### Cải tiến cấu trúc, Hiệu năng & Android 10–14 (Đợt 2 & 3)
- **Kiến trúc mẫu phiếu (`A6`)**: Thay hard-code `template.id` trong `SheetEngine` / `ScannerActivity` bằng thuộc tính trên `SheetTemplate` (`AnchorRefineMode`, `numberedBubbles`, `part3InnerCore`, `minAnchors`, `examCodeWidthFromAnchor`).
- **Tối ưu hiệu năng & Bộ nhớ (`P1`, `P3`, `P4`)**:
  - Cache `@Volatile cachedKeyCodes` trong `ScannerActivity`; chế độ Căn chỉnh dùng `onlyExamCode = true` bỏ qua chấm P1/P2/P3 & SBD; dừng `autoScanRunnable` trong `onPause()`.
  - Thay `IntArray.sort()` trong `computeBubbleScore` bằng histogram 256 mức; decode ảnh thumbnail bằng `inSampleSize = 2` và `recycle()` ảnh cũ trong `GradedListActivity` & `TemplateHelper`.
- **Scoped Storage, Chia sẻ & Dọn rác (`P5–P12`)**:
  - Lưu file Downloads qua `MediaStore.Downloads` trên Android 10–14+ (`AppLogger.saveFileToDownloads`), thu hẹp `file_paths.xml`, bổ sung `ClipData` cho mọi intent chia sẻ, import Excel trên background thread (`lifecycleScope` + SQLite transaction), xóa file ảnh khi xóa bài (`deleteQuiz`), xoay log `2 MB` và chỉnh `CrashHandler` chuyển tiếp `defaultHandler`.

---

## [v1.4.2] — 2026-11-09
### Đã thêm & Cải tiến
- **Bổ sung ảnh xem trước & PDF in cho mẫu `PHIEU_TN_12_HOA_BINH`**:
  - Thêm `assets/templates/PHIEU_TN_12_HOA_BINH.png`, `PHIEU_TN_12_HOA_BINH.pdf` (màu hồng chuẩn) và `PHIEU_TN_12_HOA_BINH_BW.pdf` (đen trắng tiết kiệm mực).
  - Nâng cấp `TemplateHelper.exportAndShareTemplatePdf` cho phép chọn tải Bản Màu Hồng hoặc Bản Đen Trắng khi xuất PDF mẫu Hòa Bình.
- **Sửa lỗi cắt Mã đề 4 chữ số còn 3 chữ số**:
  - Sửa `android:maxLength="3"` thành `maxLength="6"` và mở rộng chiều ngang `etKeyCode` trong `activity_edit_answer_key.xml`.
  - Cập nhật `EditAnswerKeyActivity` và `AnswerKeyListActivity` hỗ trợ đầy đủ cả mã đề 3 số và 4 số (bao gồm cả nút tạo nhanh mã đề mẫu `1001..1004` cho phiếu 4 số).
  - Nâng cấp logic đối sánh mã đề trong `ScannerActivity` để khớp linh hoạt khi giáo viên nạp file Excel mã đề 4 số (`1210..1213`) trên phiếu 3 cột Mã đề hoặc 4 cột Mã đề.
  - Cập nhật `QuizDetailActivity` hiển thị đúng số chữ số SBD và Mã đề theo từng mẫu phiếu.

---

## [v1.4.1] — 2026-11-09
### Đã thêm & Cải tiến
- **Tích hợp mẫu phiếu mới `PHIEU_TN_12_HOA_BINH` ("PHIẾU TN 12 - Hoa Binh (SBD 6 số)")**:
  - Tạo `PhieuTN12HoaBinhModule.kt` với tọa độ hiệu chuẩn chính xác 562 tâm ô tròn trên cả bản Màu Hồng và bản Đen Trắng.
  - Đăng ký mẫu phiếu vào `TemplateRegistry`, `SheetEngine`, `ScannerActivity` (`minAnchors = 0`) và `NewQuizActivity`.

---

## [v1.4.0] — 2026-11-09
### Đã thêm
- **Nút "Hướng dẫn sử dụng & Liên hệ tác giả"** trên `MainActivity` (`activity_main.xml`):
  - Bấm vào mở hộp thoại với 3 liên kết trực tiếp: Zalo Hồng Khánh (`0396 888 984`), Video YouTube hướng dẫn App chấm thi trắc nghiệm, và Video YouTube App ký sổ đầu bài.

---

## [v1.3.14] — 2026-11-09
### Cải tiến thuật toán (Chuyên sâu cho mẫu Kiểm tra 15 phút `KT_15P_TOAN`)
- **Nâng cấp nhận diện Phần III (Trả lời ngắn)**:
  - Thêm `BubbleGraders.gradePart3InnerCore` tập trung lấy mẫu vùng lõi bên trong vòng tròn, giảm nhiễu viền chữ số/lưới in.
  - Bổ sung nội suy hàng điểm neo ngang trong `SheetEngine.kt` để định vị chính xác hơn các khối Phần III khi giấy hơi cong hoặc nghiêng.
  - Đặt ngưỡng `minAnchors = 12` cho `KT_15P_TOAN` trong `ScannerActivity.kt` để loại bỏ khung hình bắt nhầm góc.
- **Chuẩn hóa so khớp đáp án số Phần III**:
  - Thêm `isPart3Match` và `canonicalPart3Key` trong `ExamScoreCalculator.kt` và `ExcelAnswerParser.kt` để so khớp giá trị số chính xác (ví dụ `5` = `5.0`, `-0.5` = `-0,5`) và tránh lỗi làm tròn số thực từ Excel.

---

## [v1.3.1 – v1.3.13] — 2026-11-07 → 2026-11-09
### Các mốc chính đã hoàn thiện trước đó
- Xây dựng lõi OMR (`CornerDetector`, `SubBlockWarper`, `LocalAnchorFinder`, `BubbleGraders`, `SheetEngine`) và cơ chế Auto-Grade khóa nét 2 frame liên tiếp.
- Hỗ trợ các mẫu phiếu `QM_2025_A4`, `QM_2025_A4_DS_TL_NG`, `BO_GD_2025_CV1239_TL_4SO` (SBD 8 số / Mã đề 4 số), `QM_2025_A4_PHACH_STT_30_04_00` (phiếu rọc phách), và `KT_15P_TOAN`.
- Thêm tính năng chọn 1 hoặc nhiều ảnh bài đã chấm trong `GradedListActivity` để chia sẻ trực tiếp lên Zalo.
- Hoàn thiện bộ đọc/xuất Excel đa sheet (`ExcelAnswerParser`, `ExcelExporter`) và hệ thống ghi nhật ký/bắt lỗi (`AppLogger`, `CrashHandler`).
