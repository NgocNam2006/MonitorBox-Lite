## MonitorBox Lite v0.1.1 — Windows Desktop App & Tùy biến đầy đủ

### Có gì mới ở bản này
- **Ứng dụng Desktop Windows hoàn chỉnh (không còn cửa sổ CMD đen):**
  - Biên dịch với `-H=windowsgui` và ẩn hoàn toàn cửa sổ console của các tiến trình nền (`nvidia-smi`, `powershell`, `reg`).
  - Tự mở cửa sổ **MonitorBox Lite Desktop App** với 4 tab trực quan:
    1. **Tổng quan & Kết nối:** Xem trực tiếp CPU, GPU, RAM, Ổ cứng, tốc độ mạng, số điện thoại đang kết nối, nút **Làm mới IP Tailscale**, mã **QR ghép nối động** và nút **Đổi Token**.
    2. **Control Deck:** Thêm, sửa, đổi màu, xóa, **chạy thử nút ngay trên PC (`▶`)** và đồng bộ tức thì xuống điện thoại.
    3. **Webhook & Thông báo:** Form gửi thử thông báo nổi & Push Value trực tiếp xuống Android kèm lệnh mẫu PowerShell điền sẵn Token.
    4. **Cài đặt hệ thống:** Bật/tắt **Khởi động cùng Windows**, đổi cổng lắng nghe (mặc định `:5353`), đổi tần suất cập nhật và hướng dẫn mở Firewall.
  - **System Tray gốc Windows:** Đóng cửa sổ giao diện vẫn chạy ngầm ở góc đồng hồ (click để mở lại, chuột phải → Thoát).
- **Quét mã QR ghép nối trực tiếp trong app Android** (`Cài đặt → Quét mã QR ghép nối nhanh`).
- **Đi kèm file `HUONG-DAN-SU-DUNG.txt`** đầy đủ từng bước cài đặt & xử lý sự cố.

### Các tệp đính kèm
- `monitorbox-agent-windows-amd64.exe` — Ứng dụng Desktop cho Windows 10/11 (64-bit).
- `MonitorBox-Lite-v0.1.1.apk` — Ứng dụng màn hình phụ cho Android 8.0+.
- `HUONG-DAN-SU-DUNG.txt` — Hướng dẫn cài đặt, kết nối Tailscale & sử dụng chi tiết.
- `config.example.json` — Tệp cấu hình mẫu.
- `SHA256SUMS.txt` — Mã kiểm tra toàn vẹn tệp SHA-256.
