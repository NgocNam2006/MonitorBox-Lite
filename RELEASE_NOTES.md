## MonitorBox Lite v2.5.1 — Cô lập dữ liệu tuyệt đối theo từng máy tính (`MachineID` + `%APPDATA%`)

### Điểm sửa lỗi & nâng cấp bảo mật trong `v2.5.1`
- **Cô lập dữ liệu 100% giữa các máy tính Windows (không bao giờ bị máy này chỉnh ảnh hưởng máy khác):**
  - Mỗi máy tính tự sinh định danh phần cứng duy nhất **`machine_id`** từ Windows Registry (`MachineGuid`, dạng `mbx-xxxxxxxxxxxxxxxx`).
  - File cấu hình `config.json` được lưu riêng theo từng máy tại **`%APPDATA%\MonitorBoxLite\<machine_id>\config.json`** thay vì nằm chung cạnh `.exe`.
  - Nếu sao chép thư mục ứng dụng hoặc `config.json` sang máy tính khác, hệ thống tự động phát hiện lệch `machine_id` và **cấp lại `api_token` mới hoàn toàn** để hai máy tuyệt đối độc lập.
- **Khóa xác thực `machineId` xuyên suốt Wi-Fi Discovery, QR & WebSocket (Android + Windows):**
  - `/api/health`, `/api/discover`, UDP broadcast, `/api/pair/claim`, mã QR và WebSocket `/api/ws` đều đính kèm và đối chiếu `machineId` (trả `409 Conflict` nếu địa chỉ IP trỏ sang máy tính khác).
  - Sửa lỗi trên Android trước đây gộp chung URL của máy cũ vào danh sách URL của máy mới khi bấm **Lưu & Kết nối**, giúp mỗi lần ghép nối chỉ trỏ duy nhất tới đúng máy tính đã chọn.
  - Danh sách quét Wi-Fi phân biệt từng máy theo `machineId` thay vì tên máy, không bị ghi đè khi 2 máy có tên giống nhau.

### Các tệp đính kèm
- `MonitorBox-Lite-Windows-v2.5.1.zip` *(khuyên tải trên trình duyệt)*
- `monitorbox-agent-windows-amd64.exe`
- `MonitorBox-Lite-v2.5.1.apk` *(bản Release đã ký Keystore)*
- `HUONG-DAN-SU-DUNG.txt`
- `config.example.json` & `SHA256SUMS.txt`
