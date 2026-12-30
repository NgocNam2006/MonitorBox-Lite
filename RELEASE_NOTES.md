## MonitorBox Lite v3.0.5 — Sửa lỗi mở trình cài đặt OTA trên Android Mobile

### Các sửa lỗi & nâng cấp trong `v3.0.5`
- **📱 Sửa triệt để lỗi Android tải xong OTA nhưng không bật trình cài đặt APK:**
  - Bổ sung `OtaInstallReceiver` (BroadcastReceiver) xử lý đúng sự kiện `PackageInstaller.STATUS_PENDING_USER_ACTION` để tự động mở hộp thoại xác nhận cài đặt hệ thống Android ngay sau khi tải xong APK (và hỗ trợ cài đặt liền mạch trên Android 12+).
  - Hiển thị thông báo lỗi rõ ràng nếu quá trình cài đặt bị hệ thống từ chối hoặc thiếu quyền cài đặt ứng dụng không rõ nguồn gốc.
- **Giữ nguyên toàn bộ nâng cấp từ `v3.0.4`:**
  - Tách biệt hoàn toàn thư mục cấu hình (`%APPDATA%\MonitorBoxLite`) và khóa tiến trình (`Local\MonitorBoxLite.Agent`) giúp PC luôn chạy đúng **MonitorBox Lite cổng `8585`**.
  - Cập nhật OTA trực tiếp trên Windows PC (kèm bộ đọc Markdown).
  - Tự quét kết nối cùng Wi-Fi (UDP `53535`) & mặc định Tiếng Việt 100%.

### Các tệp đính kèm
- `MonitorBox-Lite-Windows-v3.0.5.zip` *(khuyên tải trên trình duyệt)*
- `MonitorBox-Lite-Agent-win-x64.exe`
- `MonitorBox-Lite-v3.0.5.apk` *(bản Release đã ký Keystore, package `com.monitorbox.lite`)*
- `SHA256SUMS.txt` & `LICENSE`
