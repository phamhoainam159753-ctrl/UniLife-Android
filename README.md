# UniLife — Ứng dụng Trợ lý học tập sinh viên (Android)

**UniLife** là ứng dụng Android Native (Java + XML) giúp sinh viên quản lý lịch học theo tuần, theo dõi bài tập/deadline, tính điểm GPA, nhắc lịch thông minh và tổ chức ghi chú học tập theo phong cách không gian làm việc liên kết của Notion.

Ứng dụng được thiết kế theo kiến trúc **Offline-First** (hoạt động đầy đủ không cần Internet với SQLite cục bộ) và hỗ trợ **đồng bộ đám mây tùy chọn** đa thiết bị qua Firebase Authentication & Cloud Firestore.

---

## 📥 Cài đặt nhanh (3 bước)

1. **Tải tệp cài đặt:** `UniLife-v1.3.0-release.apk` từ [GitHub Releases](https://github.com/amone18emer/Unilife/releases/latest) *(hoặc tệp `.apk` nhóm gửi trực tiếp)*.
2. **Mở tệp `.apk`** trên điện thoại Android (`Android 7.0+` / API 24+) và bấm **Cài đặt**.
3. **Mở UniLife** và sử dụng ngay — **không bắt buộc đăng nhập** *(chỉ đăng nhập Firebase khi muốn đồng bộ dữ liệu nhiều thiết bị)*.

<details>
<summary><strong>Xem thêm chi tiết: Cài trên điện thoại Android (Xử lý chặn nguồn không xác định & Play Protect)</strong></summary>

1. **Cho phép cài ứng dụng ngoài cửa hàng:**
   - Khi mở tệp `.apk`, nếu Android báo *"Vì lý do bảo mật, điện thoại của bạn không được phép cài đặt ứng dụng không xác định"*, bấm **Cài đặt (Settings)** → bật **Cho phép từ nguồn này (Allow from this source)** cho trình duyệt / ứng dụng Tệp vừa mở `.apk` → quay lại bấm **Cài đặt**.
2. **Nếu Google Play Protect hiện cảnh báo:**
   - Vì đây là bản APK đồ án tự ký (không phát hành qua CH Play), Play Protect có thể cảnh báo *"Ứng dụng không xác định"*.
   - Bấm **Thêm chi tiết (More details)** → **Vẫn cài đặt (Install anyway)**.
3. **Cấp quyền thông báo & nhắc lịch chính xác (Android 13+):**
   - Sau khi mở app lần đầu, bấm **Cho phép** khi được hỏi quyền **Thông báo** để nhận nhắc lịch học / deadline đúng giờ và tính năng **Báo lại (Snooze)**.
   - Nếu máy bật chế độ tiết kiệm pin mạnh (Xiaomi, Oppo, Vivo, Realme), vào *Cài đặt → Ứng dụng → UniLife → Pin* → chọn **Không hạn chế** để báo nhắc không bị trễ.
4. **Cập nhật đè từ bản cũ:**
   - Các bản Release từ `v1.3.0` trở đi được ký chung bằng `unilife-team.jks`. Nếu máy đang cài bản **debug** cũ khác chữ ký, hãy **gỡ bản cũ** trước khi cài bản mới (lưu ý: nếu cần giữ dữ liệu, hãy đăng nhập & đồng bộ lên Firebase trước khi gỡ).

</details>

<details>
<summary><strong>Xem thêm chi tiết: Cài trên máy ảo Android Studio / qua ADB</strong></summary>

- **Cách 1 (Kéo thả):** Mở máy ảo Android (AVD, API 24+) trong Android Studio → kéo thẳng tệp `UniLife-v1.3.0-release.apk` thả vào màn hình máy ảo để cài đặt.
- **Cách 2 (Dòng lệnh ADB):** Bật *Gỡ lỗi USB (USB debugging)* trên điện thoại (hoặc mở sẵn máy ảo), sau đó chạy:
  ```powershell
  adb install -r UniLife-v1.3.0-release.apk
  ```
  *(Tham số `-r` cho phép cài đè và giữ nguyên dữ liệu nếu cùng chữ ký).*

</details>

<details>
<summary><strong>Xem thêm chi tiết: Hướng dẫn Build cho thành viên nhóm (Keystore & Gradle)</strong></summary>

1. **Yêu cầu môi trường:** Android Studio mới nhất và **Gradle JDK 17** (*Settings → Build, Execution, Deployment → Build Tools → Gradle*).
2. **Đặt bộ keystore chung (không đẩy lên Git):**
   - Nhận 2 tệp riêng từ nhóm: `unilife-team.jks` và `keystore.properties` *(đã được chặn trong `.gitignore`)*.
   - Chép cả 2 tệp vào **thư mục gốc `UniLife/`** (ngang hàng với `settings.gradle` và `build.gradle`).
   - *(Nếu thiếu 2 tệp này, `app/build.gradle` vẫn tự fallback an toàn để không làm lỗi Gradle Sync).*
3. **Đồng bộ & chạy kiểm thử / build:**
   - Bấm **Sync Project with Gradle Files** trong Android Studio rồi nhấn **Run (`Shift + F10`)**.
   - Hoặc chạy bằng dòng lệnh:
     ```powershell
     .\gradlew.bat testDebugUnitTest assembleRelease
     ```
   - Tệp APK Release đã tối ưu (R8 + thu gọn tài nguyên) xuất ra tại: `app/build/outputs/apk/release/app-release.apk`.

</details>

---

## ✨ Tính năng chính

| Mã màn hình | Màn hình | Chức năng nổi bật |
| :---: | :--- | :--- |
| **Onboarding** | **Giới thiệu nhanh** | Hướng dẫn lần đầu vào app, giới thiệu luồng học tập và thiết lập ban đầu gọn nhẹ. |
| **MH-01** | **Trang chủ (Dashboard)** | Hiển thị tiết học tiếp theo, tối đa 3 deadline sắp đến hạn, ghi chú đã ghim và lưới 4 lối tắt tiện ích. |
| **MH-02** | **Lịch học theo tuần** | Xem thời khóa biểu T2–CN, thêm/sửa/xóa mềm môn học, chạm vào môn xem nhanh Deadline & Ghi chú liên kết. |
| **MH-03** | **Quản lý Deadline** | Thêm/sửa/xóa bài tập, đánh dấu hoàn thành nhanh, lọc theo trạng thái / độ ưu tiên / môn học, cảnh báo quá hạn. |
| **MH-04** | **Tính điểm & GPA** | Quy đổi tự động điểm hệ 10 → điểm chữ & hệ 4, tính GPA trọng số tín chỉ theo từng học kỳ hoặc toàn khóa. |
| **MH-05 & MH-06** | **Ghi chú Notion & Checklist** | 4 mẫu ghi chú nhanh, gán màu thẻ pastel, ghim lên đầu, tìm kiếm tức thời và khối đầu việc Checklist con. |
| **Nhắc lịch** | **Thông báo & Snooze** | Nhắc lịch học / deadline cục bộ qua `AlarmManager`, hỗ trợ tự đặt lại sau khi khởi động máy và nút báo lại (`Snooze`). |
| **MH-07 & MH-08** | **Tài khoản & Đồng bộ Firebase** | Đăng nhập/Đăng ký Email và đồng bộ hai chiều SQLite ↔ Cloud Firestore (Last-Write-Wins), an toàn khi mất mạng. |

---

## 🛠️ Công nghệ sử dụng

- **Ngôn ngữ & Giao diện:** Java 17, Android XML Views (`AppCompat`, `Material Components`, `ConstraintLayout`, `ListView` + `ViewHolder`).
- **Cơ sở dữ liệu cục bộ:** SQLite thông qua `SQLiteOpenHelper` (`UniLife.db`, 5 bảng chuẩn hóa với `sync_id` UUID và xóa mềm `is_deleted`).
- **Đám mây (tùy chọn):** Firebase Authentication & Cloud Firestore kèm Firestore Security Rules cô lập theo `uid`.
- **Tối ưu bản phát hành:** R8 minification, resource shrinking (`shrinkResources true`) và chữ ký chung `unilife-team.jks`.
- **Tài liệu đặc tả:** Xem đầy đủ tại [`docs/SRS_UniLife_v1.0.md`](docs/SRS_UniLife_v1.0.md).

---

## 📁 Cấu trúc mã nguồn (`com.unilife.app`)

```text
app/src/main/java/com/unilife/app/
├── activity/   # Onboarding + 8 Activity tương ứng MH-01 đến MH-08
├── adapter/    # Custom Adapter cho ListView (áp dụng mẫu ViewHolder)
├── database/   # UniLifeDbHelper và 5 DAO (Schedule, Deadline, Grade, Note, NoteChecklist)
├── model/      # 5 thực thể dữ liệu kế thừa BaseSyncModel
├── reminder/   # ReminderAlarmReceiver & SnoozePickerActivity (nhắc lịch thông minh)
├── sync/       # FirebaseSyncManager, SyncMapper, SyncPrefs (tách biệt với lõi Offline)
└── utils/      # GpaUtils, DateTimeUtils, NoteTemplateUtils, NavHelper, ThemeManager, UiUtils
```
