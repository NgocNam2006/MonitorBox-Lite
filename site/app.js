// Interactive landing page logic for MonitorBox Lite
const REPO = 'NgocNam2006/MonitorBox-Lite';

const SHOWCASE_WIDGETS = [
  // Hardware
  { cat: 'hardware', icon: '📈', name: 'CPU & GPU Chi tiết', desc: 'Tải %, nhiệt độ °C, tên chip & xung nhịp GHz' },
  { cat: 'hardware', icon: '🧠', name: 'Bộ nhớ RAM & VRAM', desc: 'Thanh hợp nhất RAM hệ thống và VRAM card đồ họa' },
  { cat: 'hardware', icon: '🔋', name: 'Pin đa thiết bị', desc: 'Pin Laptop, Tai nghe, Chuột, Bàn phím & Tay cầm' },
  { cat: 'hardware', icon: '🔋', name: 'Chăm sóc pin (Charge Care)', desc: 'Cảnh báo vùng pin tối ưu 20% – 80%' },
  { cat: 'hardware', icon: '🎮', name: 'Gaming HUD & Nhiệt độ', desc: 'Theo dõi tải CPU/GPU & cảnh báo quá nhiệt' },
  { cat: 'hardware', icon: '📡', name: 'Mạng LAN, Tailscale & Ping', desc: 'IP nội bộ, Tailscale, tốc độ tải & độ trễ' },
  { cat: 'hardware', icon: '🐳', name: 'Docker & TrueNAS / NAS', desc: 'Giám sát container và dung lượng lưu trữ NAS' },
  { cat: 'hardware', icon: '🖨️', name: 'Máy in 3D (Bambu/Klipper)', desc: 'Tiến độ in 3D Bambu Lab, Klipper & OctoPrint' },

  // Time & Weather
  { cat: 'time', icon: '🕒', name: 'Đồng hồ & Thời tiết', desc: 'Căn giữa, đổi màu Giờ/Phút, pin Laptop/ĐT' },
  { cat: 'time', icon: '🗣️', name: 'Đồng hồ chữ Tiếng Việt', desc: 'Hiển thị giờ hiện tại bằng chữ tự nhiên' },
  { cat: 'time', icon: '🏝️', name: 'Biển đảo Việt Nam (KTTV)', desc: 'Thời tiết Hoàng Sa (Đà Nẵng) & Trường Sa' },
  { cat: 'time', icon: '🗓️', name: 'Dự báo 5 ngày & Âm lịch', desc: 'Nhiệt độ 5 ngày tới kèm ngày Âm lịch & Can Chi' },
  { cat: 'time', icon: '🌧️', name: 'Radar mưa & Tia UV', desc: 'Xác suất mưa, độ ẩm & chỉ số tia UV theo giờ' },
  { cat: 'time', icon: '🌙', name: 'Mặt trời & Pha Mặt Trăng', desc: 'Giờ mọc/lặn, độ dài ngày và pha trăng' },
  { cat: 'time', icon: '📅', name: 'Lịch trình & Sự kiện', desc: 'Lịch tháng, lịch tuần, báo thức & lịch hẹn' },

  // Media & Entertainment
  { cat: 'media', icon: '🎵', name: 'Trình phát nhạc hợp nhất', desc: 'PC SMTC + Android, màu theo ảnh bìa, tua ±10s/±30s' },
  { cat: 'media', icon: '📶', name: 'Phổ âm thanh 60 cột', desc: 'Nhảy theo âm lượng WASAPI RGB/tùy chọn' },
  { cat: 'media', icon: '🎤', name: 'Lời bài hát (Lyrics)', desc: 'Hiển thị tên bài và lời bài hát đồng bộ' },
  { cat: 'media', icon: '🖼️', name: 'Ảnh / GIF & Slideshow', desc: 'Phát GIF động mượt & tự chuyển album ảnh' },
  { cat: 'media', icon: '🎥', name: 'OBS Studio & Đèn ON AIR', desc: 'Ghi hình, Stream, tắt Mic và đèn báo họp' },
  { cat: 'media', icon: '🎧', name: 'Discord, Steam & Jellyfin', desc: 'Tắt Mic/Loa Discord, trạng thái game & phim' },

  // AI & Productivity
  { cat: 'ai', icon: '🤖', name: 'Hạn mức AI (Quotas / Codex)', desc: 'Theo dõi % hạn mức Claude, Codex, Gemini' },
  { cat: 'ai', icon: '🐾', name: 'Thú cưng ảo (Desk Pet)', desc: 'Mèo ảo tương tác theo tải CPU, chạm vuốt ve' },
  { cat: 'ai', icon: '🍅', name: 'Pomodoro & Lịch sử tập trung', desc: 'Đếm ngược tập trung & biểu đồ cột 7 ngày' },
  { cat: 'ai', icon: '📋', name: 'Clipboard PC ↔ ĐT', desc: 'Đồng bộ nội dung copy 2 chiều tức thì' },
  { cat: 'ai', icon: '🐙', name: 'GitHub, Gitea & Trello', desc: 'Theo dõi PR/Issues, Stars & bảng việc' },
  { cat: 'ai', icon: '💹', name: 'Vàng · USD · Crypto · Cổ phiếu', desc: 'Giá BTC, ETH, tỷ giá USD/VND & giá Vàng' },

  // Control Deck & IoT
  { cat: 'deck', icon: '🎚️', name: 'Âm lượng từng App', desc: 'Kéo âm lượng riêng từng ứng dụng Windows' },
  { cat: 'deck', icon: '⌨️', name: 'Bàn phím Macro & Numpad', desc: 'Gửi tổ hợp phím & bàn phím số 0–9 sang PC' },
  { cat: 'deck', icon: '🖱️', name: 'Bàn di chuột (Trackpad)', desc: 'Vùng cảm ứng điều khiển PC trực tiếp' },
  { cat: 'deck', icon: '⏻', name: 'Nguồn & Khóa nhanh PC', desc: 'Khóa máy, tắt màn hình, ngủ máy (chạm 2 lần)' },
  { cat: 'deck', icon: '🏠', name: 'Home Assistant & Đèn thông minh', desc: 'Điều khiển đèn phòng, công tắc & cảm biến MQTT' },
  { cat: 'deck', icon: '🎙️', name: 'Nhập liệu giọng nói', desc: 'Mở nhanh Windows Voice Typing (Win+H)' }
];

