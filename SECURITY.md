# Chính sách Bảo mật (Security Policy)

## Phiên bản được hỗ trợ

| Phiên bản | Trạng thái hỗ trợ |
| --- | --- |
| `v3.0.x` (nhánh `main`) | ✅ Đang hỗ trợ và cập nhật bảo mật |
| `<= v2.5.x` (`backup-v2.5.1`) | ❌ Không còn hỗ trợ (chỉ lưu trữ) |

## Mô hình bảo mật của MonitorBox Lite

- **Chạy cục bộ & Cô lập từng máy:** MonitorBox Lite không sử dụng máy chủ đám mây trung gian để lưu dữ liệu cá nhân. Mọi cấu hình, chứng chỉ TLS và mã ghép nối được lưu riêng biệt trên từng máy tính.
- **Giao diện cấu hình chỉ mở trên Localhost:** Trang Cài đặt (`http://127.0.0.1:8585`) chỉ chấp nhận truy cập từ chính máy tính đang chạy Agent (`127.0.0.1`).
- **Kết nối Wi-Fi / Tailscale được mã hóa & xác thực:**
  - Giao tiếp giữa PC và điện thoại trên cổng `8586` sử dụng HTTPS/TLS kèm ghim chứng chỉ (certificate pinning) từ mã QR ghép nối và token ngẫu nhiên riêng biệt.
  - Khuyến nghị chỉ mở cổng trong mạng LAN tin cậy hoặc dùng mạng riêng ảo **Tailscale**.
- **Quyền truy cập minh bạch:**
  - Không thu thập telemetry hay dữ liệu người dùng về máy chủ bên thứ ba.
  - Các yêu cầu mạng bên ngoài chỉ phục vụ tính năng người dùng bật (thời tiết KTTV Quốc gia, kiểm tra cập nhật GitHub Releases, hoặc nguồn widget tự cấu hình).

## Báo cáo lỗ hổng bảo mật

Nếu bạn phát hiện lỗ hổng bảo mật trong **MonitorBox Lite**, vui lòng **không** công khai chi tiết khai thác trên Issue công cộng trước khi lỗ hổng được vá:

1. Mở báo cáo riêng tư tại **GitHub Security Advisories**:  
   `https://github.com/NgocNam2006/MonitorBox-Lite/security/advisories/new`
2. Mô tả rõ phiên bản bị ảnh hưởng, thành phần liên quan (`agent/` hoặc `android/`), các bước tái hiện và mức độ ảnh hưởng.

Chúng tôi sẽ xác nhận và xử lý bản vá trong thời gian sớm nhất.
