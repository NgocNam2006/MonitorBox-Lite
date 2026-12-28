## MonitorBox Lite v1.2.6 — Giao diện Tech HUD, Thanh nhạc nhảy 100% theo âm lượng, Viên thuốc kéo di chuyển & CPU Clock/Temp chuẩn

### Điểm nâng cấp & sửa lỗi trong `v1.2.6`
- **Thanh nhảy phía sau widget nhảy hoàn toàn theo độ lớn của âm lượng nhạc (`Peak`):**
  - 60 thanh mỏng trải đều toàn màn hình, nhấp nhô mượt mà và tỉ lệ trực tiếp theo độ lớn âm lượng thực (`IAudioMeterInformation::GetPeakValue`) của nhạc đang phát.
- **Giao diện Tech HUD mới trên điện thoại (cả màn hình thường & widget):**
  - Nền lưới Tech HUD tinh tế, viền phát sáng nhẹ theo màu chủ đạo từng thẻ, số `tnum` chống rung khi nhảy số, màn hình chờ `SYSTEM LINK // STANDBY`.
- **Viên thuốc kết nối (`LAPTOP-...`) kéo di chuyển được & tự mờ sau 10 giây:**
  - Kéo thả tự do trên màn hình, tự làm mờ xuống `16%` sau 10 giây không tác động và sáng lại ngay khi chạm/kéo.
- **Sửa triệt để đọc xung nhịp hiện tại CPU (reset từ 0 qua native `pdh.dll`) & bổ sung đọc nhiệt độ CPU** từ nhiều nguồn không cần Admin (`PDH Thermal Zone`, `WMI Win32_PerfFormattedData_Counters_ThermalZoneInformation`, `LibreHardwareMonitor`, `OpenHardwareMonitor`, `ACPI`).

### Các tệp đính kèm
- `monitorbox-agent-windows-amd64.exe`
- `MonitorBox-Lite-v1.2.6.apk`
- `HUONG-DAN-SU-DUNG.txt`
- `config.example.json` & `SHA256SUMS.txt`
