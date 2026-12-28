## MonitorBox Lite v1.2.8 — Giao diện Cyberpunk, Đồng hồ thu phóng tự động, Tách Mạng & Ping (3 widget), Media ±10s & Tùy chọn Pin

### Điểm nâng cấp & sửa lỗi trong `v1.2.8`
- **Giao diện Cyberpunk mới trên điện thoại:**
  - Bảng màu Neon Cyan (`#00F0FF`), Neon Magenta (`#D946EF`), Acid Green (`#39FF14`), Cyber Yellow (`#FCEE0A`) trên nền tối sâu & lưới Tech HUD.
- **Tối ưu thu phóng & chống mất chữ trên toàn bộ Widget:**
  - **Đồng hồ (`clock`):** Tự động co giãn cỡ chữ giờ, giây, ngày & thời tiết theo kích thước ô khi thu nhỏ/phóng to — không còn bị cắt nửa số hay rớt dòng pin laptop.
  - **Chống cắt chữ `...`:** Tên CPU/GPU và tên thiết bị trong **Pin thiết bị** tự động xuống dòng gọn gàng (`softWrap`) khi ô hẹp thay vì cắt bằng `...`.
- **Tách widget Mạng & Ping thành 3 widget riêng biệt:**
  - Thêm **`Download Speed` (`net_down`)**, **`Upload Speed` (`net_up`)** và **`Ping Latency` (`ping`)** riêng lẻ (vẫn giữ widget gộp `Network & Ping` cũ).
- **Widget Media thêm nút tua `-10s` và `+10s`:**
  - Hỗ trợ tua ngược 10s / tua nhanh 10s cho cả nhạc trên Windows (qua SMTC `TryChangePlaybackPositionAsync`) và nhạc trên Điện thoại (`MediaController.seekTo`).
- **Widget Pin thiết bị cho tùy chọn ẩn/hiện từng loại thiết bị:**
  - Trong trình chỉnh sửa trên Windows có thể bật/tắt riêng từng mục: **Laptop**, **Tai nghe**, **Chuột**, **Bàn phím**, **Tay cầm / Khác**.

### Các tệp đính kèm
- `monitorbox-agent-windows-amd64.exe`
- `MonitorBox-Lite-v1.2.8.apk`
- `HUONG-DAN-SU-DUNG.txt`
- `config.example.json` & `SHA256SUMS.txt`
