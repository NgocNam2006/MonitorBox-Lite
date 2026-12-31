# MonitorBox Lite — Windows Agent (Go)

Agent gọn nhẹ viết bằng Go, đóng gói thành 1 file `.exe` duy nhất (không cần cài runtime).

## Chạy nhanh trên Windows

1. Tải `monitorbox-agent-windows-amd64.exe` từ GitHub Actions / Releases.
2. Chạy file `.exe` (hoặc chạy từ Terminal: `.\monitorbox-agent-windows-amd64.exe`).
3. Lần đầu chạy, Agent tự tạo `config.json` kèm `api_token` ngẫu nhiên và tự dò địa chỉ **Tailscale IP (`100.x.y.z`)** của máy.
4. Mở `http://127.0.0.1:5353/pair` trên trình duyệt PC để xem nhanh URL Tailscale và Token để nhập vào app Android.

## Tùy chọn dòng lệnh

```powershell
.\monitorbox-agent-windows-amd64.exe --config config.json --listen :5353
```

## Thử gửi Webhook từ PowerShell

```powershell
# Gửi thông báo nổi xuống điện thoại
Invoke-RestMethod -Method Post -Uri "http://127.0.0.1:5353/api/notify" `
  -Headers @{ Authorization = "Bearer <YOUR_TOKEN>" } `
  -ContentType "application/json" `
  -Body '{"title":"Build xong","message":"MonitorBox Lite sẵn sàng!","level":"info","durationSec":8}'

# Đẩy giá trị trạng thái lên Dashboard
Invoke-RestMethod -Method Post -Uri "http://127.0.0.1:5353/api/push/ci" `
  -Headers @{ Authorization = "Bearer <YOUR_TOKEN>" } `
  -ContentType "application/json" `
  -Body '{"label":"GitHub CI","value":"PASS","color":"#22c55e"}'
```
