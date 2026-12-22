# Quy tắc phát triển & Quy ước dự án (`DEVELOPMENT_RULES.md`)

Tài liệu này quy định các nguyên tắc bắt buộc khi phát triển, bảo trì hoặc rà soát mã nguồn dự án **ChamThiTN2025**.

---

## 1. Quy tắc bảo vệ thuật toán OMR đang hoạt động ổn định
- **Không phá vỡ mẫu phiếu cũ**: Khi thêm mẫu phiếu mới hoặc tinh chỉnh thuật toán cho một mẫu phiếu cụ thể (ví dụ `KT_15P_TOAN` hay `PHIEU_TN_12_HOA_BINH`), **tuyệt đối không** thay đổi ngưỡng hay logic chung làm ảnh hưởng đến các mẫu phiếu đã hoạt động ổn định (`QM_2025_A4`, `BO_GD_2025_CV1239_TL_4SO`, v.v.).
- **Phân nhánh theo `template.id`**: Mọi tùy biến đặc thù (như `minAnchors`, `BubbleGraders.gradePart3InnerCore`, nội suy hàng neo ngang...) phải được tách nhánh rõ ràng theo `template.id` hoặc cờ riêng trên `SheetTemplate`.
- **Kiểm chứng bằng tọa độ thực tế**: Trước khi đưa tọa độ mẫu phiếu mới vào `core/template/modules/`, phải đối chiếu và vẽ kiểm tra trực quan toàn bộ tâm ô tô trên ảnh mẫu chuẩn và ảnh chụp thực tế.

---

## 2. Quy tắc quản lý bộ nhớ OpenCV (`Mat`) & Đa luồng
- Mọi đối tượng `org.opencv.core.Mat` được tạo ra trong `ScannerActivity`, `SheetEngine`, `SubBlockWarper`, `CornerDetector`, `BubbleGraders` phải được giải phóng bằng `.release()` ngay khi không còn sử dụng (kể cả trong các nhánh `return` sớm hoặc `catch`).
- Xử lý frame camera trong `ScannerActivity` chạy trên `cameraExecutor` (background thread); chỉ cập nhật UI trên `mainHandler.post { ... }` và kiểm tra trạng thái `isFrozen` / `isFinishing` trước khi thao tác view.

---

## 3. Quy ước dữ liệu & tương thích ngược
- **Số báo danh (SBD) & Mã đề**:
  - Hỗ trợ cả mã đề 3 chữ số (`101`, `210`...) và 4 chữ số (`1210`, `0101`...).
  - Không giới hạn cứng `maxLength="3"` trên giao diện nhập/sửa mã đề (`EditAnswerKeyActivity`, `AnswerKeyListActivity`).
  - `ExcelAnswerParser` phải giữ nguyên mã đề 4 số khi đọc từ Excel/CSV (chỉ đệm số `0` ở đầu nếu mã đề có 1–2 chữ số).
- **Đáp án Phần III (Trả lời ngắn)**:
  - Chuẩn hóa dấu phẩy `,` và dấu chấm `.` khi lưu và khi chấm (`canonicalPart3Key`, `isPart3Match`).
  - So khớp theo cả chuỗi lẫn giá trị số (ví dụ `"5"` khớp `"5.0"`, `"-3.5"` khớp `"-3,50"`), nhưng bài tô lỗi (`'?'`) luôn tính sai.
- **Tài nguyên mẫu phiếu (`assets/templates/`)**:
  - Mỗi mẫu phiếu đăng ký trong `TemplateRegistry` bắt buộc phải có đủ cả file ảnh xem trước (`<templateId>.png`) và file PDF để tải/in (`<templateId>.pdf`).

---

## 4. Quy ước đặt tên & cấu trúc code
- **Package**: `com.chamthi.tn2025.<layer>` (`core.omr`, `core.template`, `data.db`, `data.excel`, `ui`, `util`).
- **Ngôn ngữ hiển thị & log**: Tiếng Việt có dấu rõ ràng cho UI/Toast/Dialog và `AppLogger` để giáo viên dễ theo dõi khi cần kiểm tra Nhật ký.
- **FileProvider**: Khi chia sẻ ảnh, PDF hoặc Excel ra ngoài (Zalo, Drive, Máy in), luôn dùng `FileProvider` (`${packageName}.fileprovider`) kèm `Intent.FLAG_GRANT_READ_URI_PERMISSION`.

---

## 5. Quy trình phát hành phiên bản & cập nhật tài liệu (BẮT BUỘC)
Sau **mỗi lần trao đổi chỉnh sửa phần mềm** hoặc nâng cấp tính năng:
1. Cập nhật `versionCode` (+1) và `versionName` trong `app/build.gradle` và dòng phiên bản hiển thị trong `app/src/main/res/layout/activity_main.xml`.
2. Build kiểm tra thành công bằng `build_apk.bat assembleDebug`, xuất file `ChamThiTracNghiem_vX.Y.Z.apk` và file sao lưu `ChamThiTN2025_backup_vX.Y.Z.zip`.
3. **Cập nhật bộ tài liệu Markdown trong `docs/`**:
   - Ghi nhận thay đổi mới vào [`docs/CHANGELOG.md`](CHANGELOG.md).
   - Ghi tóm tắt yêu cầu & kết quả trao đổi vào [`docs/CHAT_HISTORY.md`](CHAT_HISTORY.md).
   - Nếu có thêm/sửa tính năng hoặc mẫu phiếu, cập nhật [`docs/FEATURES.md`](FEATURES.md).
   - Nếu có quy ước kỹ thuật mới, cập nhật ngay vào file `docs/DEVELOPMENT_RULES.md` này.
4. **Quy tắc gửi kế hoạch / tài liệu để đối chiếu (DevX)**:
   - Mọi bản kế hoạch (`implementation_plan.md`) hoặc tài liệu cần gửi bên thứ hai kiểm tra **phải được lưu trực tiếp vào thư mục `docs/` của dự án** (`H:\Cac du an\App cham thi tren androi\ChamThiTN2025\docs\...`).
   - Khi trả lời người dùng, luôn kèm sẵn **đoạn văn đầy đủ thông tin (đường dẫn dự án, đường dẫn file cần đọc, yêu cầu chỉ đọc)** để người dùng copy và chuyển đi ngay mà không phải hỏi lại.
