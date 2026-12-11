# UniLife — Ứng dụng Trợ lý học tập sinh viên (Android)

**UniLife** là ứng dụng Android Native (Java + XML) giúp sinh viên quản lý lịch học theo tuần, theo dõi bài tập/deadline, tính điểm GPA và tổ chức ghi chú học tập theo phong cách không gian làm việc liên kết của Notion.

Ứng dụng được thiết kế theo kiến trúc **Offline-First** (hoạt động đầy đủ không cần Internet với SQLite cục bộ) và hỗ trợ **đồng bộ đám mây tùy chọn** đa thiết bị qua Firebase Authentication & Cloud Firestore.

---

## 📥 Tải bản cài đặt dùng thử (APK)

- **Tải trực tiếp tệp cài đặt:** [GitHub Releases (`v1.1.0` — Mới nhất)](https://github.com/amone18emer/Unilife/releases/latest)
- **Cách cài đặt:**
  1. Tải tệp `UniLife-v1.1.0.apk` từ mục **Releases**.
  2. Trên điện thoại Android (`Android 7.0+` / API 24+), mở tệp `.apk` để cài đặt trực tiếp; hoặc kéo thả vào máy ảo Android Studio.

---

## ✨ Tính năng chính

| Mã màn hình | Màn hình | Chức năng nổi bật |
| :---: | :--- | :--- |
| **MH-01** | **Trang chủ (Dashboard)** | Hiển thị tiết học tiếp theo, tối đa 3 deadline sắp đến hạn, ghi chú đã ghim và lưới 4 lối tắt tiện ích. |
| **MH-02** | **Lịch học theo tuần** | Xem thời khóa biểu T2–CN, thêm/sửa/xóa mềm môn học, chạm vào môn xem nhanh Deadline & Ghi chú liên kết. |
| **MH-03** | **Quản lý Deadline** | Thêm/sửa/xóa bài tập, đánh dấu hoàn thành nhanh, lọc theo trạng thái / độ ưu tiên / môn học, cảnh báo quá hạn. |
| **MH-04** | **Tính điểm & GPA** | Quy đổi tự động điểm hệ 10 → điểm chữ & hệ 4, tính GPA trọng số tín chỉ theo từng học kỳ hoặc toàn khóa. |
| **MH-05 & MH-06** | **Ghi chú Notion & Checklist** | 4 mẫu ghi chú nhanh, gán màu thẻ pastel, ghim lên đầu, tìm kiếm tức thời và khối đầu việc Checklist con. |
| **MH-07 & MH-08** | **Tài khoản & Đồng bộ Firebase** | Đăng nhập/Đăng ký Email và đồng bộ hai chiều SQLite ↔ Cloud Firestore (Last-Write-Wins), an toàn khi mất mạng. |

---

## 🛠️ Công nghệ sử dụng

- **Ngôn ngữ & Giao diện:** Java 17, Android XML Views (`AppCompat`, `Material Components`, `ConstraintLayout`, `ListView` + `ViewHolder`).
- **Cơ sở dữ liệu cục bộ:** SQLite thông qua `SQLiteOpenHelper` (`UniLife.db`, 5 bảng chuẩn hóa với `sync_id` UUID và xóa mềm `is_deleted`).
- **Đám mây (tùy chọn):** Firebase Authentication & Cloud Firestore kèm Firestore Security Rules cô lập theo `uid`.
- **Tài liệu đặc tả:** Xem đầy đủ tại [`docs/SRS_UniLife_v1.0.md`](docs/SRS_UniLife_v1.0.md).

---

## 📁 Cấu trúc mã nguồn (`com.unilife.app`)

```text
app/src/main/java/com/unilife/app/
├── activity/   # 8 Activity tương ứng MH-01 đến MH-08
├── adapter/    # Custom Adapter cho ListView (áp dụng mẫu ViewHolder)
├── database/   # UniLifeDbHelper và 5 DAO (Schedule, Deadline, Grade, Note, NoteChecklist)
├── model/      # 5 thực thể dữ liệu kế thừa BaseSyncModel
├── sync/       # FirebaseSyncManager, SyncMapper, SyncPrefs (tách biệt với lõi Offline)
└── utils/      # GpaUtils, DateTimeUtils, NoteTemplateUtils, NavHelper, UiUtils
```

---

## 🚀 Hướng dẫn build & kiểm thử

1. Mở thư mục dự án bằng **Android Studio** (chọn **Gradle JDK 17** trong *Settings → Build Tools → Gradle*).
2. Đợi **Gradle Sync** hoàn tất và nhấn **Run (`Shift + F10`)** trên máy ảo hoặc thiết bị thật (`API 24+`).
3. Chạy kiểm thử tự động từ dòng lệnh:
   ```powershell
   .\gradlew.bat testDebugUnitTest assembleDebug
   ```
