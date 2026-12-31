# MonitorBox Lite — Giao thức API & WebSocket

Mặc định Windows Agent lắng nghe trên `:5353` (có thể đổi trong `config.json` hoặc cờ `--listen`).
Tất cả các endpoint dưới đây (ngoại trừ `/api/health` và trang ghép nối nội bộ `/pair`) yêu cầu xác thực bằng header:

```http
Authorization: Bearer <api_token>
```

*(Với WebSocket `/api/ws`, chấp nhận cả header `Authorization: Bearer <token>` hoặc query `?token=<token>`).*

## REST Endpoints

| Method | Path | Mô tả |
|---|---|---|
| `GET` | `/api/health` | Kiểm tra agent hoạt động (`{ "ok": true, "app": "MonitorBox Lite", "hostname": "...", "version": "..." }`) |
| `GET` | `/pair` | Trang cục bộ (`127.0.0.1`) hiển thị Tailscale URL, Token và cấu hình nhanh |
| `GET` | `/api/config/public` | Trả về danh sách nút Control Deck (chỉ `id`, `label`, `icon`, `color` — không lộ lệnh) và `hostname` |
| `GET` | `/api/ws` | Kênh WebSocket đẩy dữ liệu thời gian thực |
| `POST` | `/api/media/command` | Điều khiển media/volume Windows: `{ "action": "play_pause" \| "next" \| "prev" \| "mute" \| "volume", "value": 0..100 }` |
| `POST` | `/api/deck/trigger/{id}` | Thực thi action Control Deck theo ID đã khai báo trong `config.json` |
| `POST` | `/api/notify` | Gửi thông báo nổi xuống Android: `{ "title": "...", "message": "...", "level": "info" \| "warn" \| "error", "durationSec": 8 }` |
| `POST` | `/api/push/{key}` | Đẩy giá trị key-value lên Dashboard: `{ "label": "Build", "value": "OK", "color": "#22c55e" }` |

## WebSocket Envelope (`/api/ws`)

Mọi thông điệp đẩy từ Windows Agent xuống Android đều có dạng:

```json
{
  "type": "metrics | pc_media | deck_config | notify | push | snapshot",
  "ts": 1735300000000,
  "data": { ... }
}
```

### 1. `metrics` (mỗi 1.5s khi có client kết nối)
```json
{
  "cpuPercent": 24.5,
  "ramUsedGb": 11.2,
  "ramTotalGb": 32.0,
  "ramPercent": 35.0,
  "gpuPercent": 12.0,
  "gpuTempC": 46.0,
  "gpuName": "NVIDIA RTX 4060",
  "diskUsedPercent": 61.2,
  "diskFreeGb": 182.4,
  "netDownMbps": 14.8,
  "netUpMbps": 1.2
}
```

### 2. `pc_media`
```json
{
  "title": "Lofi Beats",
  "artist": "ChilledCow",
  "appName": "Spotify.exe",
  "isPlaying": true,
  "volume": 65,
  "muted": false
}
```

### 3. `notify`
```json
{
  "id": "n-1735300000",
  "title": "Build xong",
  "message": "MonitorBox Lite đã build thành công",
  "level": "info",
  "durationSec": 8
}
```

### 4. `push`
```json
{
  "key": "ci",
  "label": "GitHub CI",
  "value": "PASS",
  "color": "#22c55e",
  "updatedAt": 1735300000000
}
```
