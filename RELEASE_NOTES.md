## MonitorBox Lite v2.4.0 — Bản cập nhật lớn: 8 Widget mới, 5 Theme Presets, Hình nền toàn màn hình, Media đổi màu động & Sửa công thức Xung GPU

### 1. Sửa công thức Xung nhịp GPU
- **Xung nhịp GPU hiện tại** được tính chuẩn theo công thức: `Xung hiện tại = Xung tối đa × % sử dụng GPU` (đồng bộ cùng cách tính xung CPU).

### 2. Bổ sung 8 Widget hoàn toàn mới (đã Việt hóa)
- **🎮 Gaming HUD & Nhiệt độ (`gaming_hud`):** Hiển thị tải CPU/GPU/RAM, nhiệt độ cảnh báo quá nhiệt kèm phím tắt nhanh `Mute Mic`, `Chụp ảnh`, `Game Bar`.
- **🎚️ Bộ trộn Âm lượng từng App (`app_mixer`):** Kéo thanh trượt điều chỉnh & tắt tiếng riêng từng ứng dụng đang phát âm thanh trên Windows (Discord, YouTube, Spotify, Game...).
- **📋 Clipboard PC ↔ Điện thoại (`clipboard`):** Tự động hiện đoạn chữ/link vừa copy trên PC, chạm 1 nút để copy vào điện thoại hoặc gửi Clipboard từ điện thoại ngược lên PC.
- **⌨️ Bàn phím Macro đa năng (`macro_pad`):** Gửi tổ hợp phím Windows tùy chọn (`Ctrl+Shift+M`, `Win+Shift+S`, `Alt+Tab`, `Win+D`, `F13–F24`...).
- **🗓️ Dự báo 5 ngày & Âm lịch (`forecast_5d`):** Dự báo nhiệt độ 5 ngày tới kèm ngày Âm lịch Việt Nam.
- **💹 Giá Vàng · USD · Crypto (`market_ticker`):** Cập nhật trực tiếp giá BTC, ETH, tỷ giá USD/VND và giá Vàng quy đổi (triệu/lượng).
- **📡 Thông tin Mạng LAN & Tailscale (`net_info`):** Hiển thị IP LAN, IP Tailscale và độ trễ Ping trực tiếp tới `1.1.1.1` & `8.8.8.8`.
- **🎞️ Slideshow Ảnh / GIF (`slideshow`):** Chọn nhiều ảnh hoặc GIF động từ PC, tự động chuyển ảnh mượt mà theo chu kỳ giây tùy chọn.

### 3. Nâng cấp Giao diện App (Windows & Android)
- **🎨 5 Bộ giao diện (Theme Presets) chuyển 1 chạm:** *Pure OLED Black*, *Deep Slate*, *Cyber Neon*, *Minimal Acrylic* và *Retro Matrix*.
- **🖼️ Hình nền toàn màn hình (Ảnh / GIF):** Cho tải ảnh hoặc GIF làm nền phía sau các thẻ kính mờ kèm thanh chỉnh độ làm tối nền (`0%–90%`).
- **✨ 3 Hiệu ứng chuyển trang khi vuốt ngang:** *Trượt mượt (Slide)*, *Mờ dần (Fade)* và *Thu phóng nhẹ (Zoom Depth)*.
- **💾 Xuất / Nhập cấu hình Preset (`.json`):** Lưu và khôi phục nhanh nhiều bộ bố cục ngay trên thanh công cụ Windows.
- **😴 Auto Night Stand theo khung giờ:** Tự động giảm độ sáng vào ban đêm theo giờ bắt đầu / kết thúc đã chọn.

### 4. Nâng cấp chiều sâu cho Widget hiện có
- **🎵 Media đổi màu động theo ảnh bìa bài hát (Dynamic Ambient Color):** Tự trích màu chủ đạo từ bìa album đang phát để nhuộm nền kính mờ và viền phát sáng của Widget Media.
- **📊 Chạm đúp đổi kiểu hiển thị (Double-tap):** Chạm đúp vào thẻ CPU/GPU/RAM/Ping để chuyển qua lại giữa *Biểu đồ sóng (Sparkline)* → *Vòng tròn Gauge* → *Số lớn tối giản*.
- **🔔 Cảnh báo thông minh (Alert Glow):** Tự động nhấp nháy viền đỏ khi CPU/GPU > 85°C hoặc pin chuột/tai nghe/bàn phím ≤ 15%.

### Các tệp đính kèm
- `MonitorBox-Lite-Windows-v2.4.0.zip` *(khuyên tải trên trình duyệt)*
- `monitorbox-agent-windows-amd64.exe`
- `MonitorBox-Lite-v2.4.0.apk` *(bản Release đã ký Keystore)*
- `HUONG-DAN-SU-DUNG.txt`
- `config.example.json` & `SHA256SUMS.txt`
