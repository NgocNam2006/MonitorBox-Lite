## MonitorBox Lite v1.2.9 — Sửa đọc Pin Bluetooth & 2.4GHz, Tên máy thật (ASUS TUF...), Media ±30s, Đồng hồ căn giữa & Đổi màu mọi Widget

### Điểm nâng cấp & sửa lỗi trong `v1.2.9`
- **Sửa lỗi không đọc được Pin thiết bị (cả Bluetooth và 2.4GHz):**
  - Quét ngay khi khởi động và làm mới mỗi `8 giây`.
  - Bổ sung đọc chuẩn **USB HID Battery (`UsagePage 0x85` / `0x06 BatteryStrength`)** cho chuột/bàn phím/tai nghe dongle 2.4GHz.
  - Bổ sung ghép node anh em `BTH` + property `{49CD1F76-5626-4B17-A4E8-18B4AA1A2213} 10` trong fallback PnP để không bị mất tên/pin thiết bị Bluetooth.
- **Hiển thị đúng tên Laptop thay cho mã máy (vd `ASUS TUF Gaming A15`):**
  - Đọc trực tiếp từ BIOS Registry (`SystemManufacturer` + `SystemProductName`) thay cho mã `LAPTOP-XXXXXX`.
- **Widget Đồng hồ (`clock`):**
  - Căn giữa toàn bộ nội dung trong widget, đổi icon pin sang bộ icon mới đẹp hơn dạng viên thuốc có màu theo % pin.
- **Widget Media (`media`):**
  - Thay nút tăng/giảm âm lượng thành nút tua **`-30s` và `+30s`** (bên cạnh `-10s`, `Prev`, `Play/Pause`, `Next`, `+10s`) hỗ trợ cả PC (WinRT SMTC) và Điện thoại.
- **Cho phép chỉnh màu chủ đạo cho TẤT CẢ Widget:**
  - Chọn màu riêng cho từng widget (hoặc bấm **Màu mặc định**) ngay trong bảng chỉnh sửa trên Windows.

### Các tệp đính kèm
- `monitorbox-agent-windows-amd64.exe`
- `MonitorBox-Lite-v1.2.9.apk`
- `HUONG-DAN-SU-DUNG.txt`
- `config.example.json` & `SHA256SUMS.txt`
