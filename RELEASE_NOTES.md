## MonitorBox Lite v2.5.3 — Trình cài đặt Windows (`Setup.exe`) & Cửa sổ App PC độc lập (Không mở tab trình duyệt)

### Các nâng cấp nổi bật trong `v2.5.3`
- **📦 Trình cài đặt Windows chuyên nghiệp (`MonitorBox-Lite-Setup-v2.5.3.exe`):**
  - Đóng gói bằng Inno Setup 6, tự động cài đặt gọn gàng vào `%LocalAppData%\Programs\MonitorBox Lite`, tạo biểu tượng ngoài **Desktop**, **Start Menu**, tùy chọn **Khởi động cùng Windows** và hỗ trợ **Gỡ cài đặt chuẩn** trong Windows Settings.
  - Tự động đóng bản chạy nền cũ khi nâng cấp và khởi chạy ngay sau khi cài xong.
- **🪟 Cố định mở theo kiểu Ứng dụng Desktop độc lập (App Window Mode):**
  - Cô lập hồ sơ cửa sổ riêng (`%LocalAppData%\MonitorBoxLite\AppShell`) kèm cờ `--app`, `--no-first-run`, `--no-default-browser-check` giúp MonitorBox Lite PC **luôn mở thành cửa sổ App riêng biệt** (không thanh địa chỉ, không tab trình duyệt, có biểu tượng riêng trên Taskbar) ngay cả khi bạn đang mở sẵn Edge / Chrome / Brave / Cốc Cốc.
- **🔄 Tương thích OTA GitHub trực tiếp:** PC OTA tự nhận diện chính xác file agent để cập nhật tự động mà không nhầm với file `Setup.exe`.

### Các tệp đính kèm
- `MonitorBox-Lite-Setup-v2.5.3.exe` *(khuyên dùng — Trình cài đặt Windows)*
- `MonitorBox-Lite-v2.5.3.apk` *(bản Release đã ký Keystore)*
- `MonitorBox-Lite-Windows-v2.5.3.zip` *(bản chạy trực tiếp Portable)*
- `monitorbox-agent-windows-amd64.exe` *(dùng cho OTA tự động)*
- `HUONG-DAN-SU-DUNG.txt`, `config.example.json` & `SHA256SUMS.txt`
