# Tài liệu tính năng phần mềm (`FEATURES.md`)

Tài liệu mô tả đầy đủ các chức năng hiện có của ứng dụng **Chấm Thi Trắc Nghiệm (`ChamThiTN2025`)** tại phiên bản `v1.5.0`.

---

## 1. Quản lý bài chấm (`MainActivity`, `NewQuizActivity`, `QuizDetailActivity`)
- **Tạo bài chấm mới**: Đặt tên bài, chọn mẫu phiếu, tùy chỉnh bật/tắt từng phần thi:
  - **Phần I (Trắc nghiệm ABCD)**: Tùy chỉnh số câu và điểm mỗi câu.
  - **Phần II (Đúng/Sai)**: Tùy chỉnh số câu và thang điểm riêng cho mức đúng 1 ý, 2 ý, 3 ý, 4 ý.
  - **Phần III (Trả lời ngắn / Điền số)**: Tùy chỉnh số câu và điểm mỗi câu.
  - **Quét Số báo danh (SBD)**: Cho phép Bật/Tắt linh hoạt (tự động tắt nếu mẫu phiếu là dạng rọc phách không có ô SBD).
- **Chỉnh sửa & Sao chép bài chấm**: Cho phép sửa cấu hình bài hiện tại hoặc **Tạo lớp mới** (sao chép toàn bộ cấu hình điểm & mẫu phiếu sang bài mới).
- **Xem mẫu phiếu & Tải/In PDF (`TemplateHelper`)**:
  - Xem trước ảnh mẫu phiếu phóng to toàn màn hình.
  - Xuất và chia sẻ file PDF chuẩn A4 (tự động lưu vào thư mục `Downloads` và mở bảng chia sẻ Zalo/Drive/Máy in).
  - Riêng mẫu `PHIEU_TN_12_HOA_BINH` hỗ trợ chọn tải **Bản Màu Hồng** hoặc **Bản Đen Trắng**.

---

## 2. Danh sách 6 mẫu phiếu được hỗ trợ (`TemplateRegistry`)

| ID Mẫu phiếu | Tên hiển thị | SBD | Mã đề | Ghi chú |
| :--- | :--- | :--- | :--- | :--- |
| `QM_2025_A4` | Chuẩn QM 2025 (A4) | 6 chữ số | 3 chữ số | Mẫu chuẩn A4 đầy đủ P1, P2, P3 |
| `QM_2025_A4_DS_TL_NG` | QM 2025 (ĐS & TL Ngắn) | 6 chữ số | 3 chữ số | Biến thể Đúng/Sai & Trả lời ngắn |
| `BO_GD_2025_CV1239_TL_4SO` | Bộ GD 2025 (CV1239 - Mã đề 4 số) | 8 chữ số (hỗ trợ 6 số) | 4 chữ số (hỗ trợ 3 số) | Mẫu công văn 1239/BGDĐT |
| `PHIEU_TN_12_HOA_BINH` | PHIẾU TN 12 - Hoa Binh (SBD 6 số) | 6 chữ số | 3 chữ số | Hỗ trợ cả bản Màu Hồng & Đen Trắng |
| `QM_2025_A4_PHACH_STT_30_04_00` | QM 2025 Rọc Phách (Không SBD) | Không có | 3 chữ số | Dùng cho bài thi rọc phách |
| `KT_15P_TOAN` | Kiểm tra 15 phút (P1 + P3) | 6 chữ số | 3 chữ số | Thuật toán tối ưu riêng cho Phần III lõi trong |

---

## 3. Quản lý đáp án (`AnswerKeyListActivity`, `EditAnswerKeyActivity`, `ExcelAnswerParser`)
- **Nạp đáp án hàng loạt từ Excel/CSV**:
  - Hỗ trợ file `.xlsx` cấu trúc **3 Sheet tách biệt** (Phần I, Phần II, Phần III) hoặc **1 Sheet gộp** và file `.csv`.
  - Hỗ trợ cả mã đề **3 chữ số** và **4 chữ số**; tự động làm sạch số thực Phần III đọc từ Excel (tránh lỗi sai số dấu phẩy động kiểu `7.2999999999999998`).
