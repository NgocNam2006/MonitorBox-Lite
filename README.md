# MonitorBox Lite (v2.0)

**MonitorBox Lite** biến điện thoại Android thành màn hình phụ & bảng điều khiển **Cyberpunk Tech HUD** gọn nhẹ cho máy tính Windows, kết nối qua **cùng mạng Wi-Fi (tự quét LAN + 1 chạm ghép nối)** hoặc **Tailscale** với mã **QR**.

## Tính năng nổi bật

- **Ứng dụng Windows Desktop chạy ngầm (System Tray, không cửa sổ CMD):**
  - Chạy trực tiếp bằng `monitorbox-agent-windows-amd64.exe` với icon ở khay hệ thống và giao diện cấu hình tại `http://127.0.0.1:5353`.
  - Trình chỉnh sửa bố cục lưới **12×6** trực quan (kéo thả, đổi kích thước, nhiều trang, xem trước trực tiếp), Việt hóa toàn bộ danh sách widget.
  - Tự động đọc tên Laptop từ BIOS Registry (ví dụ `ASUS TUF Gaming A15`), tự nhận diện IP Wi-Fi LAN & Tailscale, và hỗ trợ mở cổng Firewall 1 chạm.
- **Kết nối đa đường truyền & Quét QR trực tiếp trên Android:**
  - Tự động dò máy tính trong cùng mạng Wi-Fi (`LanDiscovery`) hoặc quét mã QR ngay trong app Android (`1 chạm ghép nối` cả LAN + Tailscale).
  - Viên thuốc trạng thái kết nối góc phải có thể **kéo di chuyển tự do** trên màn hình và **tự động làm mờ sau 10 giây** không thao tác.
- **Giám sát phần cứng & Pin thiết bị thời gian thực:**
  - **CPU & GPU:** % sử dụng, nhiệt độ (°C), xung nhịp hiện tại / tối đa (`GHz`), tên CPU & GPU, VRAM + biểu đồ đường **Sparkline** phát sáng.
  - **Bộ nhớ (`RAM` & `VRAM`), Ổ đĩa, Mạng & Ping:** Tách riêng được **Tốc độ Tải xuống**, **Tốc độ Tải lên**, **Độ trễ Ping** (kèm trung bình) hoặc dùng widget tổng hợp.
  - **Pin thiết bị:** Đọc % pin **Laptop** (`GetSystemPowerStatus`), thiết bị **Bluetooth** (SetupAPI / PnP) và thiết bị **2.4GHz USB HID** (Logitech HID++, Razer, SONiX/AULA, chuẩn HID Battery); cho phép **bật/tắt ẩn hiện từng loại thiết bị**.
- **Trình phát nhạc hợp nhất (Windows + Android) & Thanh nhảy theo âm lượng:**
  - Đồng bộ nhạc từ Windows (WinRT SMTC) và chính điện thoại Android (`MediaSessionManager` + `NotificationListenerService`), hỗ trợ tua **`-30s` / `-10s` / `+10s` / `+30s`**, `Prev`, `Play/Pause`, `Next`.
  - **Mức âm thanh:** Hiển thị tên thiết bị phát (`Speakers...`) và thanh peak âm thanh trực tiếp từ **Windows WASAPI Loopback**.
  - **Thanh nhảy nền 60 cột mỏng** phía sau các widget, nhảy mượt theo độ lớn âm lượng nhạc đang phát (tùy chọn tắt/bật và đổi màu RGB / màu đơn trên Windows).
- **Widget Ảnh, Đồng hồ & Tiện ích phong phú:**
  - **Đồng hồ & Thời tiết:** Căn giữa tự co giãn theo mọi kích thước ô, icon pin mới, **chỉnh màu riêng cho Giờ (`HH`), Phút (`mm`) và Giây**, tìm kiếm đổi thành phố thời tiết (Open-Meteo) trực tiếp trên điện thoại.
  - **Ảnh / GIF (`photo`):** Dán URL ảnh hoặc **import ảnh trực tiếp từ Laptop** để hiển thị trên điện thoại.
  - **Phím tắt (Control Deck), Nút nguồn, Ghi chú & Checklist, Pomodoro, Bấm giờ, Lịch tháng, Giờ thế giới, Đồng hồ kim, Thông báo & Webhook (`/api/notify`, `/api/push/{key}`).**
- **Tự động căn lề an toàn mọi màn hình Mobile:**
  - Áp dụng `WindowInsets.safeDrawing` (tránh camera đục lỗ, tai thỏ, viền bo cong, thanh điều hướng) và khóa màn hình ngang (`sensorLandscape`) toàn màn hình.

## Cấu trúc dự án

```text
MonitorBox-Lite/
├── agent-windows/     # Windows Agent viết bằng Go (COM WASAPI, PDH, SetupAPI/HID, Web UI)
├── android-app/       # Ứng dụng Android (Kotlin + Jetpack Compose + Material 3)
├── docs/              # Tài liệu giao thức API & WebSocket (PROTOCOL.md)
├── HUONG-DAN-SU-DUNG.txt
├── RELEASE_NOTES.md
└── .github/workflows/ # Tự động build Windows .exe, Android .apk & phát hành Release
```

## Cài đặt & Sử dụng nhanh

1. Tải bản mới nhất tại mục **[Releases](https://github.com/NgocNam2006/MonitorBox-Lite/releases)**:
   - `monitorbox-agent-windows-amd64.exe` cho Windows.
   - `MonitorBox-Lite-v2.0.apk` cho điện thoại Android.
   - `HUONG-DAN-SU-DUNG.txt` để xem hướng dẫn chi tiết từng bước.
2. Chạy `monitorbox-agent-windows-amd64.exe` trên Windows → trình duyệt mở bảng điều khiển tại `http://127.0.0.1:5353`.
3. Mở **MonitorBox Lite** trên Android → chọn máy tính tìm thấy trong cùng Wi-Fi hoặc bấm **Quét QR** để ghép nối.
4. Tùy chỉnh lưới `12×6`, màu sắc từng widget và bấm **Lưu & Áp dụng** trên Windows để cập nhật tức thì lên điện thoại.

## Tài liệu chi tiết

- [Hướng dẫn sử dụng (Tiếng Việt)](HUONG-DAN-SU-DUNG.txt)
- [Giao thức API & WebSocket](docs/PROTOCOL.md)
- [Hướng dẫn Windows Agent](agent-windows/README.md)
- [Hướng dẫn Android App](android-app/README.md)
