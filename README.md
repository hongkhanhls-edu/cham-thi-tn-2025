# Chấm Thi Trắc Nghiệm (`ChamThiTN2025`)

Ứng dụng Android chấm bài thi trắc nghiệm OMR bằng camera điện thoại, hỗ trợ cấu trúc đề thi 3 phần theo chuẩn Bộ GD&ĐT 2025 cùng nhiều mẫu phiếu kiểm tra phổ biến tại Việt Nam.

- **Phiên bản hiện tại**: `v1.5.0` (`versionCode: 148`)
- **Application ID**: `com.chamthi.tn2025`
- **Ngôn ngữ & Nền tảng**: Kotlin, Android SDK 34 (`minSdk 26`), CameraX, OpenCV, SQLite
- **Tác giả / Liên hệ Zalo**: Hồng Khánh — `0396 888 984`

---

## 📚 Hệ thống tài liệu dự án (`docs/`)

| Tài liệu | Nội dung |
| :--- | :--- |
| [Quy tắc phát triển & Quy ước](docs/DEVELOPMENT_RULES.md) | Quy ước code, bảo vệ thuật toán OMR, quản lý bộ nhớ OpenCV, quy trình build/đóng gói & cập nhật tài liệu |
| [Tính năng phần mềm](docs/FEATURES.md) | Mô tả chi tiết các tính năng, luồng nghiệp vụ và danh sách 6 mẫu phiếu hỗ trợ |
| [Lịch sử phát triển & Cải tiến](docs/CHANGELOG.md) | Nhật ký nâng cấp, tối ưu thuật toán và sửa lỗi theo từng phiên bản |
| [Lịch sử trao đổi & Yêu cầu](docs/CHAT_HISTORY.md) | Tóm tắt các phiên làm việc, phân tích thực tế và quyết định kỹ thuật từ tác giả |

---

## 🗂️ Cấu trúc thư mục mã nguồn chính

```text
ChamThiTN2025/
├── app/src/main/
│   ├── assets/templates/          # Ảnh xem trước (.png) và file in (.pdf) của các mẫu phiếu
│   ├── java/com/chamthi/tn2025/
│   │   ├── core/omr/              # Lõi OMR: bắt góc, nắn phẳng, neo nội bộ, đọc ô tô, tính điểm
│   │   ├── core/template/         # Định nghĩa mẫu phiếu, TemplateRegistry, TemplateHelper
│   │   │   └── modules/           # Tọa độ neo & biên quang học của từng mẫu phiếu
│   │   ├── data/db/               # SQLite helper (Quiz, KeyCode, GradedStudent)
│   │   ├── data/excel/            # Đọc đáp án (.xlsx/.csv) & xuất bảng điểm Excel
│   │   ├── ui/                    # Các màn hình Activity, Adapter, Overlay
│   │   └── util/                  # AppLogger, CrashHandler
│   └── res/layout/                # Giao diện XML
├── docs/                          # Bộ tài liệu Markdown quản lý dự án
└── build.gradle
```

---

## 🛠️ Hướng dẫn build APK

Từ thư mục gốc `H:\Cac du an\App cham thi tren androi`, chạy:

```bat
build_apk.bat assembleDebug
```

File APK đầu ra nằm tại:
`ChamThiTN2025\app\build\outputs\apk\debug\app-debug.apk`