- **Thêm / Sửa đáp án thủ công**:
  - Nhập mã đề 3–4 chữ số trực tiếp, chỉnh từng câu ở 3 tab Phần I, Phần II, Phần III.
  - Nút **Tạo nhanh 4 mã đề mẫu** (`101..104` cho phiếu 3 số hoặc `1001..1004` cho phiếu 4 số).
- **Xuất file Excel mẫu**: Tạo và chia sẻ file mẫu nhập đáp án chuẩn để giáo viên điền trên máy tính.

---

## 4. Camera quét & Chấm bài OMR (`ScannerActivity`, `core/omr/`)
- **Hai chế độ chấm**:
  - **Tự động khóa nét (`Auto-Grade`)**: Tự động căn 4 góc, kiểm tra độ nét (`sharpnessScore`), đối chiếu 2 khung hình liên tiếp khớp nhau để chốt bài chấm chính xác.
  - **Chụp thủ công**: Người dùng tự bấm nút chụp khi đã căn vừa khung.
- **Kiểm tra điều kiện chặt chẽ trước khi chốt điểm**:
  - Phát hiện thiếu góc / ảnh mờ / thiếu điểm neo (`minAnchors`).
  - Phát hiện tô thừa nhiều ô (`'X'`) hoặc bỏ trống (`'?'`) ở Mã đề và SBD.
  - Chỉ chốt khi Mã đề quét được khớp với danh sách đáp án đã nạp của bài thi.
  - Hỗ trợ linh hoạt giữa mã đề 3 số và 4 số trên phiếu `BO_GD_2025_CV1239_TL_4SO` và `PHIEU_TN_12_HOA_BINH`.
- **Phản hồi trực quan**:
  - Vẽ trực tiếp kết quả đúng/sai (xanh/đỏ), đáp án đúng, SBD, Mã đề và tổng điểm lên ảnh bài làm đã nắn phẳng.
  - Tùy chọn Bật/Tắt âm thanh báo khi chấm xong và Bật/Tắt quét SBD ngay trên màn hình camera.

---

## 5. Quản lý bài đã chấm, Chia sẻ Zalo & Xuất báo cáo (`GradedListActivity`, `ExcelExporter`)
- **Xem danh sách bài đã chấm**: Hiển thị SBD, Mã đề, điểm từng phần và tổng điểm, kèm ảnh bài làm đã chấm.
- **Chọn 1 hoặc nhiều ảnh chia sẻ trực tiếp lên Zalo**: Chế độ chọn nhiều ảnh (`multi-select`) cho phép giáo viên tick chọn một hoặc nhiều ảnh bài làm đã chấm và gửi thẳng sang Zalo hoặc ứng dụng khác.
- **Xuất bảng điểm Excel**: Xuất file `.xlsx` tổng hợp chi tiết điểm từng học sinh (SBD, Mã đề, điểm P1, P2, P3, Tổng điểm) để chia sẻ qua Zalo/Drive.

---

## 6. Hỗ trợ người dùng & Ghi nhật ký (`MainActivity`, `AppLogger`, `CrashHandler`)
- **Hướng dẫn sử dụng & Liên hệ tác giả**: Nút ngay trên màn hình chính mở hộp thoại gồm 3 mục bấm mở trực tiếp:
  1. Liên hệ Zalo tác giả Hồng Khánh (`0396 888 984`).
  2. Video YouTube hướng dẫn sử dụng App chấm thi trắc nghiệm.
  3. Video YouTube hướng dẫn App ký sổ đầu bài.
- **Nhật ký hoạt động (`LogViewerActivity`) & Bắt lỗi toàn cục (`CrashReportActivity`)**: Ghi lại thông số quét thực tế, lỗi đọc Excel/PDF và báo cáo chi tiết nếu ứng dụng gặp sự cố ngoài ý muốn.
