## MonitorBox Lite v1.0.1 — Sửa triệt để Quét QR, Tự động nhận diện IP Tailscale 4 lớp & Mở Firewall 1 Click

### Các sửa lỗi & nâng cấp quan trọng trong `v1.0.1`
- **Sửa triệt để lỗi không nhận IP Tailscale trên Windows (`<your-tailscale-ip>`):**
  - Bổ sung cơ chế **dò IP Tailscale 4 lớp** (`Tailscale` interface → `net.InterfaceAddrs()` bỏ qua cờ Wintun → `tailscale.exe ip -4` → quét `ipconfig`).
  - Loại bỏ hoàn toàn chuỗi giả `<your-tailscale-ip>`; ô URL và **mã QR tự động cập nhật live sau 2 giây** ngay khi Tailscale kết nối (kèm nút chọn nhanh giữa **IP Tailscale `100.x.y.z`** và **IP Wi-Fi LAN `192.168.x.x`**).
- **Sửa triệt để lỗi quét QR trên Android tự thoát ra mà không kết nối:**
  - Chuyển bộ nhận kết quả Camera QR (`registerForActivityResult`) lên cấp `MainActivity` và khóa đầy đủ `configChanges` → giữ 100% dữ liệu sau khi đóng Camera, tự lưu URL + Token và kết nối tức thì.
  - Thêm nút **`Quét QR ngay`** trực tiếp trên thẻ Media khi chưa kết nối và hiển thị rõ trạng thái chẩn đoán (`Đang kết nối...`, `Timeout — Mở Firewall 5353 trên PC`, `Sai Token`).
- **Tích hợp nút `🛡 Mở Firewall 5353 tự động (1 click)` ngay trên Windows App:**
  - Tự kiểm tra quy tắc Windows Defender Firewall cho cổng TCP `5353` và cho phép mở 1 click (hỗ trợ cả mạng Public của Tailscale mà không cần mở PowerShell gõ lệnh tay).

### Các tệp đính kèm
- `monitorbox-agent-windows-amd64.exe` — Ứng dụng Desktop cho Windows 10/11 (64-bit, có icon riêng).
- `MonitorBox-Lite-v1.0.1.apk` — Ứng dụng màn hình phụ ngang cho Android 8.0+.
- `HUONG-DAN-SU-DUNG.txt` — Hướng dẫn cài đặt, kết nối Tailscale & tùy biến lưới 12×6.
- `config.example.json` — Tệp cấu hình mẫu.
- `SHA256SUMS.txt` — Mã kiểm tra toàn vẹn SHA-256.
