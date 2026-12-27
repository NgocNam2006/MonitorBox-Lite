# MonitorBox Lite

**MonitorBox Lite** biến điện thoại Android thành màn hình phụ & bảng điều khiển gọn nhẹ cho máy tính Windows, kết nối trực tiếp qua **Tailscale**.

## Tính năng chính (MVP)

- **Giám sát PC thời gian thực:** CPU, GPU (NVIDIA `nvidia-smi` / fallback), RAM, Disk, tốc độ mạng (Down/Up) đẩy qua WebSocket (chỉ thu thập khi có thiết bị kết nối).
- **Media hợp nhất (PC + Điện thoại Android):**
  - Điều khiển nhạc & âm lượng trên Windows (SMTC / Media keys + Core Audio).
  - Tự động nhận diện nhạc đang phát trên **chính điện thoại Android** (`MediaSessionManager` + `NotificationListenerService`) kèm kiểm tra & xin quyền 1 chạm, đồng bộ bài đang phát sẵn, và nút chuyển nguồn **Auto / PC / Phone**.
- **Thời tiết & Đồng hồ:** Hiển thị đồng hồ lớn và thời tiết thực tế (Open-Meteo, miễn phí không cần API key) kèm **tìm kiếm & đổi khu vực trực tiếp** ngay trên màn hình điện thoại.
- **Control Deck (Action-by-ID):** Nút bấm cảm ứng mở ứng dụng, mở URL, gửi tổ hợp phím, tắt tiếng — cấu hình an toàn trên PC (`config.json`).
- **Thông báo & Webhook:** Nhận thông báo nổi (`POST /api/notify`) và giá trị đẩy (`POST /api/push/{key}`) từ script, CI/CD hoặc ứng dụng khác.
- **Kết nối Tailscale-first:** Kết nối thẳng qua Tailscale IP (`100.x.y.z:5353`) hoặc MagicDNS với `Bearer Token`, không cần USB debugging hay cấu hình chứng chỉ phức tạp.

## Cấu trúc dự án

```text
MonitorBox-Lite/
├── agent-windows/     # Windows Agent viết bằng Go (build thành 1 file .exe)
├── android-app/       # Ứng dụng Android (Kotlin + Jetpack Compose)
├── docs/              # Tài liệu giao thức API & WebSocket (PROTOCOL.md)
└── .github/workflows/ # Tự động build Windows .exe và Android .apk trên GitHub Actions
```

## Tải bản build từ GitHub Actions

1. Mở tab **Actions** (hoặc **Releases**) trên GitHub để tải:
   - `monitorbox-agent-windows-amd64.exe` cho Windows.
   - `MonitorBox-Lite-debug.apk` (hoặc release APK) cho Android.
2. Chạy `monitorbox-agent-windows-amd64.exe` trên Windows — lần đầu chạy sẽ tự sinh `config.json` kèm `api_token` ngẫu nhiên và in địa chỉ Tailscale + token ra màn hình (cũng có thể xem QR tại `http://127.0.0.1:5353/pair`).
3. Mở **MonitorBox Lite** trên Android → nhập địa chỉ Tailscale (`http://<tailscale-ip>:5353`) và Token → kết nối.

## Tài liệu chi tiết

- [Giao thức API & WebSocket](docs/PROTOCOL.md)
- [Hướng dẫn Windows Agent](agent-windows/README.md)
- [Hướng dẫn Android App](android-app/README.md)
