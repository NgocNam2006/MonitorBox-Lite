# MonitorBox Lite (`v2.5.0`)

**MonitorBox Lite** biến điện thoại Android thành **màn hình phụ mở rộng (HDMI không dây 60–144 FPS)** kiêm **bảng điều khiển & giám sát hệ thống kính mờ (Frosted Glass Dashboard)** gọn nhẹ cho máy tính Windows, kết nối trực tiếp qua **Wi-Fi LAN (tự quét + 1 chạm ghép nối)** hoặc **Tailscale** với mã **QR**.

---

## Tính năng nổi bật

### 1. 🖥️ Chế độ Màn hình phụ mở rộng (HDMI không dây `60 – 144 FPS`)
- Biến điện thoại Android thành màn hình rời thực thụ trên **cùng kết nối Wi-Fi / Tailscale (cổng `5353` + Token)** — kéo thả cửa sổ & tab trình duyệt qua lại mượt mà như cắm dây HDMI (khi Windows bật *Extend these displays* với màn phụ hoặc Virtual Display Driver IDD).
- Chuyển đổi tức thì giữa **Dashboard Widget ↔ Màn hình phụ mở rộng** ngay trong mục **`🖥️ Màn phụ HDMI (Kéo tab)`** trên Laptop.
- Tùy chỉnh mượt tốc độ khung hình **`60 – 144 FPS`** (có 4 nút chọn nhanh `60 / 90 / 120 / 144`), độ phân giải (`960p / 1280p / 1600p / 1920p`), chất lượng nén JPEG và nút mở nhanh **Windows Display Settings**.
- **Điều khiển cảm ứng ngược từ điện thoại lên Windows:** Chạm = Click trái, chạm đúp = Double Click, nhấn giữ = Click phải, kéo ngón tay = Kéo thả cửa sổ/tab.

### 2. 🚀 Cập nhật OTA GitHub trực tiếp (Không qua trình duyệt) & Đồng bộ phiên bản
- **Windows & Android OTA trực tiếp:** Kiểm tra bản mới từ GitHub Releases kèm **bộ đọc ghi chú phát hành Markdown (`.md`)**, tải trực tiếp `.exe` (Windows tự thay thế & khởi động lại) và `.apk` (Android tải có thanh tiến trình & mở trình cài đặt qua `FileProvider` ngay trong tab Kết nối).
- **Bắt buộc cùng phiên bản:** Tự động đối chiếu phiên bản PC và Điện thoại để tránh lệch giao thức; nếu lệch phiên bản sẽ hiện nút **Cập nhật OTA ngay**.
- **Bản phát hành đã ký:** Android APK được ký Keystore Release cố định (cập nhật đè không mất dữ liệu); Windows Agent đóng gói sẵn `.zip` + chữ ký Authenticode.

### 3. 🎨 Giao diện Kính mờ (Frosted Glass), 5 Theme Presets & Tùy biến sâu
- **5 Bộ giao diện 1 chạm:** *Pure OLED Black*, *Deep Slate*, *Cyber Neon*, *Minimal Acrylic*, *Retro Matrix*.
- **Hình nền toàn màn hình (Ảnh / GIF):** Upload ảnh hoặc GIF động làm nền sau các thẻ kính mờ kèm thanh chỉnh độ tối nền (`0%–90%`).
- **Hiệu ứng & Trải nghiệm:**
  - **Hiệu ứng phát sáng Widget (`widgetEffects`):** Viền phát quang nhịp thở, dải sáng đỉnh thẻ & chuyển sắc nhẹ (bật/tắt tùy ý).
  - **Cảnh báo thông minh (`Alert Glow`):** Tự nhấp nháy viền đỏ khi CPU/GPU > `85°C` hoặc pin ngoại vi ≤ `15%`.
  - **3 Hiệu ứng chuyển trang vuốt ngang:** *Slide*, *Fade*, *Zoom Depth* (vuốt thuần, không chiếm chỗ thanh điều hướng).
  - **Xuất / Nhập Preset (`.json`)** ngay trên thanh công cụ Windows & **Auto Night Stand** tự giảm sáng theo khung giờ ban đêm.
  - **28 màu chọn nhanh + Bộ chọn màu tự do (`color picker`)** cho mọi widget.

### 4. 📊 Hơn 65 Widget Việt hóa hoàn chỉnh (Lưới 12×6 nằm ngang)
- **Phần cứng & Hiệu năng:**
  - **CPU & GPU:** `%` sử dụng, **nhiệt độ (°C)** trên mọi widget liên quan, **tên CPU & tên GPU** (có fallback WMI cho NVIDIA/AMD/Intel), xung nhịp (`Xung tối đa × % sử dụng`), VRAM, biểu đồ Sparkline, **chạm đúp để đổi 3 chế độ hiển thị** (*Sparkline → Gauge → Số lớn*).
  - **Bộ nhớ (`RAM` & `VRAM`), Ổ đĩa, Mạng & Ping, Tiến trình PC, Sức khỏe PC, Gaming HUD (`gaming_hud`), Thông tin Mạng LAN & Tailscale (`net_info`).**
  - **Pin thiết bị (`batteries`):** Đọc % pin **Laptop**, **Tai nghe / Chuột / Bàn phím Bluetooth**, **2.4GHz USB HID** (Logitech/Razer/SONiX/AULA...) và **Tay cầm không dây XInput/Xbox**; cho phép ẩn/hiện từng loại thiết bị.
