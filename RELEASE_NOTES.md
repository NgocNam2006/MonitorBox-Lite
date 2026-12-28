## MonitorBox Lite v1.2.7 — Xung nhịp CPU theo `Xung tối đa × % sử dụng` & Tên CPU/GPU trên Widget

### Điểm cập nhật trong `v1.2.7`
- **Xung nhịp hiện tại CPU (`CPUFreqGHz`):**
  - Tính trực tiếp theo công thức `CPUMaxFreqGHz × (CPUPercent / 100)` giúp giá trị xung hiện tại phản ánh đúng theo % tải CPU và không bao giờ vượt quá xung tối đa.
- **Hiển thị tên CPU & tên GPU trên Widget:**
  - Thẻ **CPU** tự động đọc và hiển thị tên bộ xử lý (ví dụ `AMD Ryzen 7 7445HS`, `Intel Core i5...`).
  - Thẻ **GPU** hiển thị tên card đồ họa (ví dụ `NVIDIA GeForce RTX 3050...`).

### Các tệp đính kèm
- `monitorbox-agent-windows-amd64.exe`
- `MonitorBox-Lite-v1.2.7.apk`
- `HUONG-DAN-SU-DUNG.txt`
- `config.example.json` & `SHA256SUMS.txt`
