package server

const desktopAppHTML = `<!doctype html>
<html lang="vi">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<title>MonitorBox Lite</title>
<style>
  :root {
    color-scheme: dark;
    --bg: #090d14;
    --panel: #111827;
    --panel-2: #0d1422;
    --border: #1f2937;
    --cyan: #38bdf8;
    --green: #22c55e;
    --amber: #f59e0b;
    --red: #ef4444;
    --text: #f9fafb;
    --muted: #9ca3af;
  }
  * { box-sizing: border-box; }
  html, body { height: 100%; margin: 0; background: var(--bg); color: var(--text); font-family: "Segoe UI", system-ui, -apple-system, sans-serif; }
  .shell { display: grid; grid-template-columns: 230px 1fr; height: 100vh; overflow: hidden; }
  @media (max-width: 780px) { .shell { grid-template-columns: 1fr; } .sidebar { display: none; } }

  .sidebar {
    background: #0c121e;
    border-right: 1px solid var(--border);
    padding: 20px 14px;
    display: flex;
    flex-direction: column;
    gap: 6px;
  }
  .brand { padding: 4px 10px 16px; border-bottom: 1px solid var(--border); margin-bottom: 10px; }
  .brand-title { font-size: 18px; font-weight: 700; color: var(--cyan); letter-spacing: -0.01em; }
  .brand-sub { font-size: 11px; color: var(--muted); margin-top: 3px; }
  .nav-btn {
    border: 0; background: transparent; color: var(--muted); text-align: left;
    padding: 11px 12px; border-radius: 10px; font-size: 13.5px; font-weight: 600;
    cursor: pointer; display: flex; align-items: center; gap: 10px; transition: 0.15s;
  }
  .nav-btn:hover { background: #162033; color: var(--text); }
  .nav-btn.active { background: rgba(56, 189, 248, 0.16); color: var(--cyan); }
  .sidebar-footer { margin-top: auto; padding-top: 12px; border-top: 1px solid var(--border); display: flex; flex-direction: column; gap: 8px; }
  .pill { display: inline-flex; align-items: center; gap: 7px; font-size: 12px; padding: 6px 10px; border-radius: 999px; background: #131c2e; color: var(--muted); }
  .dot { width: 8px; height: 8px; border-radius: 50%; background: var(--green); }
  .dot.warn { background: var(--amber); }

  .main { overflow-y: auto; padding: 24px 28px 40px; }
  .tab { display: none; max-width: 920px; }
  .tab.active { display: block; }
  h1 { margin: 0 0 6px; font-size: 22px; font-weight: 700; }
  .lead { color: var(--muted); font-size: 13px; margin: 0 0 20px; }

  .grid-2 { display: grid; grid-template-columns: repeat(auto-fit, minmax(310px, 1fr)); gap: 16px; }
  .card { background: var(--panel); border: 1px solid var(--border); border-radius: 16px; padding: 18px 20px; margin-bottom: 16px; }
  .card-title { font-size: 13px; font-weight: 700; text-transform: uppercase; letter-spacing: 0.06em; color: var(--muted); margin: 0 0 14px; display: flex; justify-content: space-between; align-items: center; }

  .pair-flex { display: flex; flex-wrap: wrap; gap: 20px; align-items: center; }
  .qr-wrap { background: #fff; padding: 10px; border-radius: 14px; width: 200px; height: 200px; flex-shrink: 0; display: flex; align-items: center; justify-content: center; }
  .qr-wrap img { width: 100%; height: 100%; image-rendering: pixelated; }
  .pair-fields { flex: 1; min-width: 240px; }

  label { display: block; font-size: 11px; color: var(--muted); text-transform: uppercase; letter-spacing: 0.05em; margin: 10px 0 5px; }
  input, select, textarea {
    width: 100%; background: #050911; border: 1px solid #303a4b; color: var(--text);
    border-radius: 9px; padding: 9px 11px; font-size: 13px; outline: none;
  }
  input:focus, select:focus { border-color: var(--cyan); }
  input[type=color] { padding: 2px; height: 36px; cursor: pointer; }
  .row { display: flex; gap: 8px; align-items: center; }
  .row > input { flex: 1; }

  .btn { border: 0; border-radius: 9px; padding: 9px 14px; font-size: 13px; font-weight: 600; cursor: pointer; transition: 0.15s; white-space: nowrap; }
  .btn:hover { filter: brightness(1.08); }
  .btn-primary { background: var(--cyan); color: #030712; }
  .btn-secondary { background: #1e293b; color: var(--text); }
  .btn-danger { background: rgba(239, 68, 68, 0.18); color: #fca5a5; }
  .btn-sm { padding: 6px 10px; font-size: 12px; }

  .metric { margin-bottom: 12px; }
  .metric-head { display: flex; justify-content: space-between; font-size: 12.5px; margin-bottom: 5px; }
  .bar { height: 7px; background: #1e293b; border-radius: 4px; overflow: hidden; }
  .bar > div { height: 100%; background: var(--cyan); border-radius: 4px; transition: width 0.35s; }

  .deck-item {
    display: grid; grid-template-columns: 1.15fr 0.9fr 1.5fr 54px auto; gap: 8px; align-items: center;
    background: var(--panel-2); border: 1px solid var(--border); border-radius: 12px; padding: 10px; margin-bottom: 8px;
  }
  .deck-btns { display: flex; gap: 5px; }
  .toast {
    position: fixed; bottom: 20px; right: 24px; background: #0f172a; border: 1px solid var(--cyan);
    color: var(--text); padding: 10px 16px; border-radius: 10px; font-size: 13px; display: none; z-index: 99;
  }
  pre { background: #050911; border: 1px solid var(--border); border-radius: 10px; padding: 12px; font-size: 12px; overflow-x: auto; color: #cbd5e1; }
  .switch-row { display: flex; justify-content: space-between; align-items: center; padding: 10px 0; border-bottom: 1px solid var(--border); }
</style>
</head>
<body>
<div class="shell">
  <aside class="sidebar">
    <div class="brand">
      <div class="brand-title">MonitorBox Lite</div>
      <div class="brand-sub" id="verText">Windows Desktop Agent</div>
    </div>
    <button class="nav-btn active" onclick="openTab('overview', this)">📡 Tổng quan & Kết nối</button>
    <button class="nav-btn" onclick="openTab('deck', this)">🎛️ Control Deck</button>
    <button class="nav-btn" onclick="openTab('webhook', this)">🔔 Webhook & Thông báo</button>
    <button class="nav-btn" onclick="openTab('settings', this)">⚙️ Cài đặt hệ thống</button>

    <div class="sidebar-footer">
      <div class="pill"><span class="dot" id="clientDot"></span><span id="clientCount">0 thiết bị kết nối</span></div>
      <button class="btn btn-danger btn-sm" onclick="quitAgent()">Thoát MonitorBox Lite</button>
    </div>
  </aside>

  <main class="main">
    <!-- TAB 1: OVERVIEW & PAIRING -->
    <section id="tab-overview" class="tab active">
      <h1>Tổng quan & Ghép nối Tailscale</h1>
      <p class="lead">Mở app <b>MonitorBox Lite</b> trên Android → Cài đặt → <b>Quét mã QR ghép nối nhanh</b>.</p>

      <div class="card">
        <div class="card-title">
          <span>Ghép nối nhanh qua Tailscale</span>
          <button class="btn btn-secondary btn-sm" onclick="refreshStatus(true)">Làm mới IP Tailscale</button>
        </div>
        <div class="pair-flex">
          <div class="qr-wrap"><img id="qrImg" alt="QR Pairing"></div>
          <div class="pair-fields">
            <label>Tailscale URL (có thể sửa tay nếu dùng MagicDNS)</label>
            <div class="row">
              <input id="tsUrlInput" placeholder="http://100.x.y.z:5353" oninput="updateQR()">
              <button class="btn btn-secondary btn-sm" onclick="copyField('tsUrlInput')">Copy</button>
            </div>

            <label>API Token</label>
            <div class="row">
              <input id="tokenInput" readonly>
              <button class="btn btn-secondary btn-sm" onclick="copyField('tokenInput')">Copy</button>
              <button class="btn btn-danger btn-sm" onclick="rotateToken()">Đổi Token</button>
            </div>
            <div id="tsHint" style="font-size:12px;color:var(--amber);margin-top:8px;"></div>
          </div>
        </div>
      </div>

      <div class="card">
        <div class="card-title">
          <span>Giám sát PC trực tiếp</span>
          <span id="netText" style="color:var(--cyan);font-size:12px;">↓ 0.0 · ↑ 0.0 Mbps</span>
        </div>
        <div class="grid-2">
          <div>
            <div class="metric">
              <div class="metric-head"><span>CPU</span><b id="cpuVal">0%</b></div>
              <div class="bar"><div id="cpuBar" style="width:0%"></div></div>
            </div>
            <div class="metric">
              <div class="metric-head"><span>RAM</span><b id="ramVal">0 / 0 GB</b></div>
              <div class="bar"><div id="ramBar" style="width:0%"></div></div>
            </div>
          </div>
          <div>
            <div class="metric">
              <div class="metric-head"><span id="gpuLabel">GPU</span><b id="gpuVal">0%</b></div>
              <div class="bar"><div id="gpuBar" style="width:0%"></div></div>
            </div>
            <div class="metric">
              <div class="metric-head"><span>Ổ cứng (C:)</span><b id="diskVal">0%</b></div>
              <div class="bar"><div id="diskBar" style="width:0%"></div></div>
            </div>
          </div>
        </div>
      </div>
    </section>

    <!-- TAB 2: CONTROL DECK -->
    <section id="tab-deck" class="tab">
      <h1>Tùy biến Control Deck</h1>
      <p class="lead">Thêm, sửa, đổi màu hoặc chạy thử nút ngay trên PC. Mọi thay đổi được đồng bộ trực tiếp xuống điện thoại.</p>

      <div class="card">
        <div class="card-title">
          <span>Danh sách nút điều khiển</span>
          <button class="btn btn-secondary btn-sm" onclick="addDeckRow()">+ Thêm nút mới</button>
        </div>
        <div id="deckList"></div>
        <div class="row" style="margin-top:14px;">
          <button class="btn btn-primary" onclick="saveDeck()">Lưu & Đồng bộ xuống điện thoại</button>
        </div>
        <div style="font-size:12px;color:var(--muted);margin-top:10px;line-height:1.5;">
          <b>Mở App:</b> <code>taskmgr.exe</code>, <code>wt.exe</code>, <code>notepad.exe</code> ·
          <b>Mở URL:</b> <code>https://youtube.com</code> ·
          <b>Phím Media:</b> <code>play_pause</code>, <code>next</code>, <code>prev</code>, <code>mute</code>, <code>vol_up</code>, <code>vol_down</code> ·
          <b>Khóa PC:</b> không cần nhập lệnh.
        </div>
      </div>
    </section>

    <!-- TAB 3: WEBHOOK & NOTIFY -->
    <section id="tab-webhook" class="tab">
      <h1>Webhook & Thông báo</h1>
      <p class="lead">Gửi thử thông báo nổi hoặc dữ liệu trạng thái trực tiếp xuống màn hình điện thoại Android.</p>

      <div class="grid-2">
        <div class="card">
          <div class="card-title"><span>Gửi thử thông báo nổi</span></div>
          <label>Tiêu đề</label>
          <input id="ntTitle" value="Xin chào từ Windows PC">
          <label>Nội dung</label>
          <input id="ntMsg" value="MonitorBox Lite đã kết nối thành công qua Tailscale!">
          <label>Mức độ</label>
          <select id="ntLevel">
            <option value="info">Info (Xanh dương)</option>
            <option value="warn">Warning (Vàng)</option>
            <option value="error">Error (Đỏ)</option>
          </select>
          <div style="margin-top:14px;">
            <button class="btn btn-primary" onclick="sendTestNotify()">Gửi thông báo ngay</button>
          </div>
        </div>

        <div class="card">
          <div class="card-title"><span>Đẩy thử Push Value</span></div>
          <label>Key</label>
          <input id="psKey" value="status">
          <label>Nhãn hiển thị</label>
          <input id="psLabel" value="Trạng thái PC">
          <label>Giá trị</label>
          <input id="psVal" value="Sẵn sàng">
          <div style="margin-top:14px;">
            <button class="btn btn-primary" onclick="sendTestPush()">Đẩy giá trị ngay</button>
          </div>
        </div>
      </div>

      <div class="card">
        <div class="card-title"><span>Lệnh mẫu PowerShell</span></div>
        <pre id="psSnippet"></pre>
      </div>
    </section>

    <!-- TAB 4: SETTINGS -->
    <section id="tab-settings" class="tab">
      <h1>Cài đặt hệ thống</h1>
      <p class="lead">Tùy chỉnh cổng lắng nghe, tần suất cập nhật và tự động khởi động cùng Windows.</p>

      <div class="card">
        <div class="switch-row">
          <div>
            <b>Khởi động cùng Windows (chạy ngầm ở khay hệ thống)</b>
            <div style="font-size:12px;color:var(--muted);">Tự chạy MonitorBox Lite mỗi khi đăng nhập Windows mà không bật cửa sổ CMD.</div>
          </div>
          <input type="checkbox" id="autoStartToggle" style="width:20px;height:20px;cursor:pointer;" onchange="toggleAutoStart()">
        </div>

        <label>Địa chỉ & Cổng lắng nghe (mặc định :5353, cần mở lại app nếu đổi cổng)</label>
        <input id="cfgListen" value=":5353">

        <label>Tần suất cập nhật thông số PC (ms, 500 - 10000)</label>
        <input id="cfgPoll" type="number" min="500" max="10000" value="1500">

        <div class="row" style="margin-top:14px;">
          <button class="btn btn-primary" onclick="saveSettings()">Lưu cài đặt</button>
        </div>
      </div>

      <div class="card">
        <div class="card-title"><span>Mở cổng Windows Firewall (nếu điện thoại không vào được)</span></div>
        <pre>New-NetFirewallRule -DisplayName "MonitorBox Lite" -Direction Inbound -Protocol TCP -LocalPort 5353 -Action Allow</pre>
      </div>
    </section>
  </main>
</div>

<div id="toast" class="toast"></div>

<script>
let state = { url: '', token: '', deck: [] };
let qrTimer = null;

function toast(msg) {
  const el = document.getElementById('toast');
  el.textContent = msg;
  el.style.display = 'block';
  clearTimeout(window._t);
  window._t = setTimeout(() => { el.style.display = 'none'; }, 3200);
}

function openTab(name, btn) {
  document.querySelectorAll('.tab').forEach(t => t.classList.remove('active'));
  document.querySelectorAll('.nav-btn').forEach(b => b.classList.remove('active'));
  document.getElementById('tab-' + name).classList.add('active');
  if (btn) btn.classList.add('active');
}

function copyField(id) {
  const el = document.getElementById(id);
  navigator.clipboard.writeText(el.value).then(() => toast('Đã sao chép!'));
}

function updateQR() {
  clearTimeout(qrTimer);
  qrTimer = setTimeout(() => {
    const u = document.getElementById('tsUrlInput').value.trim();
    document.getElementById('qrImg').src = '/api/local/qr?url=' + encodeURIComponent(u) + '&_t=' + Date.now();
  }, 150);
}

async function refreshStatus(forceUrl) {
  try {
    const res = await fetch('/api/local/status');
    const d = await res.json();
    document.getElementById('verText').textContent = d.hostname + ' · ' + d.version;
    document.getElementById('clientCount').textContent = d.clients + ' thiết bị kết nối';
    document.getElementById('clientDot').className = d.clients > 0 ? 'dot' : 'dot warn';

    if (forceUrl || !state.url) {
      state.url = d.tailscaleUrl;
      document.getElementById('tsUrlInput').value = d.tailscaleUrl;
      updateQR();
    }
    if (d.token !== state.token) {
      state.token = d.token;
      document.getElementById('tokenInput').value = d.token;
      updateQR();
      updateSnippet(d.port, d.token);
    }
    document.getElementById('tsHint').textContent = d.tailscaleDetected
      ? ''
      : 'Chưa phát hiện IP Tailscale (100.x.y.z). Hãy bật Tailscale trên PC rồi bấm "Làm mới IP Tailscale" hoặc nhập IP thủ công.';

    const m = d.metrics || {};
    setBar('cpu', m.cpuPercent || 0, (m.cpuPercent || 0).toFixed(0) + '%');
    setBar('ram', m.ramPercent || 0, (m.ramUsedGb || 0).toFixed(1) + ' / ' + (m.ramTotalGb || 0).toFixed(1) + ' GB');
    document.getElementById('gpuLabel').textContent = m.gpuName ? 'GPU (' + m.gpuName.slice(0, 22) + ')' : 'GPU';
    const gpuTxt = (m.gpuTempC > 0) ? (m.gpuPercent || 0).toFixed(0) + '% · ' + m.gpuTempC.toFixed(0) + '°C' : (m.gpuPercent || 0).toFixed(0) + '%';
    setBar('gpu', m.gpuPercent || 0, gpuTxt);
    setBar('disk', m.diskUsedPercent || 0, (m.diskUsedPercent || 0).toFixed(0) + '% · trống ' + (m.diskFreeGb || 0).toFixed(0) + ' GB');
    document.getElementById('netText').textContent = '↓ ' + (m.netDownMbps || 0).toFixed(1) + ' · ↑ ' + (m.netUpMbps || 0).toFixed(1) + ' Mbps';
  } catch (e) {}
}

function setBar(prefix, pct, text) {
  document.getElementById(prefix + 'Val').textContent = text;
  document.getElementById(prefix + 'Bar').style.width = Math.max(0, Math.min(100, pct)) + '%';
}

function updateSnippet(port, token) {
  const bt = String.fromCharCode(96);
  document.getElementById('psSnippet').textContent =
    'Invoke-RestMethod -Method Post -Uri "http://127.0.0.1:' + port + '/api/notify" ' + bt + '\n' +
    '  -Headers @{ Authorization = "Bearer ' + token + '" } ' + bt + '\n' +
    '  -ContentType "application/json" ' + bt + '\n' +
    '  -Body \'{"title":"Build xong","message":"Thanh cong!","level":"info","durationSec":8}\'';
}

async function rotateToken() {
  if (!confirm('Tạo Token mới? Các điện thoại cũ sẽ cần quét lại mã QR.')) return;
  const res = await fetch('/api/local/token/rotate', { method: 'POST' });
  if (res.ok) {
    toast('Đã tạo API Token mới!');
    refreshStatus(false);
  }
}

async function loadDeck() {
  const res = await fetch('/api/local/deck');
  const d = await res.json();
  state.deck = d.actions || [];
  renderDeck();
}

function esc(s) {
  return String(s || '').replace(/&/g,'&amp;').replace(/"/g,'&quot;').replace(/</g,'&lt;').replace(/>/g,'&gt;');
}
function opt(v, label, cur) {
  return '<option value="' + v + '"' + (v === cur ? ' selected' : '') + '>' + label + '</option>';
}

function renderDeck() {
  const root = document.getElementById('deckList');
  root.innerHTML = '';
  state.deck.forEach((a, i) => {
    const el = document.createElement('div');
    el.className = 'deck-item';
    el.innerHTML =
      '<input placeholder="Tên nút" value="' + esc(a.label) + '" oninput="state.deck[' + i + '].label=this.value">' +
      '<select onchange="state.deck[' + i + '].type=this.value">' +
        opt('app', 'Mở App', a.type) +
        opt('url', 'Mở URL', a.type) +
        opt('media_key', 'Phím Media', a.type) +
        opt('lock', 'Khóa PC', a.type) +
      '</select>' +
      '<input placeholder="Lệnh / URL / media_key" value="' + esc(a.target) + '" oninput="state.deck[' + i + '].target=this.value">' +
      '<input type="color" value="' + esc(a.color || '#38bdf8') + '" oninput="state.deck[' + i + '].color=this.value">' +
      '<div class="deck-btns">' +
        '<button class="btn btn-secondary btn-sm" title="Chạy thử" onclick="testDeck(\'' + esc(a.id) + '\')">▶</button>' +
        '<button class="btn btn-danger btn-sm" title="Xóa" onclick="removeDeck(' + i + ')">✕</button>' +
      '</div>';
    root.appendChild(el);
  });
}

function addDeckRow() {
  state.deck.push({ id: 'btn-' + Date.now(), label: 'Nút mới', icon: 'bolt', color: '#38bdf8', type: 'app', target: '' });
  renderDeck();
}
function removeDeck(i) { state.deck.splice(i, 1); renderDeck(); }

async function saveDeck() {
  const res = await fetch('/api/local/deck', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ actions: state.deck })
  });
  if (res.ok) {
    const d = await res.json();
    state.deck = d.actions || [];
    renderDeck();
    toast('Đã lưu & đồng bộ Control Deck xuống điện thoại!');
  } else {
    toast('Lỗi khi lưu Control Deck.');
  }
}

async function testDeck(id) {
  await saveDeck();
  const res = await fetch('/api/local/deck/test/' + encodeURIComponent(id), { method: 'POST' });
  toast(res.ok ? 'Đã thực thi thử nút trên PC!' : 'Không thể chạy nút này.');
}

async function sendTestNotify() {
  const res = await fetch('/api/local/test-notify', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({
      title: document.getElementById('ntTitle').value,
      message: document.getElementById('ntMsg').value,
      level: document.getElementById('ntLevel').value,
      durationSec: 8
    })
  });
  toast(res.ok ? 'Đã gửi thông báo xuống điện thoại!' : 'Gửi thất bại.');
}

async function sendTestPush() {
  const res = await fetch('/api/local/test-push', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({
      key: document.getElementById('psKey').value,
      label: document.getElementById('psLabel').value,
      value: document.getElementById('psVal').value,
      color: '#22c55e'
    })
  });
  toast(res.ok ? 'Đã đẩy Push Value xuống điện thoại!' : 'Đẩy thất bại.');
}

async function loadSettings() {
  const res = await fetch('/api/local/settings');
  const d = await res.json();
  document.getElementById('cfgListen').value = d.listen || ':5353';
  document.getElementById('cfgPoll').value = d.pollIntervalMs || 1500;
  document.getElementById('autoStartToggle').checked = !!d.autoStart;
}

async function saveSettings() {
  const res = await fetch('/api/local/settings', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({
      listen: document.getElementById('cfgListen').value.trim(),
      pollIntervalMs: Number(document.getElementById('cfgPoll').value) || 1500
    })
  });
  toast(res.ok ? 'Đã lưu cài đặt vào config.json!' : 'Lưu thất bại.');
}

async function toggleAutoStart() {
  const enabled = document.getElementById('autoStartToggle').checked;
  const res = await fetch('/api/local/autostart', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ enabled })
  });
  toast(res.ok ? (enabled ? 'Đã bật khởi động cùng Windows' : 'Đã tắt khởi động cùng Windows') : 'Không thể cập nhật Registry.');
}

async function quitAgent() {
  if (!confirm('Thoát hoàn toàn MonitorBox Lite trên máy tính?')) return;
  await fetch('/api/local/quit', { method: 'POST' });
  toast('Đang thoát MonitorBox Lite...');
  setTimeout(() => window.close(), 400);
}

refreshStatus(true);
loadDeck();
loadSettings();
setInterval(() => refreshStatus(false), 2000);
</script>
</body>
</html>`
