## MonitorBox Lite v3.0.4 — Cập nhật OTA GitHub trực tiếp trên PC (kèm bộ đọc Markdown), Quét kết nối cùng Wi-Fi & Mặc định Tiếng Việt

### Các nâng cấp & sửa lỗi trong `v3.0.4`
- **🛠️ Sửa lỗi mở nhầm PhoneBox cổng `8765` trên Windows PC:**
  - Tách biệt hoàn toàn thư mục cấu hình (`%APPDATA%\MonitorBoxLite`), thư mục dữ liệu (`%LOCALAPPDATA%\MonitorBoxLite`), shortcut khởi động cùng Windows (`MonitorBoxLite.lnk`) và tiến trình đơn (`Local\MonitorBoxLite.Agent`) khỏi PhoneBox cũ.
  - Đảm bảo khi mở app trên PC sẽ **luôn chạy MonitorBox Lite trên cổng `8585`** (`http://127.0.0.1:8585`, cổng Wi-Fi/Tailscale `8586`) và không bao giờ bị xung đột hay đọc nhầm cấu hình cổng `8765` cũ.
- **🚀 Cập nhật OTA GitHub trực tiếp ngay trên Windows PC (không chuyển qua trình duyệt):**
  - Thêm nút **🔄 Cập nhật OTA** ngay trên thanh trên cùng của giao diện Cài đặt PC (`http://127.0.0.1:8585`) có chấm sáng báo hiệu khi phát hiện phiên bản mới.
  - Hộp thoại cập nhật kính mờ hiện đại kèm **bộ đọc ghi chú phát hành Markdown (`.md`)** và thanh tiến trình **tải trực tiếp file `.exe`**, tự động thay thế và khởi động lại ứng dụng.
- **📶 Tự động quét & kết nối PC cùng mạng Wi-Fi (1 chạm ghép nối):**
  - Tự động phát hiện máy tính đang chạy MonitorBox Lite trên cùng Wi-Fi (UDP Discovery cổng `53535`) ngay trong hộp thoại Kết nối Android — chỉ cần chạm **Kết nối →** để ghép nối tức thì.
- **🇻🇳 Mặc định Tiếng Việt 100% trên cả Windows PC lẫn Android Mobile:**
  - Khóa mặc định ngôn ngữ Tiếng Việt (`vi`) cho cả khay hệ thống Windows, trang Cài đặt PC, hộp thoại Android và toàn bộ widget.

### Các tệp đính kèm
- `MonitorBox-Lite-Windows-v3.0.4.zip` *(khuyên tải trên trình duyệt)*
- `MonitorBox-Lite-Agent-win-x64.exe`
- `MonitorBox-Lite-v3.0.4.apk` *(bản Release đã ký Keystore, package `com.monitorbox.lite`)*
- `SHA256SUMS.txt` & `LICENSE`
