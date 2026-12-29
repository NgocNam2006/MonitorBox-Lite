## MonitorBox Lite v2.3.5 — Sửa lỗi Media chế độ PC, Kéo/Bấm Widget Mức âm thanh & Bật/Tắt Thời tiết trên Đồng hồ

### Các cải tiến & sửa lỗi trong `v2.3.5`
- **Sửa triệt để lỗi Media khi chuyển qua chế độ PC không nhận nhạc & ảnh bìa:**
  - Nâng cấp truy vấn Windows SMTC (`media_windows.go`) sang chuẩn `AsTask` (`System.Runtime.WindowsRuntime`) tương thích 100% với Windows PowerShell 5.1 trên mọi máy Windows 10/11 (khắc phục lỗi `.GetAwaiter()` trả về rỗng trước đây).
  - Tự động quét toàn bộ phiên media đang mở (`GetSessions()`) và ưu tiên phiên đang phát (`Playing`), lấy đầy đủ tên bài hát, ca sĩ, thời lượng, ảnh bìa (`Thumbnail`) và hỗ trợ tua ±10s/±30s.
- **Sửa hoàn toàn Widget Mức âm thanh (`VolumeWidgetTile`) để kéo & bấm trực tiếp mượt mà:**
  - Thay thanh tĩnh bằng **thanh trượt `Slider` tương tác thực thụ** cho phép kéo hoặc chạm trực tiếp để đặt chính xác âm lượng Windows từ `0%` đến `100%` (`set_volume` qua Windows COM `IAudioEndpointVolume`).
  - Nâng cấp 3 nút bấm **Giảm (`-`)**, **Tắt/Bật tiếng (`Mute / %`)** và **Tăng (`+`)** to rõ, dễ bấm, phản hồi ngay lập tức.
- **Widget Đồng hồ (`ClockWidgetTile`) bật/tắt thời tiết & chống cắt chữ khi thu nhỏ:**
  - Thêm nút chạm nhanh **biểu tượng Mặt trời** ngay cạnh dòng ngày tháng trên điện thoại (bên cạnh công tắc cấu hình trên PC) để bật/tắt dòng thời tiết tức thì chỉ với 1 chạm.
  - Tự động co tỉ lệ cỡ chữ đồng hồ và dòng thời tiết khi thu nhỏ widget để **không bao giờ bị cắt mất nửa dòng thời tiết**.

### Các tệp đính kèm
- `MonitorBox-Lite-Windows-v2.3.5.zip` *(khuyên tải trên trình duyệt)*
- `monitorbox-agent-windows-amd64.exe`
- `MonitorBox-Lite-v2.3.5.apk` *(bản Release đã ký Keystore)*
- `HUONG-DAN-SU-DUNG.txt`
- `config.example.json` & `SHA256SUMS.txt`
