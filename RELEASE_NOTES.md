## MonitorBox Lite v3.0.3 — Tự động quét kết nối cùng Wi-Fi (1 chạm) & Mặc định Tiếng Việt hoàn toàn trên cả PC lẫn Mobile

### Các nâng cấp trong `v3.0.3`
- **📶 Tự động quét & kết nối PC cùng mạng Wi-Fi (1 chạm ghép nối):**
  - **Windows Agent:** Thêm dịch vụ phản hồi UDP Discovery (cổng `53535`, đã mở sẵn trong nút 1-click Firewall) cho phép phát hiện PC tức thì trên cùng mạng Wi-Fi và tạo liên kết ghép nối TLS an toàn tự động.
  - **Android App:** Ngay trong hộp thoại **Kết nối máy tính** (kể cả khi chưa ghép nối lần nào), tự động quét và liệt kê các máy tính đang chạy MonitorBox Lite trên cùng Wi-Fi — chỉ cần chạm **Kết nối →** để ghép nối và kết nối ngay lập tức.
- **🇻🇳 Mặc định Tiếng Việt 100% cho cả PC lẫn Mobile:**
  - **Windows PC:** Thiết lập mặc định `CultureInfo("vi")` cho toàn bộ khay hệ thống (System Tray), trang Cài đặt (`http://127.0.0.1:8585`) và cấu hình gốc.
  - **Android Mobile:** Thiết lập mặc định `Locale("vi")` cho cả các hộp thoại Android native lẫn toàn bộ giao diện & widget trên màn hình phụ (bất kể ngôn ngữ hệ thống của điện thoại).

### Các tệp đính kèm
- `MonitorBox-Lite-Windows-v3.0.3.zip` *(khuyên tải trên trình duyệt)*
- `MonitorBox-Lite-Agent-win-x64.exe`
- `MonitorBox-Lite-v3.0.3.apk` *(bản Release đã ký Keystore, package `com.monitorbox.lite`)*
- `SHA256SUMS.txt` & `LICENSE`
