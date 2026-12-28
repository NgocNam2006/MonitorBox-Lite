## MonitorBox Lite v1.1.0 — Tự động tìm & kết nối PC cùng Wi-Fi (1 chạm) + Gỡ triệt để Rule chặn Firewall Windows

### Điểm mới nổi bật trong `v1.1.0`
- **Tự động quét tìm máy tính trong cùng mạng Wi-Fi (không cần quét QR, không cần nhập IP):**
  - Ngay khi mở app trên Android, ứng dụng tự quét mạng Wi-Fi song song bằng cả **UDP Broadcast (`:53535`)** lẫn **quét nhanh dải `/24` HTTP (`:5353`)** (~1.2 giây, xuyên qua cả các router chặn broadcast).
  - Hiển thị trực tiếp nút màu xanh **`⚡ Kết nối <Tên-PC> (Wi-Fi)`** ngay trên màn hình chính của điện thoại → **chạm 1 lần** là tự ghép nối, nhận API Token và lưu đồng thời cả địa chỉ **Wi-Fi LAN** lẫn **Tailscale**!
- **Xóa sạch Rule `BLOCK` ẩn của Windows Defender Firewall (nguyên nhân khiến quét QR không kết nối được):**
  - Trên Windows 11, lần đầu chạy `.exe` tải về thường bị Windows tạo một rule `BLOCK` theo đường dẫn ứng dụng trên mạng Public (đè lên mọi rule mở port thông thường).
  - Bản `v1.1.0` hiển thị thanh cảnh báo ngay trên đầu cửa sổ Windows App: bấm **`🛡 Mở Firewall tự động (1 click)`** sẽ tự xóa sạch các rule `BLOCK` cũ của `monitorbox-agent*.exe` và mở đầy đủ quyền Inbound cho cả ứng dụng, TCP `5353` và UDP `53535`.
- **Chuyển mạch đa đường thông minh (Wi-Fi LAN ↔ Tailscale):**
  - Cả ghép nối 1 chạm qua Wi-Fi lẫn quét mã QR giờ đây đều lưu **toàn bộ danh sách địa chỉ** (`192.168.x.x` + `100.x.y.z`). Khi ở nhà, điện thoại tự ưu tiên đường Wi-Fi tốc độ cao; khi mang ra ngoài dùng 4G/Wi-Fi khác, tự động chuyển sang đường Tailscale.

### Các tệp đính kèm
- `monitorbox-agent-windows-amd64.exe` — Ứng dụng Desktop cho Windows 10/11 (64-bit, có icon riêng).
- `MonitorBox-Lite-v1.1.0.apk` — Ứng dụng màn hình phụ ngang cho Android 8.0+.
- `HUONG-DAN-SU-DUNG.txt` — Hướng dẫn cài đặt, kết nối tự động qua Wi-Fi / Tailscale & tùy biến lưới 12×6.
- `config.example.json` — Tệp cấu hình mẫu.
- `SHA256SUMS.txt` — Mã kiểm tra toàn vẹn SHA-256.
