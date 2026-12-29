## MonitorBox Lite v2.3.5 — Sửa thao tác Kéo/Bấm Widget Mức âm thanh & Bật/Tắt Thời tiết + Chống cắt chữ trên Đồng hồ

### Các cải tiến & sửa lỗi trong `v2.3.5`
- **Sửa hoàn toàn Widget Mức âm thanh (`VolumeWidgetTile`) để kéo & bấm trực tiếp mượt mà:**
  - Thay thanh hiển thị tĩnh bằng **thanh trượt `Slider` tương tác thực thụ**: kéo hoặc chạm trực tiếp vào thanh để đặt chính xác âm lượng Windows từ `0%` đến `100%` qua lệnh `set_volume` (COM `IAudioEndpointVolume` trên Windows).
  - Nâng cấp 3 nút bấm **Giảm (`-`)**, **Tắt/Bật tiếng (`Mute / %`)** và **Tăng (`+`)** to rõ, dễ bấm, phản hồi ngay lập tức và đồng bộ hiệu ứng viền phát quang.
- **Widget Đồng hồ (`ClockWidgetTile`) bật/tắt thời tiết & chống cắt chữ khi thu nhỏ:**
  - Bổ sung nút chạm nhanh **biểu tượng Mặt trời** ngay cạnh dòng ngày tháng trên điện thoại (bên cạnh công tắc cấu hình trên PC) để bật/tắt dòng thời tiết tức thì chỉ với 1 chạm.
  - Tự động co tỉ lệ cỡ chữ đồng hồ và dòng thời tiết khi thu nhỏ widget để **không bao giờ bị cắt mất nửa dòng thời tiết** như trước.

### Các tệp đính kèm
- `MonitorBox-Lite-Windows-v2.3.5.zip` *(khuyên tải trên trình duyệt)*
- `monitorbox-agent-windows-amd64.exe`
- `MonitorBox-Lite-v2.3.5.apk` *(bản Release đã ký Keystore)*
- `HUONG-DAN-SU-DUNG.txt`
- `config.example.json` & `SHA256SUMS.txt`