function renderWidgets(cat) {
  const host = document.getElementById('widgetShowcase');
  if (!host) return;
  const list = cat === 'all' ? SHOWCASE_WIDGETS : SHOWCASE_WIDGETS.filter(w => w.cat === cat);
  host.innerHTML = list.map(w => `
    <div class="w-chip">
      <div class="w-chip-ico">${w.icon}</div>
      <div>
        <h4>${w.name}</h4>
        <p>${w.desc}</p>
      </div>
    </div>
  `).join('');
}

// Category filters
document.querySelectorAll('.filter-pill').forEach(btn => {
  btn.addEventListener('click', () => {
    document.querySelectorAll('.filter-pill').forEach(b => b.classList.remove('active'));
    btn.classList.add('active');
    renderWidgets(btn.dataset.cat);
  });
});
renderWidgets('all');

// Interactive phone preview tabs
document.querySelectorAll('.preview-tab').forEach(tab => {
  tab.addEventListener('click', () => {
    document.querySelectorAll('.preview-tab').forEach(t => t.classList.remove('active'));
    document.querySelectorAll('.screen-mode').forEach(s => s.classList.remove('active'));
    tab.classList.add('active');
    const target = document.querySelector(`.screen-mode[data-screen="${tab.dataset.mode}"]`);
    if (target) target.classList.add('active');
  });
});

// Interactive Desk Pet & ON AIR inside mockup
let petClicks = 0;
const petCard = document.getElementById('petCard');
if (petCard) {
  petCard.addEventListener('click', () => {
    petClicks++;
    const face = document.getElementById('petFace');
    const mood = document.getElementById('petMood');
    const states = [
      ['(=^･ω･^=) ♥', 'Mèo rất vui khi được vuốt ve!'],
      ['(=^･ｪ･^=) ✨', 'Năng lượng đầy tràn · Sẵn sàng code!'],
      ['(=^･ｪ･^=)', 'PC mát mẻ · Chạm để vuốt ve']
    ];
    const [f, m] = states[petClicks % states.length];
    if (face) face.textContent = f;
    if (mood) mood.textContent = m;
  });
}

let onAir = true;
const onAirCard = document.getElementById('onAirCard');
if (onAirCard) {
  onAirCard.addEventListener('click', () => {
    onAir = !onAir;
    const txt = document.getElementById('onAirText');
    if (txt) {
      txt.textContent = onAir ? '● ON AIR' : '○ TẮT';
      txt.style.color = onAir ? '#f87171' : '#94a3b8';
    }
  });
}