- **Truyền thông & Âm thanh:**
  - **Trình phát nhạc hợp nhất (`media`):** Đồng bộ cả Windows (WinRT SMTC chuẩn PowerShell 5.1) và Android (`MediaSessionManager`), hiển thị **ảnh bìa nhạc**, **tự đổi màu nền & viền theo màu ảnh bìa (Dynamic Ambient Color)**, tên bài hát 1 dòng gọn (`...`), tự co giãn chống mất nút, tua `-30s / -10s / +10s / +30s`, chuyển nguồn `Auto / PC / ĐT`.
  - **Mức âm thanh (`volume`):** Thanh trượt **`Slider` kéo trực tiếp `0%–100%`** qua Windows COM `IAudioEndpointVolume` + nút `- / Mute / +`.
  - **Bộ trộn Âm lượng từng App (`app_mixer`):** Kéo âm lượng & tắt tiếng riêng từng ứng dụng Windows (Discord, Spotify, YouTube, Game...).
  - **Thanh nhảy phổ âm thanh 60 cột** ở nền phía sau các widget (WASAPI Loopback, hỗ trợ RGB / màu tùy chọn).
- **Tiện ích, Năng suất & Dữ liệu:**
  - **Đồng hồ & Thời tiết (`clock`):** Căn giữa cân đối, đổi màu riêng Giờ/Phút, chọn nguồn pin Laptop/ĐT, nút chạm nhanh bật/tắt dòng thời tiết chống cắt chữ; dữ liệu thời tiết **Trung tâm Dự báo KTTV Quốc gia** đầy đủ tỉnh thành và **Quần đảo Hoàng Sa (Đà Nẵng), Trường Sa (Khánh Hòa)**.
  - **Ảnh / GIF động (`photo`) & Slideshow Ảnh / GIF (`slideshow`):** Phát GIF/WebP động mượt lặp vô hạn bằng Android `ImageDecoder` / `AnimatedImageDrawable`.
  - **Clipboard PC ↔ ĐT (`clipboard`), Bàn phím Macro Windows (`macro_pad`), Dự báo 5 ngày & Âm lịch (`forecast_5d`), Giá Vàng · USD · Crypto (`market_ticker`), Phím tắt Control Deck, Nút nguồn, Ghi chú & Checklist, Pomodoro, Hẹn giờ, Uống nước, Đếm ngược, Webhook (`/api/notify`, `/api/push/{key}`).**

---

## Cấu trúc dự án

```text
MonitorBox-Lite/
├── agent-windows/       # Windows Agent viết bằng Go (Win32 GDI/COM WASAPI, SMTC, HID/XInput, Web UI)
│   └── internal/
│       ├── audio/       # WASAPI Loopback & đọc mức âm lượng
│       ├── battery/     # Đọc pin Laptop, Bluetooth SetupAPI, USB HID & XInput Controller
│       ├── config/      # Quản lý cấu hình JSON, Theme, Preset & Extended Display
│       ├── deck/        # Control Deck & gửi tổ hợp phím Macro Windows
│       ├── extdisplay/  # Chụp màn hình mở rộng (60–144 FPS) & cảm ứng ngược
│       ├── media/       # WinRT SMTC (tên bài, thumbnail, tua) & chỉnh âm lượng Windows
│       ├── monitor/     # Đọc CPU, GPU, RAM, Disk, Mạng LAN/Tailscale & Ping
│       └── server/      # HTTP/WebSocket Server, Desktop Web UI (app.html), OTA GitHub & API v2.4+
├── android-app/         # Ứng dụng Android (Kotlin + Jetpack Compose + Material 3)
│   └── app/src/main/java/com/monitorbox/lite/
│       ├── data/        # AgentClient WebSocket, LanDiscovery, OtaUpdater, PhoneMediaMonitor, Weather
│       └── ui/          # Widgets (Grid/Extra/Extended/V24), ExtendedDisplayScreen (HDMI), Dialogs
├── docs/                # Tài liệu giao thức API & WebSocket (PROTOCOL.md)
├── HUONG-DAN-SU-DUNG.txt
├── RELEASE_NOTES.md
└── .github/workflows/   # CI/CD tự động test, build, ký & phát hành Release
```

---

## Cài đặt & Sử dụng nhanh

1. Tải bản mới nhất tại **[Releases](https://github.com/NgocNam2006/MonitorBox-Lite/releases)**:
   - **Windows:** Tải `MonitorBox-Lite-Windows-v2.5.0.zip` *(khuyên dùng trên trình duyệt)*, giải nén và chạy `monitorbox-agent-windows-amd64.exe`.
   - **Android:** Tải và cài đặt `MonitorBox-Lite-v2.5.0.apk`.
2. Trên Windows, mở bảng điều khiển tại `http://127.0.0.1:5353` (bấm nút **Mở Firewall tự động** ở thanh thông báo vàng nếu là lần đầu).
3. Trên Android, mở **MonitorBox Lite** → chạm chọn PC tự quét thấy trong cùng Wi-Fi hoặc bấm **Quét QR** để ghép nối qua Wi-Fi / Tailscale.
4. Tùy chỉnh lưới `12×6`, Theme, hình nền hoặc bật **`🖥️ Màn phụ HDMI (Kéo tab)`** rồi bấm **Lưu (Save)** để áp dụng tức thì.
5. Ở các bản sau, chỉ cần bấm **🔄 Cập nhật OTA** ngay trên app Windows & trong tab Kết nối trên Android để cập nhật trực tiếp không cần mở trình duyệt.

---

## Tài liệu chi tiết

- [Hướng dẫn sử dụng (Tiếng Việt)](HUONG-DAN-SU-DUNG.txt)
- [Ghi chú phát hành mới nhất](RELEASE_NOTES.md)
- [Giao thức API & WebSocket](docs/PROTOCOL.md)
- [Hướng dẫn Windows Agent](agent-windows/README.md)
- [Hướng dẫn Android App](android-app/README.md)
