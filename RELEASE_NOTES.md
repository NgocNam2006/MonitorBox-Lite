## MonitorBox Lite v2.3.4 — Tối ưu Widget Media chống mất nút, Co giãn đúng Form & Sửa hiển thị Ảnh bìa nhạc

### Các nâng cấp & sửa lỗi trong `v2.3.4`
- **Tối ưu bố cục Widget Media (`Trình phát nhạc`) tự co giãn theo kích thước:**
  - Dùng `BoxWithConstraints` tự tính toán tỉ lệ ảnh bìa, cỡ chữ, chiều cao nút tua (`-30s / -10s / +10s / +30s`), nút `Prev / Play-Pause / Next` và thanh tiến trình theo đúng chiều rộng & chiều cao thực tế của khung widget — **thu nhỏ hay phóng to vẫn đúng form và không bao giờ bị mất nút**.
- **Tên bài hát cố định 1 dòng gọn gàng:**
  - Hiển thị tối đa 1 dòng; nếu tên bài hát quá dài sẽ tự động rút gọn bằng dấu `...` giúp bố cục luôn đều và đẹp.
- **Sửa lỗi hiển thị ảnh bìa trên Media (cả PC Windows lẫn Điện thoại):**
  - **Windows Agent:** Trích xuất trực tiếp ảnh bìa (`$p.Thumbnail`) từ Windows SMTC (Spotify, YouTube trên Brave/Chrome/Edge, ứng dụng nhạc Windows), tự thu gọn JPEG 180×180 và cache theo bài hát để nhẹ CPU/băng thông.
  - **Android:** Giải mã & cache ảnh bìa từ PC, đồng thời bổ sung fallback đọc `METADATA_KEY_DISPLAY_ICON` và `ALBUM_ART_URI` / `ART_URI` cho nhạc phát trực tiếp trên điện thoại.

### Các tệp đính kèm
- `MonitorBox-Lite-Windows-v2.3.4.zip` *(khuyên tải trên trình duyệt)*
- `monitorbox-agent-windows-amd64.exe`
- `MonitorBox-Lite-v2.3.4.apk` *(bản Release đã ký Keystore)*
- `HUONG-DAN-SU-DUNG.txt`
- `config.example.json` & `SHA256SUMS.txt`