// Live clock + animated spectrum bars + simulated telemetry in hero phone
const spec = document.getElementById('spectrumBg');
if (spec) {
  const colors = ['#2dd4bf','#38bdf8','#818cf8','#a78bfa','#f472b6','#fb7185','#f59e0b','#a3e635'];
  for (let i = 0; i < 32; i++) {
    const bar = document.createElement('span');
    bar.style.height = (20 + Math.random() * 70) + '%';
    bar.style.background = colors[i % colors.length];
    spec.appendChild(bar);
  }
  setInterval(() => {
    Array.from(spec.children).forEach(bar => {
      bar.style.height = (14 + Math.random() * 84) + '%';
    });
  }, 240);
}

function updateLiveClock() {
  const now = new Date();
  const hh = String(now.getHours()).padStart(2, '0');
  const mm = String(now.getMinutes()).padStart(2, '0');
  const ss = String(now.getSeconds()).padStart(2, '0');
  const days = ['Chủ Nhật', 'Thứ Hai', 'Thứ Ba', 'Thứ Tư', 'Thứ Năm', 'Thứ Sáu', 'Thứ Bảy'];
  const el = document.getElementById('mockClock');
  const dateEl = document.getElementById('mockDate');
  const wcEl = document.getElementById('wordClockText');
  if (el) el.innerHTML = `${hh}:${mm}<span>${ss}</span>`;
  if (dateEl) dateEl.textContent = `${days[now.getDay()]}, ${now.getDate()} tháng ${now.getMonth() + 1}`;
  if (wcEl) {
    const h12 = now.getHours() % 12 || 12;
    const m = now.getMinutes();
    wcEl.textContent = m === 0 ? `${h12} giờ đúng` : (m === 30 ? `${h12} giờ rưỡi` : `${h12} giờ ${m} phút`);
  }
}
updateLiveClock();
setInterval(updateLiveClock, 1000);

setInterval(() => {
  const cpu = 18 + Math.floor(Math.random() * 19);
  const gpu = 22 + Math.floor(Math.random() * 24);
  const cpuEl = document.getElementById('mockCpu');
  const gpuEl = document.getElementById('mockGpu');
  if (cpuEl) cpuEl.textContent = cpu + '%';
  if (gpuEl) gpuEl.textContent = gpu + '%';
}, 2200);

// Fetch latest GitHub Release automatically (cached 5 min in sessionStorage) so website never needs manual version edits
function applyReleaseData(rel) {
  if (!rel || !rel.tag_name) return;
  const tag = rel.tag_name;
  const pill = document.getElementById('latestVersionPill');
  if (pill) pill.textContent = `✨ Phiên bản mới nhất: ${tag}`;
  const relLink = document.getElementById('releaseNotesLink');
  if (relLink && rel.html_url) relLink.href = rel.html_url;

  const assets = rel.assets || [];
  const winInstaller = assets.find(a => /setup.*\.exe$/i.test(a.name))
    || assets.find(a => /windows.*\.zip$/i.test(a.name))
    || assets.find(a => /\.exe$/i.test(a.name));
  const apk = assets.find(a => /\.apk$/i.test(a.name));
  if (winInstaller) {
    const btn = document.getElementById('dlWinBtn');
    const meta = document.getElementById('dlWinMeta');
    if (btn) btn.href = winInstaller.browser_download_url;
    if (meta) meta.textContent = `${tag} · ${(winInstaller.size / 1024 / 1024).toFixed(1)} MB · Trình cài đặt Windows`;
  }
  if (apk) {
    const btn = document.getElementById('dlApkBtn');
    const meta = document.getElementById('dlApkMeta');
    if (btn) btn.href = apk.browser_download_url;
    if (meta) meta.textContent = `${tag} · ${(apk.size / 1024 / 1024).toFixed(1)} MB · Android APK`;
  }
}

(function loadLatestRelease() {
  const cacheKey = 'mbx_latest_release_v1';
  try {
    const cached = JSON.parse(sessionStorage.getItem(cacheKey) || 'null');
    if (cached && Date.now() - cached.at < 300000 && cached.data) {
      applyReleaseData(cached.data);
      return;
    }
  } catch (_) {}

  fetch(`https://api.github.com/repos/${REPO}/releases/latest`)
    .then(r => r.ok ? r.json() : null)
    .then(rel => {
      if (!rel || !rel.tag_name) return;
      try { sessionStorage.setItem(cacheKey, JSON.stringify({ at: Date.now(), data: rel })); } catch (_) {}
      applyReleaseData(rel);
    })
    .catch(() => {
      const pill = document.getElementById('latestVersionPill');
      if (pill) pill.textContent = '✨ Phiên bản mới nhất trên GitHub Releases';
    });
})();
