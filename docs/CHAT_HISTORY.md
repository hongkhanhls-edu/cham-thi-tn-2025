# Lịch sử trao đổi & Quyết định kỹ thuật (`CHAT_HISTORY.md`)

Tài liệu tóm tắt các yêu cầu từ tác giả (Hồng Khánh) và các phân tích, quyết định kỹ thuật tương ứng qua từng phiên làm việc.

---

## Phiên 1 — 2026-11-07 → 2026-11-08: Chia sẻ ảnh bài chấm lên Zalo & Phân tích ảnh thực tế
- **Yêu cầu**: Cho phép vào danh sách bài đã chấm chọn 1 hoặc nhiều ảnh bài làm để chia sẻ trực tiếp lên Zalo; cung cấp bộ ảnh chụp thực tế nhiều loại phiếu (tô nhòe, nghiêng, mờ) để nghiên cứu tối ưu.
- **Kết quả**: Bổ sung chế độ chọn nhiều ảnh & chia sẻ Zalo trong `GradedListActivity`; cải thiện độ ổn định nhận diện trên ảnh thực tế.

---

## Phiên 2 — 2026-11-09 (Sáng): Phân tích & Tối ưu mẫu Kiểm tra 15 phút (`KT_15P_TOAN`)
- **Yêu cầu**: Phân tích 12 ảnh thực tế chấm phiếu 15 phút (`New folder (5)`), tìm nguyên nhân Phần III (Trả lời ngắn) lúc đúng lúc sai rồi mới viết code sửa.
- **Phát hiện & Giải pháp**:
  - Do Phần III phiếu 15 phút có chữ số/khung sát mép ô tô và giấy dễ cong nhẹ, đã bổ sung `gradePart3InnerCore`, nội suy neo ngang trong `SheetEngine`, nâng `minAnchors = 12`, và thêm so khớp giá trị số `isPart3Match`.
  - Đóng gói thành bản **`v1.3.14`**.

---

## Phiên 3 — 2026-11-09 (Chiều): Nút Hướng dẫn sử dụng & Video YouTube
- **Yêu cầu**: Soạn lời giới thiệu video YouTube, thêm nút **Hướng dẫn sử dụng** trên màn hình chính hiển thị 3 mục (Zalo Hồng Khánh `0396 888 984`, link video App chấm thi, link video App ký sổ đầu bài), không sửa chức năng khác, nâng cấp lên **`v1.4.0`**.
- **Kết quả**: Cập nhật `MainActivity` + `activity_main.xml` và đóng gói `v1.4.0`.

---

## Phiên 4 — 2026-11-09 (Tối): Bổ sung Phiếu TN 12 - Hòa Bình (SBD 6 số)
- **Yêu cầu**: Thêm mẫu phiếu mới từ `mau 12\` (gồm 2 file PDF: bản màu hồng và bản đen trắng), giải thích ảnh hưởng của màu hồng/đen trắng và chữ số in sẵn `1, 2, 3...` trong vòng tròn SBD/Mã đề.
- **Kết quả**: Phân tích cấu trúc 562 ô tô, tạo `PhieuTN12HoaBinhModule.kt`, đăng ký vào hệ thống và đóng gói **`v1.4.1`**.

---

## Phiên 5 — 2026-11-09 (Khuya): Sửa thiếu PDF/PNG mẫu Hòa Bình & lỗi cắt 3 số Mã đề
- **Yêu cầu**: Sửa lỗi bấm xem/tải mẫu phiếu báo *"Chưa có ảnh xem trước cho mẫu này!"* và lỗi nạp mã đề 4 số (`1210..1213`) nhưng màn hình sửa đáp án chỉ hiện 3 số (`121`).
- **Kết quả**:
  - Bổ sung `.png` và 2 bản `.pdf` (Màu Hồng + Đen Trắng) cho `PHIEU_TN_12_HOA_BINH`.
  - Gỡ giới hạn `maxLength="3"` trên `etKeyCode`, hỗ trợ mã đề 3–4 chữ số xuyên suốt từ giao diện nhập liệu đến `ScannerActivity`.
  - Đóng gói bản **`v1.4.2`**.

---

## Phiên 6 — 2026-12-18: Soạn prompt rà soát cho DevX, Dọn dẹp dự án & Lập bộ tài liệu MD
- **Yêu cầu**:
  1. Soạn đoạn văn gửi DevX rà soát mã nguồn ở chế độ **chỉ đọc** (tuyệt đối không sửa file).
  2. Dọn dẹp các file/thư mục rác, bản APK/ZIP backup cũ để thư mục gọn gàng.
  3. Tạo bộ file `.md` về quy tắc phát triển, tính năng, lịch sử cải tiến, lịch sử trao đổi và duy trì cập nhật sau mỗi lần chỉnh sửa.
- **Kết quả**:
  - Xóa 129 mục rác/bản cũ (`v1.3.1`–`v1.4.1`, log lỗi, `temp_frames`, ảnh debug), giải phóng ~2.38 GB.
  - Tạo đầy đủ `README.md` và `docs/DEVELOPMENT_RULES.md`, `docs/FEATURES.md`, `docs/CHANGELOG.md`, `docs/CHAT_HISTORY.md`.

---

## Phiên 7 — 2026-12-18 (Chiều): Rà soát chéo & Nâng cấp toàn diện lên `v1.5.0`
- **Yêu cầu**: Đối chiếu báo cáo rà soát mã nguồn (chỉ đọc) từ DevX, chọn lọc các điểm đúng và an toàn theo Phương án 1 để sửa triệt để lỗi crash, rò rỉ bộ nhớ `Mat`, sai điểm âm thầm và tối ưu hiệu năng/Android 10–14+.
- **Kết quả**:
  - Triển khai trọn vẹn Đợt 1 (`C1–C10`), Đợt 3 (`P1–P13`), `A5a`, `A6`, `A10` (giữ nguyên các ngưỡng/tỷ lệ OMR đã hiệu chuẩn của 6 mẫu phiếu).
  - Bổ sung kiểm soát `C10` bằng mở rộng đồng tâm giữ nguyên khung `0.14` của overlay, giữ chuẩn CSV UTF-8 BOM không chèn `sep=`, nâng DB lên `v2` giữ nguyên dữ liệu cũ.
  - Đóng gói bản **`v1.5.0`** (`versionCode 148`).
