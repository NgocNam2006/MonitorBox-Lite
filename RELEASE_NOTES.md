## MonitorBox Lite v2.0.2 — Ký số Release Keystore cho Android & Xác minh chữ ký số Authenticode + Gói ZIP cho Windows

### Điểm nâng cấp trong `v2.0.2`
- **Ký số Android Release Keystore (`MonitorBox-Lite-v2.0.2.apk`):**
  - Build bản **Release APK** ký bằng Keystore riêng (`monitorbox-release.jks` lưu bảo mật trong GitHub Secrets) và kiểm tra chữ ký tự động bằng `apksigner verify` — giúp cài đặt & cập nhật mượt mà trên Android.
- **Xác minh & Đóng gói Windows Agent (`MonitorBox-Lite-Windows-v2.0.2.zip` + `.exe`):**
  - Nhúng đầy đủ thông tin **PE VersionInfo & Manifest (`asInvoker`)** (`winres.json`) vào `monitorbox-agent-windows-amd64.exe`.
  - Ký số **Authenticode SHA256 + Timestamp DigiCert** bằng `signtool.exe`.
  - Đính kèm gói **`MonitorBox-Lite-Windows-v2.0.2.zip`** (giúp trình duyệt tải nhanh ít bị cảnh báo hơn tải file `.exe` trần) kèm chứng chỉ `MonitorBox-Lite-Cert.cer` và script `Cai-Chung-Chi-Tin-Cay.bat` (chạy bằng quyền Admin 1 lần để Windows tin cậy tuyệt đối chữ ký số của ứng dụng).

### Các tệp đính kèm
- `MonitorBox-Lite-Windows-v2.0.2.zip` *(khuyên tải trên trình duyệt)*
- `monitorbox-agent-windows-amd64.exe`
- `MonitorBox-Lite-v2.0.2.apk` *(bản Release đã ký Keystore)*
- `HUONG-DAN-SU-DUNG.txt`
- `config.example.json` & `SHA256SUMS.txt`
