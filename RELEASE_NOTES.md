## MonitorBox Lite v1.0.0 — Giao diện Visual Editor 12×6 & Màn hình phụ Landscape OLED

### Điểm mới nổi bật trong bản chính thức `v1.0.0`
- **Windows Desktop App giao diện mới (lấy cảm hứng từ PhoneBox):**
  - **Pages (Trình kéo-thả trực quan lưới 12×6):** Di chuyển, đổi kích thước module trực tiếp trên khung điện thoại ngang, chuyển đổi giữa chế độ **Layout** và **Live preview**, bật/tắt nhiều trang (`Shown`), bấm **Lưu (Save)** là đồng bộ tức thì xuống điện thoại.
  - **Shortcuts (Control Deck dạng lưới ô màu):** Tùy chỉnh nhãn, biểu tượng Emoji, bảng màu, mẫu lệnh có sẵn (Preset), sắp xếp thứ tự và nút **`▷ Test`** chạy thử ngay trên máy tính.
  - **Đầy đủ các mục quản lý:** `Setup guide` (chọn nhanh bộ giao diện mẫu), `Weather` (tìm kiếm thành phố trực tiếp), `Ping & Mạng` (đo độ trễ mỗi 5s), `Now playing`, `Display & Appearance` (bo góc, khoảng cách, chủ đề OLED), `Night mode`, `OLED burn-in protection`, `Page switching`, `Tailscale & Mã QR`, `Phones`, `Webhooks` và `System (cổng 5353 + Khởi động cùng Windows)`.
  - Chạy hoàn toàn dạng ứng dụng GUI Windows (`-H=windowsgui`) + **System Tray** ở góc đồng hồ, không hiện cửa sổ CMD.
- **Android App `v1.0.0` (Kotlin + Jetpack Compose):**
  - **Bắt buộc màn hình nằm ngang (`sensorLandscape`)** + toàn màn hình ẩn thanh điều hướng, giữ sáng màn hình liên tục.
  - **Giao diện tối thiểu mặc định chuẩn chỉnh:** Khi chưa kết nối hoặc chưa tùy biến trên Windows, hiển thị bố cục tối giản (Đồng hồ số lớn + giây + ngày tiếng Việt + phần trăm pin + thời tiết chạm đổi thành phố, thẻ Media kèm hướng dẫn ghép nối nhanh `Tailscale / QR` & đọc nhạc điện thoại, 4 ô `CPU` · `GPU` · `RAM` · `Mạng`).
  - **Hiển thị động 100% theo tùy biến từ Windows:** Chỉ những trang bật `Shown` và các module được đặt trên lưới 12×6 từ Windows mới xuất hiện trên Android đúng vị trí, kích thước và màu sắc đã thiết kế.
- **Icon ứng dụng riêng đồng bộ** cho cả tệp `.exe` / System Tray trên Windows và Adaptive Icon trên Android.

### Các tệp đính kèm trong bản phát hành
- `monitorbox-agent-windows-amd64.exe` — Ứng dụng Desktop cho Windows 10/11 (64-bit, có nhúng icon riêng).
- `MonitorBox-Lite-v1.0.0.apk` — Ứng dụng màn hình phụ ngang cho Android 8.0+.
- `HUONG-DAN-SU-DUNG.txt` — Hướng dẫn cài đặt, kết nối Tailscale & tùy biến lưới 12×6 chi tiết.
- `config.example.json` — Tệp cấu hình mẫu.
- `SHA256SUMS.txt` — Mã kiểm tra toàn vẹn SHA-256.
