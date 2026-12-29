## MonitorBox Lite v2.3.6 — Đồng bộ Nguồn phát Media (PC / Điện thoại / Auto) & Hoàn thiện bộ sửa lỗi Media, Âm lượng, Đồng hồ

### Các sửa lỗi & cải tiến trong `v2.3.6`
- **Sửa lỗi chọn chế độ PC / Điện thoại trên Media vẫn hiện `Auto`:**
  - Tự động đồng bộ cấu hình `Nguồn phát` (`PC` / `Điện thoại` / `Auto`) từ trình chỉnh sửa trên Windows PC xuống điện thoại ngay khi bấm **Lưu (Save)**.
  - Đưa nút chuyển nguồn **`Auto / PC / ĐT`** ra ngay cạnh tên ứng dụng phát nhạc (tránh bị thanh kết nối góc trên phải che khuất) để dễ dàng chạm chuyển trực tiếp trên điện thoại.
- **Bao gồm toàn bộ nâng cấp từ `v2.3.5`:**
  - Sửa triệt để truy vấn Windows SMTC chuẩn `AsTask` cho PowerShell 5.1 để chế độ **PC** nhận đầy đủ tên bài hát, ca sĩ, thời lượng, ảnh bìa (`Thumbnail`) và tua ±10s/±30s.
  - Thanh trượt **`Slider` tương tác trực tiếp** + nút `- / Mute / +` to rõ trên Widget **Mức âm thanh** (`0%–100%` qua Windows COM `IAudioEndpointVolume`).
  - Nút chạm nhanh bật/tắt thời tiết + tự co tỉ lệ chống cắt chữ trên Widget **Đồng hồ**.

### Các tệp đính kèm
- `MonitorBox-Lite-Windows-v2.3.6.zip` *(khuyên tải trên trình duyệt)*
- `monitorbox-agent-windows-amd64.exe`
- `MonitorBox-Lite-v2.3.6.apk` *(bản Release đã ký Keystore)*
- `HUONG-DAN-SU-DUNG.txt`
- `config.example.json` & `SHA256SUMS.txt`
