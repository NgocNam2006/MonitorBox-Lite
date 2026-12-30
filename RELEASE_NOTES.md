## MonitorBox Lite v3.0.8 — Mở Windows Firewall thuần CMD (`cmd.exe` + `netsh`, không cần PowerShell)

### Các nâng cấp & sửa lỗi trong `v3.0.8`
- **🛡 Mở Windows Firewall thuần qua CMD (`cmd.exe` + `netsh advfirewall`) — không phụ thuộc PowerShell:**
  - Chạy file `.bat` tạm bằng `cmd.exe /c` với quyền Administrator (UAC) và mã hóa UTF-8 (`chcp 65001`), hoạt động ổn định trên mọi máy Windows kể cả máy không có hoặc bị khóa PowerShell và hỗ trợ đường dẫn có dấu tiếng Việt.
  - Tự động xóa mọi rule `Block` cũ của ứng dụng rồi mở thông đồng bộ **App + TCP `8585` + TCP `8586` + UDP `8586` + UDP `53535`** trên mọi profile mạng (`Private`, `Public`, `Domain` / Tailscale).
- **Bao gồm toàn bộ nâng cấp từ `v3.0.4` – `v3.0.7`:**
  - Nút **⏻ Thoát hẳn** ngay trên thanh trên cùng giao diện web cài đặt PC (`http://127.0.0.1:8585`).
  - Sửa triệt để OTA Android tự bật trình cài đặt APK (`OtaInstallReceiver`).
  - Tách biệt hoàn toàn khỏi PhoneBox cũ, luôn chạy đúng cổng `8585` + OTA trực tiếp trên PC + tự quét cùng Wi-Fi + mặc định Tiếng Việt.

### Các tệp đính kèm
- `MonitorBox-Lite-Windows-v3.0.8.zip` *(khuyên tải trên trình duyệt)*
- `MonitorBox-Lite-Agent-win-x64.exe`
- `MonitorBox-Lite-v3.0.8.apk` *(bản Release đã ký Keystore, package `com.monitorbox.lite`)*
- `SHA256SUMS.txt` & `LICENSE`
