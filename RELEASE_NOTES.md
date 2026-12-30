## MonitorBox Lite v3.0.9 — Sửa lỗi báo không mở được Firewall trên Windows (`ShellExecuteEx` `.bat` trực tiếp + Copy lệnh CMD)

### Các sửa lỗi & nâng cấp trong `v3.0.9`
- **🛡 Sửa lỗi mở Firewall qua CMD bị lỗi thoát dấu ngoặc (`cmd.exe /c ""...""`):**
  - Chạy trực tiếp file `.bat` qua Windows `ShellExecuteEx` (`Verb = "runas"`) để Windows tự xử lý đường dẫn chuẩn trên mọi máy (kể cả đường dẫn không có khoảng trắng hoặc có dấu tiếng Việt).
  - Phân biệt rõ ràng giữa **bấm Cancel ở UAC** (`Win32Exception 1223`) với **lỗi thực tế từ `netsh`** (đọc log từ file tạm và báo chi tiết lỗi nếu có).
  - Thêm nút **📋 Copy lệnh CMD (Admin)** ngay cạnh nút mở Firewall tự động để dự phòng chạy tay 1 dòng trong Command Prompt (Run as administrator).

### Các tệp đính kèm
- `MonitorBox-Lite-Windows-v3.0.9.zip` *(khuyên tải trên trình duyệt)*
- `MonitorBox-Lite-Agent-win-x64.exe`
- `MonitorBox-Lite-v3.0.9.apk` *(bản Release đã ký Keystore, package `com.monitorbox.lite`)*
- `SHA256SUMS.txt` & `LICENSE`
