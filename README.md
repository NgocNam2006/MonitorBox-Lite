# MonitorBox Lite (`v2.5.2`)

**MonitorBox Lite** biến điện thoại Android thành **màn hình phụ mở rộng (HDMI không dây 60–144 FPS)** kiêm **bảng điều khiển & giám sát hệ thống kính mờ (Frosted Glass Dashboard)** siêu gọn nhẹ cho máy tính Windows (~3.4 MB), kết nối trực tiếp qua **Wi-Fi LAN (tự quét + 1 chạm ghép nối)** hoặc **Tailscale** với mã **QR**.

---

## Tính năng nổi bật

### 1. 🔒 Cô lập dữ liệu tuyệt đối theo từng máy tính (`MachineID` + `%APPDATA%`)
- Mỗi máy tính Windows tự sinh định danh phần cứng duy nhất **`machine_id`** từ Windows Registry (`MachineGuid`) và lưu cấu hình riêng tại **`%APPDATA%\MonitorBoxLite\<machine_id>\config.json`**.
- Nếu sao chép thư mục ứng dụng hoặc `config.json` sang máy khác, hệ thống tự phát hiện lệch máy và cấp lại `api_token` độc lập — đảm bảo máy này tùy chỉnh **không bao giờ ảnh hưởng máy khác**.
- Mọi endpoint (`/api/health`, `/api/discover`, UDP broadcast, `/api/pair/claim`, mã QR và WebSocket `/api/ws`) đều xác thực `machineId` xuyên suốt giữa PC và Android.

### 2. 🖥️ Chế độ Màn hình phụ mở rộng (HDMI không dây `60 – 144 FPS`)
- Biến điện thoại Android thành màn hình rời thực thụ trên **cùng kết nối Wi-Fi / Tailscale (cổng `5353` + Token)** — kéo thả cửa sổ & tab trình duyệt qua lại mượt mà như cắm dây HDMI (khi Windows bật *Extend these displays* với màn phụ hoặc Virtual Display Driver IDD).
- Chuyển đổi tức thì giữa **Dashboard Widget ↔ Màn hình phụ mở rộng** ngay trong mục **`🖥️ Màn phụ HDMI (Kéo tab)`** trên Laptop.
- Tùy chỉnh tốc độ khung hình **`60 – 144 FPS`** (`60 / 90 / 120 / 144`), độ phân giải (`960p / 1280p / 1600p / 1920p`), chất lượng nén JPEG và nút mở nhanh **Windows Display Settings**.
- **Điều khiển cảm ứng ngược từ điện thoại lên Windows:** Chạm = Click trái, chạm đúp = Double Click, nhấn giữ = Click phải, kéo ngón tay = Kéo thả cửa sổ/tab.

### 3. 🚀 Cập nhật OTA GitHub trực tiếp (Không qua trình duyệt) & Đồng bộ phiên bản
- **Windows & Android OTA trực tiếp:** Kiểm tra bản mới từ GitHub Releases kèm **bộ đọc ghi chú phát hành Markdown (`.md`)**, tải trực tiếp `.exe` (Windows tự thay thế & khởi động lại) và `.apk` (Android tải có thanh tiến trình & mở trình cài đặt ngay trong tab Kết nối).
- **Bắt buộc cùng phiên bản:** Tự động đối chiếu phiên bản PC và Điện thoại để tránh lệch giao thức; nếu lệch phiên bản sẽ hiện nút **Cập nhật OTA ngay**.
- **Bản phát hành đã ký:** Android APK được ký Keystore Release cố định (cập nhật đè không mất dữ liệu); Windows Agent đóng gói sẵn `.zip` + chữ ký Authenticode.

### 4. 🎨 Giao diện Kính mờ (Frosted Glass), 5 Theme Presets & Tùy biến sâu
- **5 Bộ giao diện 1 chạm:** *Pure OLED Black*, *Deep Slate*, *Cyber Neon*, *Minimal Acrylic*, *Retro Matrix*.
- **Hình nền toàn màn hình (Ảnh / GIF):** Upload ảnh hoặc GIF động làm nền sau các thẻ kính mờ kèm thanh chỉnh độ tối nền (`0%–90%`).
- **Hiệu ứng & Trải nghiệm:**
  - **Hiệu ứng phát sáng Widget (`widgetEffects`):** Viền phát quang nhịp thở, dải sáng đỉnh thẻ & chuyển sắc nhẹ (bật/tắt tùy ý).
  - **Cảnh báo thông minh (`Alert Glow`):** Tự nhấp nháy viền đỏ khi CPU/GPU > `85°C` hoặc pin ngoại vi ≤ `15%`.
  - **3 Hiệu ứng chuyển trang vuốt ngang:** *Slide*, *Fade*, *Zoom Depth* (vuốt thuần, không chiếm chỗ thanh điều hướng).
  - **Xuất / Nhập Preset (`.json`)** ngay trên thanh công cụ Windows & **Auto Night Stand** tự giảm sáng theo khung giờ ban đêm.
  - **28 màu chọn nhanh + Bộ chọn màu tự do (`color picker`)** cho mọi widget.

