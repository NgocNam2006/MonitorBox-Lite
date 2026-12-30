## MonitorBox Lite v3.0.1 — Fix kết nối Firewall/Wi-Fi/Tailscale, Thời tiết KTTV Quốc gia & Việt hóa mặc định toàn App

### Nâng cấp mới trong `v3.0.1`
- **🛡 Fix kết nối Wi-Fi & Tailscale 1 chạm (như MonitorBox cũ):**
  - Bật sẵn chế độ kết nối Wi-Fi / Tailscale ngay từ lần chạy đầu tiên (cổng chính **`8585`**, cổng Wi-Fi/Tailscale **`8586`**).
  - Bổ sung nút **🛡 Mở Windows Firewall (Wi-Fi & Tailscale)** 1 chạm ngay trong trang Cài đặt trên PC: tự động xóa các rule `BLOCK` ngầm của Windows 11 và mở thông cả 2 cổng `8585` & `8586` trên mọi mạng (Private/Public/Tailscale).
- **🌤️ Thời tiết nguồn Trung tâm Dự báo KTTV Quốc gia (`nchmf.gov.vn`):**
  - Ưu tiên gợi ý đầy đủ các tỉnh thành Việt Nam cùng **Quần đảo Hoàng Sa (Đà Nẵng)** và **Quần đảo Trường Sa (Khánh Hòa)** ngay khi gõ tìm kiếm (hỗ trợ gõ không dấu).
  - Tự động lấy dữ liệu thời tiết qua nguồn **KTTV Quốc gia** cho lãnh thổ & biển đảo Việt Nam và hiển thị nhãn nguồn rõ ràng trên widget.
- **🇻🇳 Việt hóa toàn bộ App & Widget mặc định:**
  - Đặt Tiếng Việt (`vi`) làm ngôn ngữ mặc định cho cả giao diện cài đặt Windows, khay hệ thống và toàn bộ các widget trên điện thoại Android (chỉ giữ lại các thuật ngữ kỹ thuật thuần như CPU, GPU, RAM, VRAM, Wi-Fi, Tailscale, USB, QR...).

### Các tệp đính kèm
- `MonitorBox-Lite-Windows-v3.0.1.zip` *(khuyên tải trên trình duyệt)*
- `MonitorBox-Lite-Agent-win-x64.exe`
- `MonitorBox-Lite-v3.0.1.apk` *(bản Release đã ký Keystore, package `com.monitorbox.lite`)*
- `SHA256SUMS.txt` & `LICENSE`
