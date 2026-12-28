## MonitorBox Lite v1.2.5 — Giao diện Tech HUD, Viên thuốc kết nối kéo di chuyển & tự mờ sau 10s, Sửa xung nhịp & nhiệt độ CPU

### Điểm nâng cấp & sửa lỗi trong `v1.2.5`
- **Giao diện Tech HUD mới trên điện thoại (cả màn hình thường & widget):**
  - Nền lưới **Tech HUD** tinh tế kết hợp viền phát sáng nhẹ theo màu chủ đạo của từng thẻ, số hiển thị dạng `tabular numerals` (`tnum`) không bị rung khi nhảy giây/thông số.
  - Màn hình chờ kết nối (`SYSTEM LINK // STANDBY` / `SIGNAL DETECTED // LAN`) gọn gàng, hiện đại hơn.
- **Viên thuốc kết nối góc phải (`LAPTOP-...`) kéo di chuyển được & tự mờ sau 10 giây:**
  - Kéo tự do tới bất kỳ vị trí nào trên màn hình để không bao giờ che nút `Auto / PC / ĐT` hay widget khác.
  - Tự động làm mờ xuống `16%` sau **10 giây** không chạm/kéo, chạm hoặc kéo lại là sáng rõ ngay lập tức.
- **Sửa triệt để đọc xung nhịp hiện tại CPU & bổ sung đọc nhiệt độ CPU:**
  - Chuyển sang đọc trực tiếp qua **Windows native `pdh.dll`** (`PdhAddEnglishCounterW` cho `\Processor Information(_Total)\% Processor Performance`) — khởi đầu từ `0`, không lấy mặc định `MaxMhz` làm giá trị hiện tại và đảm bảo xung hiện tại không bao giờ vượt quá xung tối đa hiển thị.
  - Bổ sung đọc nhiệt độ CPU qua **PDH Thermal Zone**, **WMI `Win32_PerfFormattedData_Counters_ThermalZoneInformation`** (không cần quyền Admin), **LibreHardwareMonitor**, **OpenHardwareMonitor** và **ACPI Thermal Zone**.

### Các tệp đính kèm
- `monitorbox-agent-windows-amd64.exe`
- `MonitorBox-Lite-v1.2.5.apk`
- `HUONG-DAN-SU-DUNG.txt`
- `config.example.json` & `SHA256SUMS.txt`
