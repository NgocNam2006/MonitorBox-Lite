# MonitorBox Lite — Android App (Kotlin + Jetpack Compose)

Ứng dụng màn hình phụ 100% Native Android dành cho MonitorBox Lite.

## Điểm nổi bật

- **Kết nối Tailscale đơn giản:** Nhập Tailscale URL (`http://100.x.y.z:5353`) + `API Token` trong hộp thoại kết nối.
- **Nhận diện nhạc đang phát trên điện thoại:**
  - Dùng `MediaSessionManager` + `MediaNotificationListener`.
  - Nếu chưa cấp quyền Notification Access, widget Media hiển thị nút **Cấp quyền đọc nhạc ĐT** 1 chạm.
  - Hỗ trợ chuyển nguồn trực tiếp giữa **Auto / PC / Phone** và điều khiển Play/Pause/Next/Prev + âm lượng.
- **Đổi khu vực thời tiết trực tiếp:** Chạm vào tên thành phố trên widget Thời tiết để tìm & đổi thành phố bằng Open-Meteo Geocoding (hỗ trợ tiếng Việt).
- **Giữ màn hình sáng & tối ưu OLED:** Tự bật `FLAG_KEEP_SCREEN_ON`, giao diện tối tương phản cao, tự thích nghi ngang (Landscape) và dọc (Portrait).
