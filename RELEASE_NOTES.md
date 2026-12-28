## MonitorBox Lite v1.2.0 — Pin Laptop/Chuột/Tai nghe, 23 Modules, Sóng nhạc nền Bass Visualizer & Tự động thay thế bản cũ

### Điểm mới nổi bật trong `v1.2.0`
- **Đọc trực tiếp `% Pin Laptop` + `Chuột`, `Tai nghe`, `Bàn phím`, `Tay cầm` không dây:**
  - Dùng Win32 API gốc (`GetSystemPowerStatus` + `SetupAPI` Bluetooth/PnP Battery) đọc siêu nhẹ mà không cần cài phần mềm hãng.
  - Dòng `% pin` cạnh đồng hồ trên điện thoại đã chuyển sang hiển thị **`% Pin Laptop` (kèm biểu tượng sạc `⚡`)**.
  - Thêm mục **🔋 Pin thiết bị** ngay trên Windows App và 2 module **`Pin thiết bị`** / **`Pin Laptop`** để gắn lên lưới 12×6.
- **Sóng nhạc nền Bass Audio Visualizer phía sau các widget:**
  - Các cột sóng nhảy theo nhịp bass nằm ở lớp nền phía dưới (nhìn xuyên qua nền widget trong suốt, không đè che nội dung).
  - **Chỉ nhảy khi có nhạc đang phát** (từ Windows PC hoặc điện thoại Android).
  - Tùy chỉnh bật/tắt và chọn màu **🌈 RGB cầu vồng chuyển động** hoặc **🎨 Màu tùy chọn** ngay trong mục **Display & Appearance** trên Windows App.
- **Mở rộng lên 23 Modules trên lưới 12×6:**
  - *Phần cứng:* Pin thiết bị, Pin Laptop, Vòng cung Gauge, Biểu đồ Live Chart 60 điểm, Bảng tổng hợp Meters, Tất cả ổ cứng, Mạng & Ping chi tiết, Tiến trình PC.
  - *Thời gian & Năng suất:* Đồng hồ số + Thời tiết, Đồng hồ kim vector, Giờ thế giới, Lịch tháng, Pomodoro, Bấm giờ, Ghi chú & Checklist (tick đồng bộ 2 chiều).
  - *Điều khiển & Webhook:* Now playing, Shortcuts Grid, Big Button, Âm lượng nhanh, Nguồn máy tính (Khóa/Tắt màn hình/Sleep xác nhận 2 chạm), Notifications, Pushed Value.
- **Sửa lỗi tồn đọng:**
  - **Tự động thay thế tiến trình `.exe` cũ:** Khi mở bản `.exe` mới hơn, app tự động tắt bản cũ đang giữ cổng `5353` mà không cần thoát tay ở System Tray.
  - **Sửa lỗi font tiếng Việt UTF-8** cho tên bài hát đọc từ Windows SMTC.

### Các tệp đính kèm
- `monitorbox-agent-windows-amd64.exe` — Ứng dụng Desktop cho Windows 10/11 (64-bit, có icon riêng).
- `MonitorBox-Lite-v1.2.0.apk` — Ứng dụng màn hình phụ ngang cho Android 8.0+.
- `HUONG-DAN-SU-DUNG.txt` — Hướng dẫn sử dụng chi tiết.
- `config.example.json` — Tệp cấu hình mẫu.
- `SHA256SUMS.txt` — Mã kiểm tra toàn vẹn SHA-256.
