## MonitorBox Lite v2.5.0 — Chế độ Màn hình phụ mở rộng (HDMI không dây 60–144 FPS qua Wi-Fi / Tailscale)

### Tính năng nổi bật trong `v2.5.0`
- **🖥️ Màn hình phụ mở rộng (HDMI không dây — Kéo tab & cửa sổ như màn hình rời):**
  - Biến điện thoại Android thành màn hình phụ mở rộng thực thụ, hoạt động trực tiếp trên **cùng kết nối Wi-Fi / Tailscale (cổng `5353` + Token)** mà không cần cắm dây hay mở thêm cổng.
  - Tự động phát hiện danh sách màn hình Windows (`EnumDisplayMonitors`) và kiểm tra Virtual Display Driver (IDD), có nút mở nhanh **Windows Display Settings (`ms-settings:display`)** để bật *Extend these displays* và kéo thả cửa sổ/tab qua lại giữa laptop và điện thoại.
- **⚡ Hỗ trợ tần số quét cao `60 – 144 FPS`:**
  - Thanh trượt tùy chỉnh từ `60` đến `144 FPS` kèm 4 nút chọn nhanh **`60` · `90` · `120` · `144` FPS**, tùy chọn độ phân giải tối đa (`960p / 1280p / 1600p / 1920p`) và chất lượng nén JPEG (`45%–90%`).
- **👆 Điều khiển cảm ứng ngược từ điện thoại lên Windows:**
  - Chạm = Click trái · Chạm đúp = Double Click · Nhấn giữ = Click phải · Kéo ngón tay = Kéo thả cửa sổ/tab mượt mà (tần số lấy mẫu chạm 12ms).
- **🔀 Chuyển chế độ linh hoạt ngay trong Cài đặt trên Laptop:**
  - Mục **`🖥️ Màn phụ HDMI (Kéo tab)`** trong cài đặt Windows cho phép bật/tắt tức thì giữa chế độ **Dashboard Widget** và **Màn hình phụ mở rộng**.
  - Trên điện thoại có thanh HUD gọn góc trên phải (tự mờ sau 4.5s) hiển thị FPS thực tế kèm nút **Widget** để chuyển tạm về Dashboard bất cứ lúc nào.

### Các tệp đính kèm
- `MonitorBox-Lite-Windows-v2.5.0.zip` *(khuyên tải trên trình duyệt)*
- `monitorbox-agent-windows-amd64.exe`
- `MonitorBox-Lite-v2.5.0.apk` *(bản Release đã ký Keystore)*
- `HUONG-DAN-SU-DUNG.txt`
- `config.example.json` & `SHA256SUMS.txt`
