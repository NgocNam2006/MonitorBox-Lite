# Đóng góp cho MonitorBox Lite

Cảm ơn bạn đã quan tâm và muốn đóng góp cho **MonitorBox Lite** (`NgocNam2006/MonitorBox-Lite`).

## 1. Cấu trúc mã nguồn

```text
MonitorBox-Lite/
├── agent/
│   ├── PhoneBox.Agent/          # Desktop Agent (.NET 10, cổng cục bộ 8585, Wi-Fi/Tailscale 8586)
│   └── PhoneBox.Agent.Tests/    # Unit tests cho Desktop Agent
├── android/                     # Ứng dụng Android (Kotlin/Java + WebView Panel, package com.monitorbox.lite)
├── .github/workflows/           # CI/CD tự động build Windows & Android Release APK
└── README.md
```

## 2. Yêu cầu môi trường phát triển

- **Desktop Agent (Windows):** [.NET 10 SDK](https://dotnet.microsoft.com/download/dotnet/10.0)
- **Android App:** JDK 17 + Android SDK (compileSdk 36, minSdk 21)

### Build & Chạy thử cục bộ

```bash
# Chạy unit test Windows Agent
dotnet test agent/PhoneBox.Agent.Tests --nologo

# Publish Windows Agent (single-file x64)
dotnet publish agent/PhoneBox.Agent -c Release -f net10.0-windows10.0.19041.0 -r win-x64 --self-contained true -p:PublishSingleFile=true -o out

# Build Android APK (flavor github)
cd android
./gradlew assembleGithubDebug --console=plain
```

## 3. Quy tắc đóng góp (Pull Request & Issues)

- **Báo lỗi (Bug Report):** Vui lòng ghi rõ phiên bản MonitorBox Lite (`v3.x`), phiên bản Windows/Android, cách kết nối (USB / Wi-Fi / Tailscale) và các bước tái hiện lỗi.
- **Đề xuất tính năng / Widget mới:** Mở Issue mô tả rõ giao diện mong muốn, nguồn dữ liệu và ảnh hưởng tới hiệu năng/pin.
- **Pull Request:**
  - Tạo nhánh mới từ `main` với tên rõ nghĩa (VD: `fix/wifi-reconnect`, `feat/new-widget`).
  - Giữ nguyên **package name** `com.monitorbox.lite`, **cổng mặc định** `8585` (local) / `8586` (LAN/Tailscale) và hỗ trợ đầy đủ **Tiếng Việt** cho các chuỗi hiển thị mới.
  - Không commit file khóa bí mật (`.keystore`, `.pfx`, API key, token cá nhân).
  - Đảm bảo cả build Windows Agent (`.NET 10`) và Android (`assembleGithubRelease`) đều thành công trên CI.

## 4. Giấy phép

Mọi đóng góp cho dự án được phát hành theo giấy phép **MIT** (xem [LICENSE](LICENSE)).
