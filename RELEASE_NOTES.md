## MonitorBox Lite v3.0.6 — Cơ chế mở Windows Firewall chuẩn `v2.5.1` (`netsh advfirewall`) & Sửa OTA Android

### Các sửa lỗi & nâng cấp trong `v3.0.6`
- **🛡 Làm lại cơ chế mở Windows Firewall chuẩn như `v2.5.1`:**
  - Dùng `netsh advfirewall firewall add rule` trực tiếp qua file script tạm (tránh lỗi thoát ký tự PowerShell và chậm/lỗi module NetSecurity), xóa triệt để mọi rule `Block` tự sinh của Windows và mở thông đầy đủ **App + TCP `8585` + TCP `8586` + UDP `8586` + UDP `53535`** trên mọi profile mạng (`Private`, `Public`, `Domain` / Tailscale).
  - Bổ sung API `GET /api/firewall/status` kiểm tra trực tiếp trạng thái rule và hiển thị **thanh cảnh báo màu vàng nổi bật ở đầu trang Cài đặt PC** (`🛡 BẮT BUỘC LẦN ĐẦU: Mở khóa Windows Firewall cho điện thoại — 1 click`) giống hệt `v2.5.1`; thanh tự ẩn ngay sau khi mở thông thành công.
- **📱 Bao gồm bản vá OTA Android từ `v3.0.5`:**
  - Bổ sung `OtaInstallReceiver` bắt đúng `PackageInstaller.STATUS_PENDING_USER_ACTION` để tự bật trình cài đặt APK ngay sau khi tải xong.
- **🖥 Bao gồm toàn bộ nâng cấp từ `v3.0.4`:**
  - Tách biệt hoàn toàn thư mục cấu hình (`%APPDATA%\MonitorBoxLite`) và khóa tiến trình (`Local\MonitorBoxLite.Agent`) giúp PC luôn chạy đúng **MonitorBox Lite cổng `8585`**.
  - Cập nhật OTA trực tiếp trên Windows PC (kèm bộ đọc Markdown).
  - Tự quét kết nối cùng Wi-Fi (UDP `53535`) & mặc định Tiếng Việt 100%.

### Các tệp đính kèm
- `MonitorBox-Lite-Windows-v3.0.6.zip` *(khuyên tải trên trình duyệt)*
- `MonitorBox-Lite-Agent-win-x64.exe`
- `MonitorBox-Lite-v3.0.6.apk` *(bản Release đã ký Keystore, package `com.monitorbox.lite`)*
- `SHA256SUMS.txt` & `LICENSE`
