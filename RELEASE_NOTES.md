## MonitorBox Lite v2.3.2 — Cập nhật OTA GitHub trực tiếp, Giao diện PC mới, GIF động mượt, Hiệu ứng Widget mạnh hơn & Đồng bộ phiên bản

### Các tính năng & cải tiến mới trong `v2.3.2`
- **Cập nhật OTA trực tiếp từ GitHub (Windows & Android):**
  - **Không chuyển qua trình duyệt:** Tải trực tiếp file `.exe` (trên Windows, tự động thay thế & khởi động lại) và file `.apk` (trên Android với thanh tiến trình trực tiếp & mở trình cài đặt nội bộ qua `FileProvider`).
  - **Bộ đọc Markdown (`.md`) tích hợp:** Bảng thông báo cập nhật kính mờ hiện đại, hiển thị đẹp mắt tiêu đề `# / ## / ###`, danh sách gạch đầu dòng, chữ in đậm và code inline từ GitHub Release Notes.
  - **Vị trí tiện lợi trên điện thoại:** Mục **Cập nhật OTA GitHub** được đặt ngay trong **Tab / Hộp thoại Kết nối** để kiểm tra & nâng cấp nhanh chỉ với 1 chạm.
- **Yêu cầu cùng phiên bản để kết nối:**
  - PC và Điện thoại bắt buộc phải dùng cùng phiên bản; nếu lệch phiên bản, ứng dụng sẽ thông báo rõ phiên bản hai máy và hiển thị nút **Cập nhật OTA ngay**.
- **Hiệu ứng Widget mạnh & nổi bật hơn:**
  - Viền sáng phát quang nhịp thở (`breathing glow`) dày và rõ nét hơn, dải ánh sáng đỉnh thẻ (`top sheen`) cùng lớp phủ màu chuyển sắc nhẹ bên trong thẻ khi bật **Hiệu ứng Widget**.
- **Hiển thị Nhiệt độ GPU trên toàn bộ widget liên quan đến GPU:**
  - Đầy đủ nhiệt độ GPU (`°C`) trên **GPU (`stat`)**, **Bộ nhớ RAM & VRAM (`memory`)**, **Dung lượng VRAM (`vram`)**, **Xung nhịp GPU (`gpu_clock`)**, **Vòng đo Gauge (`gauge`)**, **Biểu đồ trực tiếp (`chart`)**, **Tổng hợp hệ thống (`meters`)**, **Sức khỏe PC (`pc_health`)** và **Nhiệt độ GPU (`gpu_temp`)**.
- **Sửa lỗi ảnh GIF bị đứng im (`Ảnh / GIF`):**
  - Sử dụng `ImageDecoder` + `AnimatedImageDrawable` gốc của Android để phát ảnh GIF và WebP động mượt mà lặp vô hạn thay vì chỉ giải mã khung hình tĩnh.
- **Căn giữa đồng hồ (`Đồng hồ & Thời tiết`):**
  - Toàn bộ dòng trạng thái, đồng hồ số, ngày tháng và thời tiết được căn giữa cân đối trong khung widget.
- **Làm mới giao diện Windows PC & mở rộng bảng màu Widget:**
  - Giao diện ứng dụng máy tính nâng cấp sang phong cách kính mờ tối (`Frosted Dark Glass`) tinh tế hơn.
  - Tăng bảng màu chọn nhanh từ 12 lên **28 màu** kèm **bộ chọn mã màu tự do (`color picker`)** cho TẤT CẢ widget (bao gồm cả màu Giờ và Phút của Đồng hồ).

### Các tệp đính kèm
- `MonitorBox-Lite-Windows-v2.3.2.zip` *(khuyên tải trên trình duyệt)*
- `monitorbox-agent-windows-amd64.exe`
- `MonitorBox-Lite-v2.3.2.apk` *(bản Release đã ký Keystore)*
- `HUONG-DAN-SU-DUNG.txt`
- `config.example.json` & `SHA256SUMS.txt`
