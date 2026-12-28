## MonitorBox Lite v1.2.4 — Giao diện Widget mới, Thanh Bass thật theo WASAPI & Widget Ảnh (URL / Import từ Laptop)

### Điểm nâng cấp & sửa lỗi trong `v1.2.4`
- **Giao diện Widget mới hiện đại (chuẩn form Dashboard):**
  - **Ô thông số (`CPU`, `GPU`, `RAM`, `Ping`, `Mạng`, `Ổ cứng`):** Bổ sung biểu đồ đường **Sparkline** mượt nằm ở đáy thẻ + tính giá trị trung bình cho `Ping` (`trung bình XX.X ms`), hiển thị rõ nhiệt độ, xung nhịp `GHz` và `VRAM`.
  - **Widget `BỘ NHỚ` (`memory`):** Thẻ hợp nhất hiển thị thanh tiến trình `RAM` + `VRAM` kèm tên GPU.
  - **Widget `MỨC ÂM THANH` (`volume`):** Hiển thị tên thiết bị phát (`Speakers...`), thanh mức âm lượng thời gian thực theo peak âm thanh và nút `-` / `Mute` / `+`.
  - **Widget `Now Playing` (`media`):** Nút Play/Pause tròn trắng nổi bật theo form mới.
- **Widget Ảnh (`photo` — Ảnh / GIF ở giữa):**
  - Hỗ trợ nhập **URL ảnh** trực tiếp (`https://...`) hoặc **Import ảnh từ Laptop** ngay trong trình chỉnh sửa lưới 12×6 trên Windows (tự động đồng bộ ảnh bảo mật qua token lên điện thoại).
- **Sửa triệt để Thanh nhảy theo nhịp Bass (`BassVisualizerBackground`):**
  - Thu nhỏ từng thanh và tăng mật độ lên **60 thanh mỏng** trải đều toàn màn hình phía sau widget.
  - Đọc âm thanh **trực tiếp từ Windows WASAPI Loopback FFT** (bắt đúng nhịp Sub-Bass / Bass 32–165 Hz). Khi bài nhạc không có bass, thanh tự động nhấp nhô mượt mà theo **âm lượng thực (`Peak`)** của âm thanh đang phát.

### Các tệp đính kèm
- `monitorbox-agent-windows-amd64.exe`
- `MonitorBox-Lite-v1.2.4.apk`
- `HUONG-DAN-SU-DUNG.txt`
- `config.example.json` & `SHA256SUMS.txt`
