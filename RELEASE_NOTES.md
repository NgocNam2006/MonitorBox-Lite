## MonitorBox Lite v2.3.1 — Sửa triệt để lỗi đọc Pin thiết bị (Tai nghe, Tay cầm, Chuột, Bàn phím) & Hiển thị Nhiệt độ CPU trên toàn bộ Widget CPU

### Điểm sửa lỗi & nâng cấp trong `v2.3.1`
- **Sửa triệt để lỗi không nhận diện được pin thiết bị (`PIN THIẾT BỊ`):**
  - Khắc phục lỗi `queryStandardHidBattery` gọi `HidD_GetFeature` lên mọi thiết bị HID làm treo luồng quét pin từ bản `v1.2.9+` — nay lọc chặt chỉ gọi đúng chuẩn HID Battery (`UsagePage 0x85 / 0x06`) và cập nhật kết quả SetupAPI Bluetooth **ngay lập tức (<20ms)** mà không phải chờ quét USB HID/PowerShell.
  - Bổ sung đọc pin **Tay cầm không dây Xbox / XInput** trực tiếp qua `xinput1_4.dll` (`XInputGetBatteryInformation`).
  - Mở rộng bộ nhận diện tự động cho các dòng chuột, bàn phím, tai nghe, tay cầm phổ biến (`MCHOSE`, `Realfit`, `AULA NOVA75/F75`, `VGN/VXE/ATK`, `Flydigi`, `GameSir`, `8BitDo`, `Xbox`, `DualSense`...) và thêm timeout 8 giây cho fallback PnP.
- **Hiển thị Nhiệt độ CPU trên TẤT CẢ widget liên quan đến CPU:**
  - Thẻ **CPU** (`stat`), **Vòng đo Gauge (`gauge`)**, **Biểu đồ trực tiếp (`chart`)**, **Xung nhịp CPU (`cpu_clock`)**, **Tổng hợp hệ thống (`meters`)**, **Sức khỏe PC (`pc_health`)** và **Nhiệt độ CPU (`cpu_temp`)** đều hiển thị nhiệt độ CPU (`°C`) kèm đổi màu cảnh báo khi nóng.

### Các tệp đính kèm
- `MonitorBox-Lite-Windows-v2.3.1.zip` *(khuyên tải trên trình duyệt)*
- `monitorbox-agent-windows-amd64.exe`
- `MonitorBox-Lite-v2.3.1.apk` *(bản Release đã ký Keystore)*
- `HUONG-DAN-SU-DUNG.txt`
- `config.example.json` & `SHA256SUMS.txt`
