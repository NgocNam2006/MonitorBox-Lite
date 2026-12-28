## MonitorBox Lite v1.2.1 — Sửa triệt để đọc % Pin Chuột, Bàn phím & Tai nghe (Bluetooth + USB 2.4GHz)

### Điểm sửa lỗi trong `v1.2.1`
- **Bổ sung bộ đọc pin USB HID trực tiếp (`hid.dll`) cho chuột & bàn phím không dây 2.4GHz** (trước đây Windows không tự cấp % pin cho đầu thu USB qua SetupAPI):
  - **Logitech HID++ 2.0 (`VID 0x046D`):** Hỗ trợ chuột, bàn phím, tai nghe dùng đầu thu Unifying, Bolt, Lightspeed hoặc Bluetooth HID++ (G304, G Pro X Superlight, MX Master/Anywhere, K380/K580...).
  - **Razer Wireless (`VID 0x1532`):** Hỗ trợ chuột & bàn phím không dây Razer (Viper, DeathAdder, Basilisk, Orochi...).
  - **SONiX 2.4GHz (`VID 0x05AC / 0x0C45`):** Hỗ trợ bàn phím AULA / AJAZZ dùng đầu thu 2.4GHz.
- **Sửa lỗi đọc % pin Bluetooth LE / Classic trên Windows 11:**
  - Hỗ trợ đọc cả 2 kiểu dữ liệu `BYTE` và `UINT32` của `DEVPKEY_Device_BatteryLevel`.
  - Bổ sung cơ chế fallback `Get-PnpDeviceProperty` để mọi thiết bị Bluetooth báo pin trong *Windows Settings › Bluetooth* đều hiển thị đầy đủ trên MonitorBox Lite.

### Các tệp đính kèm
- `monitorbox-agent-windows-amd64.exe` — Ứng dụng Desktop Windows 10/11 (tự động thay thế bản cũ đang chạy trên cổng `5353`).
- `MonitorBox-Lite-v1.2.1.apk` — Ứng dụng Android (màn hình ngang OLED + 23 modules + sóng nhạc nền Bass Visualizer).
- `HUONG-DAN-SU-DUNG.txt` — Hướng dẫn sử dụng.
- `config.example.json` & `SHA256SUMS.txt`.