### 5. 📊 Kho 131 Widget Việt hóa hoàn chỉnh (Lưới 12×6 nằm ngang)
- **Phần cứng & Hệ thống:**
  - **CPU & GPU:** `%` sử dụng, **nhiệt độ (°C)** trên mọi widget liên quan, **tên CPU & tên GPU** (có fallback WMI cho NVIDIA/AMD/Intel), xung nhịp (`Xung tối đa × % sử dụng`), VRAM, biểu đồ Sparkline, **chạm đúp để đổi 3 chế độ hiển thị** (*Sparkline → Gauge → Số lớn*).
  - **Bộ nhớ (`RAM` & `VRAM`), Ổ đĩa, Mạng & Ping, Tiến trình PC, Sức khỏe PC, Gaming HUD (`gaming_hud`), Thông tin Mạng LAN & Tailscale (`net_info`), Chăm sóc pin (`Charge Care` 20–80%), Thời gian dùng máy, Nhà mạng & IP, Docker Containers, TrueNAS / NAS, Máy in 3D (`Bambu Lab`, `Klipper`, `OctoPrint`), Camera IP, Chuyển đổi máy tính.**
  - **Pin thiết bị (`batteries`):** Đọc % pin **Laptop**, **Tai nghe / Chuột / Bàn phím Bluetooth**, **2.4GHz USB HID** (Logitech/Razer/SONiX/AULA...) và **Tay cầm không dây XInput/Xbox**; cho phép ẩn/hiện từng loại thiết bị.
- **Truyền thông, Giải trí & Game:**
  - **Trình phát nhạc hợp nhất (`media`):** Đồng bộ cả Windows (WinRT SMTC) và Android (`MediaSessionManager`), hiển thị **ảnh bìa nhạc**, **tự đổi màu nền & viền theo màu ảnh bìa (Dynamic Ambient Color)**, tên bài hát 1 dòng gọn (`...`), tua `-30s / -10s / +10s / +30s`, chuyển nguồn `Auto / PC / ĐT`.
  - **Mức âm thanh (`volume`) & Bộ trộn từng App (`app_mixer`):** Kéo trực tiếp `0%–100%` qua Windows COM `IAudioEndpointVolume`, chỉnh riêng từng ứng dụng Windows.
  - **Thanh nhảy phổ âm thanh 60 cột** ở nền phía sau các widget (WASAPI Loopback, RGB / màu tùy chọn).
  - **Lời bài hát (`Lyrics`), Thư viện Spotify, Jellyfin Media, Điều khiển OBS Studio, Đèn báo `ON AIR` (chạm bật/tắt), Discord Trạng thái & Thanh Discord nhanh, Slack, Steam Gaming, Thư viện Steam, Thú cưng ảo (`Desk Pet`) tương tác theo tải CPU.**
- **Thời gian, Thời tiết, AI & Năng suất:**
  - **Đồng hồ & Thời tiết (`clock`), Đồng hồ kim, Đồng hồ chữ Tiếng Việt (`wordclock`), Giờ thế giới, Báo thức, Lịch trình hôm nay (`agenda`), Sự kiện sắp tới (`nextup`), Trạng thái & Đồng hồ cuộc họp, Pha Mặt Trăng, Giờ cầu nguyện, Âm lịch Việt Nam, Dự báo 5 ngày, Radar mưa & Mây.**
  - Dữ liệu thời tiết **Trung tâm Dự báo KTTV Quốc gia** đầy đủ tỉnh thành và **Quần đảo Hoàng Sa (Đà Nẵng), Trường Sa (Khánh Hòa)**.
  - **AI & Dev:** Hạn mức AI (`Quotas`, `Quota Ring`, `Codex / Claude Bar`), Phiên AI Agent, Lịch sử tập trung 7 ngày, GitHub PR/Issues, GitHub Stars, Gitea, Trello, Hacker News, RSS Feeds, Giám sát Website (Uptime), Hộp thư đến (Mail).
  - **Điều khiển & Tiện ích:** Bàn phím số (`Numpad`), Bàn di chuột (`Trackpad`), Nhập liệu giọng nói (`Win+H`), Chạy lệnh nhanh, Mở ứng dụng PC/ĐT, Đèn thông minh (`Smart Lights`), Home Assistant, Cảm biến MQTT, Ảnh / GIF động (`photo`), Slideshow Ảnh / GIF (`slideshow`), Clipboard PC ↔ ĐT (`clipboard`), Bàn phím Macro Windows (`macro_pad`), Giá Vàng · USD · Crypto (`market_ticker`, `crypto`, `exchange`, `stocks`), Control Deck, Nút nguồn, Ghi chú & Checklist, Pomodoro, Hẹn giờ, Uống nước, Đếm ngược, Nhãn chữ tùy chỉnh, Webhook (`/api/notify`, `/api/push/{key}`).

