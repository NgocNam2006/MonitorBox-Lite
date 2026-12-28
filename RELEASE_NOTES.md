## MonitorBox Lite v1.2.3 — Sửa xung nhịp CPU thực tế, Nhiệt độ CPU, Pin thiết bị & Gộp CI/Release 1 lần chạy

### Điểm sửa lỗi & nâng cấp trong `v1.2.3`
- **Sửa lỗi xung nhịp CPU luôn đứng yên ở mức cơ bản (vd `3.2/3.2 GHz`):**
  - Đọc hệ số xung thực tế từ Windows Performance Counter (`\Processor Information(_Total)\% Processor Performance`) nhân với xung cơ bản — hiển thị chuẩn xác xung nhịp thực giống Windows Task Manager (tự hạ xuống `1.x GHz` khi nhàn rỗi và tăng Turbo Boost khi tải nặng).
- **Sửa lỗi không hiện nhiệt độ CPU:**
  - Bổ sung đọc nhiệt độ từ **Windows Thermal Zone Performance Counter** (không cần quyền Admin), **LibreHardwareMonitor** (`http://127.0.0.1:8085/data.json` hoặc WMI) và fallback `MSAcpi_ThermalZoneTemperature`.
- **Cải thiện đọc % pin Chuột / Bàn phím / Tai nghe & thêm công cụ kiểm tra:**
  - Ghép tên thiết bị Bluetooth từ các node anh em cùng địa chỉ MAC (khắc phục lỗi Windows tách tên và % pin ra 2 node khác nhau) + luôn chạy fallback `Get-PnpDeviceProperty`.
  - Thêm nút **`🔍 Kiểm tra thiết bị HID / Bluetooth`** ngay trong mục **🔋 Pin thiết bị** trên Windows App để chẩn đoán nhanh thiết bị đang cắm.
- **Sửa lỗi giao diện Mobile:**
  - Thêm khoảng trống an toàn bên phải header thẻ **Media** khi đặt ở góc trên phải để thanh chọn `Auto / PC / ĐT` không bị viên thuốc tên PC che khuất.
- **Gộp Build & Release thành 1 workflow duy nhất** (`.github/workflows/build-and-release.yml`).

### Các tệp đính kèm
- `monitorbox-agent-windows-amd64.exe`
- `MonitorBox-Lite-v1.2.3.apk`
- `HUONG-DAN-SU-DUNG.txt`
- `config.example.json` & `SHA256SUMS.txt`
