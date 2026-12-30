# MonitorBox Lite (`v3.0.0`)

**MonitorBox Lite** biến điện thoại Android thành màn hình phụ để bàn & bảng điều khiển đa năng cho máy tính Windows, kết nối qua **USB, Wi-Fi LAN hoặc Tailscale** với mã hóa TLS và ghép nối QR.

> **Nền tảng & Bản quyền:** Phiên bản `v3.0.0+` được xây dựng trên nền mã nguồn mở [PhoneBox](https://github.com/ersinkoc/phonebox) theo giấy phép **MIT** (xem [LICENSE](LICENSE)), đổi thương hiệu sang **MonitorBox Lite**, package Android **`com.monitorbox.lite`** và cổng mặc định **`8585`**.  
> Toàn bộ mã nguồn dòng `v1.0 – v2.5.1` trước đây được lưu an toàn tại nhánh [`backup-v2.5.1`](https://github.com/NgocNam2006/MonitorBox-Lite/tree/backup-v2.5.1).

---

## Thông số & Cấu hình mặc định

| Thành phần | Giá trị |
| --- | --- |
| **Tên ứng dụng** | `MonitorBox Lite` |
| **Android Package Name** | `com.monitorbox.lite` |
| **Cổng mặc định (Local & API)** | `8585` (`http://127.0.0.1:8585`) |
| **Nền tảng Desktop Agent** | Windows x64 (.NET 10, self-contained single-file, không cần cài thêm runtime) |
| **Nền tảng Mobile** | Android 5.0+ (API 21+), bản Release đã ký Keystore |
| **Ngôn ngữ** | Đa ngôn ngữ (hỗ trợ đầy đủ **Tiếng Việt** & 25+ ngôn ngữ khác) |

---

## Tính năng chính

- **Trình chỉnh sửa bố cục lưới trực quan trên PC (`http://127.0.0.1:8585`):**
  - Nhiều trang, kéo thả & thay đổi kích thước từng widget, xem trước trực tiếp (Live Preview), hỗ trợ nhiều mẫu bố cục sẵn (Templates) và tùy biến chủ đề, màu sắc, độ bo góc, chế độ ban đêm & bảo vệ màn hình OLED.
- **Đầy đủ bộ Widget hệ thống & điều khiển:**
  - Giám sát CPU, GPU, RAM, VRAM, Ổ đĩa, Mạng, Ping, Pin thiết bị, Tiến trình PC.
  - Trình phát nhạc hợp nhất (Windows SMTC + Spotify + thiết bị), Bộ trộn âm lượng hệ thống & ứng dụng.
  - Đồng hồ số / đồng hồ kim, Lịch, Thời tiết, Pomodoro, Hẹn giờ, Ghi chú, Phím tắt điều khiển (Shortcuts / Stream Deck), Cầu nối điện thoại (Clipboard, thông báo, pin), Home Assistant / MQTT & Webhook.
- **Kết nối bảo mật & Cô lập dữ liệu từng máy:**
  - Mỗi máy tính lưu cấu hình, chứng chỉ TLS và mã ghép nối riêng biệt cục bộ — không chia sẻ hay ghi đè dữ liệu giữa các máy tính khác nhau.
  - Hỗ trợ kết nối linh hoạt qua **Wi-Fi LAN**, **Tailscale** hoặc **cáp USB (ADB reverse cổng `8585`)**.

---

## Cài đặt & Sử dụng nhanh

1. Tải bản phát hành mới nhất tại **[Releases](https://github.com/NgocNam2006/MonitorBox-Lite/releases)**:
   - **Windows:** Tải `MonitorBox-Lite-Windows-v3.0.0.zip`, giải nén và chạy ứng dụng.
   - **Android:** Tải và cài đặt `MonitorBox-Lite-v3.0.0.apk`.
2. Trên Windows, bấm biểu tượng **MonitorBox Lite** dưới khay hệ thống (System Tray) → mở **Settings** tại `http://127.0.0.1:8585`.
3. Vào mục ghép nối (Pairing) → quét mã **QR** (hoặc dán link ghép nối) trên ứng dụng **MonitorBox Lite** ở điện thoại Android (đảm bảo cả 2 máy cùng Wi-Fi hoặc cùng mạng Tailscale).

---

## Cấu trúc dự án

```text
MonitorBox-Lite/
├── agent/
│   ├── PhoneBox.Agent/          # Desktop Agent (.NET 10, cổng mặc định 8585)
│   └── PhoneBox.Agent.Tests/    # Bộ unit test
├── android/                     # Ứng dụng Android (package com.monitorbox.lite)
├── docs/                        # Tài liệu kỹ thuật
├── .github/workflows/           # CI/CD tự động build Windows .exe/.zip & Android Release APK
├── RELEASE_NOTES.md
└── LICENSE                      # MIT License
```