---

## Cấu trúc dự án

```text
MonitorBox-Lite/
├── agent-windows/       # Windows Agent viết bằng Go (Win32 GDI/COM WASAPI, SMTC, HID/XInput, Web UI)
│   └── internal/
│       ├── audio/       # WASAPI Loopback & đọc mức âm lượng
│       ├── battery/     # Đọc pin Laptop, Bluetooth SetupAPI, USB HID & XInput Controller
│       ├── config/      # Quản lý cấu hình JSON theo MachineGuid (%APPDATA%), Theme, Preset & Extended Display
│       ├── deck/        # Control Deck & gửi tổ hợp phím Macro Windows
│       ├── extdisplay/  # Chụp màn hình mở rộng (60–144 FPS) & cảm ứng ngược
│       ├── media/       # WinRT SMTC (tên bài, thumbnail, tua) & chỉnh âm lượng Windows
│       ├── monitor/     # Đọc CPU, GPU, RAM, Disk, Mạng LAN/Tailscale & Ping
│       └── server/      # HTTP/WebSocket Server, Desktop Web UI (app.html), OTA GitHub & API
├── android-app/         # Ứng dụng Android (Kotlin + Jetpack Compose + Material 3)
│   └── app/src/main/java/com/monitorbox/lite/
│       ├── data/        # AgentClient WebSocket, LanDiscovery, OtaUpdater, PhoneMediaMonitor, Weather
│       └── ui/          # Widgets (Grid/Extra/Extended/V24/PhoneBoxCatalog), ExtendedDisplayScreen, Dialogs
├── docs/                # Tài liệu giao thức API & WebSocket (PROTOCOL.md)
├── HUONG-DAN-SU-DUNG.txt
├── RELEASE_NOTES.md
└── .github/workflows/   # CI/CD tự động test, build, ký & phát hành Release
```

---

## Cài đặt & Sử dụng nhanh

1. Tải bản mới nhất tại **[Releases](https://github.com/NgocNam2006/MonitorBox-Lite/releases)**:
   - **Windows:** Tải `MonitorBox-Lite-Windows-v2.5.2.zip` *(khuyên dùng trên trình duyệt)*, giải nén và chạy `monitorbox-agent-windows-amd64.exe`.
   - **Android:** Tải và cài đặt `MonitorBox-Lite-v2.5.2.apk`.
2. Trên Windows, mở bảng điều khiển tại `http://127.0.0.1:5353` (bấm nút **🛡 Mở Firewall tự động (1 click)** ở thanh thông báo vàng nếu là lần đầu).
3. Trên Android, mở **MonitorBox Lite** → chạm chọn PC tự quét thấy trong cùng Wi-Fi hoặc bấm **Quét QR** để ghép nối qua Wi-Fi / Tailscale.
4. Tùy chỉnh lưới `12×6` từ kho **131 Widget**, Theme, hình nền hoặc bật **`🖥️ Màn phụ HDMI (Kéo tab)`** rồi bấm **Lưu (Save)** để áp dụng tức thì.
5. Ở các bản sau, chỉ cần bấm **🔄 Cập nhật OTA** ngay trên app Windows & trong tab Kết nối trên Android để cập nhật trực tiếp không cần mở trình duyệt.

---

## Tài liệu chi tiết

- [Hướng dẫn sử dụng (Tiếng Việt)](HUONG-DAN-SU-DUNG.txt)
- [Ghi chú phát hành mới nhất](RELEASE_NOTES.md)
- [Giao thức API & WebSocket](docs/PROTOCOL.md)
- [Hướng dẫn Windows Agent](agent-windows/README.md)
- [Hướng dẫn Android App](android-app/README.md)
