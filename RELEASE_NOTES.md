## MonitorBox Lite v2.3.3 — Sửa lỗi mất tên GPU & Hiển thị tên CPU/GPU trên toàn bộ Widget liên quan

### Điểm sửa lỗi & nâng cấp trong `v2.3.3`
- **Sửa triệt để lỗi mất tên GPU (Windows Agent + Android):**
  - Tự động giữ lại tên GPU đã nhận khi `nvidia-smi` phản hồi chậm trên laptop NVIDIA Optimus, đồng thời bổ sung fallback đọc tên GPU từ Windows WMI (`Win32_VideoController`) cho cả card NVIDIA, AMD Radeon và Intel.
  - Khôi phục hiển thị tên GPU ngay trên thẻ **GPU (`stat`)** cùng xung nhịp và nhiệt độ.
- **Hiển thị tên GPU trên toàn bộ Widget liên quan đến GPU:**
  - Đầy đủ tên card đồ họa trên **GPU (`stat`)**, **Bộ nhớ RAM & VRAM (`memory`)**, **Dung lượng VRAM (`vram`)**, **Xung nhịp GPU (`gpu_clock`)**, **Nhiệt độ GPU (`gpu_temp`)**, **Vòng đo Gauge (`gauge`)**, **Biểu đồ trực tiếp (`chart`)** và **Chỉ số hệ thống (`meters`)**.
- **Hiển thị tên CPU trên toàn bộ Widget liên quan đến CPU:**
  - Đầy đủ tên bộ xử lý trên **CPU (`stat`)**, **Xung nhịp CPU (`cpu_clock`)**, **Nhiệt độ CPU (`cpu_temp`)**, **Vòng đo Gauge (`gauge`)**, **Biểu đồ trực tiếp (`chart`)** và **Chỉ số hệ thống (`meters`)**.

### Các tệp đính kèm
- `MonitorBox-Lite-Windows-v2.3.3.zip` *(khuyên tải trên trình duyệt)*
- `monitorbox-agent-windows-amd64.exe`
- `MonitorBox-Lite-v2.3.3.apk` *(bản Release đã ký Keystore)*
- `HUONG-DAN-SU-DUNG.txt`
- `config.example.json` & `SHA256SUMS.txt`
