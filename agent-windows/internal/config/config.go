package config

import (
	"crypto/rand"
	"encoding/hex"
	"encoding/json"
	"errors"
	"os"
	"path/filepath"
	"strings"
)

type WidgetItem struct {
	ID      string         `json:"id"`
	Type    string         `json:"type"` // clock | media | stat | weather | shortcuts | button | topprocs | notifications | push
	X       int            `json:"x"`    // 0..11
	Y       int            `json:"y"`    // 0..5
	W       int            `json:"w"`    // 1..12
	H       int            `json:"h"`    // 1..6
	Options map[string]any `json:"options,omitempty"`
}

type PageConfig struct {
	ID      string       `json:"id"`
	Name    string       `json:"name"`
	Enabled bool         `json:"enabled"`
	IsHome  bool         `json:"isHome"`
	Widgets []WidgetItem `json:"widgets"`
}

type DeckAction struct {
	ID         string `json:"id"`
	Label      string `json:"label"`
	Icon       string `json:"icon"`
	IconStyle  string `json:"iconStyle,omitempty"` // plain | tile
	Color      string `json:"color"`
	Type       string `json:"type"`                 // app | url | media_key | lock
	Target     string `json:"target"`               // private on PC
	Args       string `json:"args,omitempty"`       // private on PC
	WorkingDir string `json:"workingDir,omitempty"` // private on PC
}

type PublicDeckAction struct {
	ID        string `json:"id"`
	Label     string `json:"label"`
	Icon      string `json:"icon"`
	IconStyle string `json:"iconStyle,omitempty"`
	Color     string `json:"color"`
}

type WeatherSettings struct {
	CityName  string  `json:"cityName"`
	Admin1    string  `json:"admin1"`
	Country   string  `json:"country"`
	Latitude  float64 `json:"latitude"`
	Longitude float64 `json:"longitude"`
}

type PingSettings struct {
	Host      string `json:"host"`
	SpeedUnit string `json:"speedUnit"` // Mbps | MB/s
}

type NowPlayingSettings struct {
	DefaultSource string `json:"defaultSource"` // auto | phone | pc
	ShowVolume    bool   `json:"showVolume"`
}

type AppearanceSettings struct {
	Theme               string `json:"theme"` // oled | slate | cyber | acrylic | retro
	AccentColor         string `json:"accentColor"`
	CornerRadius        int    `json:"cornerRadius"`  // 8..32
	WidgetSpacing       int    `json:"widgetSpacing"` // 4..20
	BgOpacity           int    `json:"bgOpacity"`     // 40..100
	VisualizerEnabled   bool   `json:"visualizerEnabled"`
	VisualizerColorMode string `json:"visualizerColorMode"` // rgb | custom
	VisualizerColor     string `json:"visualizerColor"`
	WidgetEffects       bool   `json:"widgetEffects"`
	WallpaperUrl        string `json:"wallpaperUrl,omitempty"`
	WallpaperDim        int    `json:"wallpaperDim"` // 0..90
	PageTransition      string `json:"pageTransition"` // slide | fade | zoom
	AlertGlow           bool   `json:"alertGlow"`
}

type DeviceSettings struct {
	NightMode         bool   `json:"nightMode"`
	AutoNightSchedule bool   `json:"autoNightSchedule"`
	NightStart        string `json:"nightStart"`
	NightEnd          string `json:"nightEnd"`
	NightDimPercent   int    `json:"nightDimPercent"`
	OledProtection    bool   `json:"oledProtection"`
	AutoRotatePages   bool   `json:"autoRotatePages"`
	RotateEverySec    int    `json:"rotateEverySec"`
	BackHomeSec       int    `json:"backHomeSec"`
}

type ExtDisplaySettings struct {
	Enabled      bool `json:"enabled"`      // false = Dashboard Widget, true = Wireless HDMI Extended Display
	MonitorIndex int  `json:"monitorIndex"` // -1 = auto secondary monitor, 0..N = specific Windows display
	FPS          int  `json:"fps"`          // 60..144
	Quality      int  `json:"quality"`      // 45..90 JPEG quality
	MaxWidth     int  `json:"maxWidth"`     // 960 | 1280 | 1600 | 1920
	TouchEnabled bool `json:"touchEnabled"` // allow touch -> Windows mouse injection
}

type NoteItem struct {
	ID   string `json:"id"`
	Text string `json:"text"`
	Done bool   `json:"done"`
}

type Config struct {
	MachineID      string             `json:"machine_id"`
	Listen         string             `json:"listen"`
	APIToken       string             `json:"api_token"`
	PollIntervalMs int                `json:"poll_interval_ms"`
	Customized     bool               `json:"customized"`
	Pages          []PageConfig       `json:"pages"`
	DeckActions    []DeckAction       `json:"deck_actions"`
	Notes          []NoteItem         `json:"notes"`
	Weather        WeatherSettings    `json:"weather"`
	Ping           PingSettings       `json:"ping"`
	NowPlaying     NowPlayingSettings `json:"nowPlaying"`
	Appearance     AppearanceSettings `json:"appearance"`
	Device         DeviceSettings     `json:"device"`
	ExtDisplay     ExtDisplaySettings `json:"extDisplay"`
}

func DefaultPages() []PageConfig {
	return []PageConfig{
		{
			ID:      "home",
			Name:    "Trang chủ",
			Enabled: true,
			IsHome:  true,
			Widgets: []WidgetItem{
				{
					ID:   "w-clock",
					Type: "clock",
					X:    0, Y: 0, W: 4, H: 2,
					Options: map[string]any{"showSeconds": true, "showDate": true, "showWeather": true, "batterySource": "laptop"},
				},
				{
					ID:   "w-ram",
					Type: "stat",
					X:    0, Y: 2, W: 2, H: 2,
					Options: map[string]any{"metric": "ram", "label": "RAM", "color": "#a78bfa"},
				},
				{
					ID:   "w-gpu",
					Type: "stat",
					X:    2, Y: 2, W: 2, H: 2,
					Options: map[string]any{"metric": "gpu", "label": "GPU", "color": "#84cc16"},
				},
				{
					ID:   "w-cpu",
					Type: "stat",
					X:    0, Y: 4, W: 2, H: 2,
					Options: map[string]any{"metric": "cpu", "label": "CPU", "color": "#2dd4bf"},
				},
				{
					ID:   "w-ping",
					Type: "stat",
					X:    2, Y: 4, W: 2, H: 2,
					Options: map[string]any{"metric": "ping", "label": "PING", "color": "#38bdf8"},
				},
				{
					ID:   "w-memory",
					Type: "memory",
					X:    4, Y: 0, W: 4, H: 2,
					Options: map[string]any{},
				},
				{
					ID:   "w-photo",
					Type: "photo",
					X:    4, Y: 2, W: 4, H: 4,
					Options: map[string]any{"url": "", "fit": "cover"},
				},
				{
					ID:   "w-media",
					Type: "media",
					X:    8, Y: 0, W: 4, H: 4,
					Options: map[string]any{"source": "auto", "showVolume": false},
				},
				{
					ID:   "w-volume",
					Type: "volume",
					X:    8, Y: 4, W: 4, H: 2,
					Options: map[string]any{},
				},
			},
		},
		{
			ID:      "deck",
			Name:    "Shortcuts",
			Enabled: false,
			IsHome:  false,
			Widgets: []WidgetItem{
				{
					ID:   "w-shortcuts",
					Type: "shortcuts",
					X:    0, Y: 0, W: 8, H: 6,
					Options: map[string]any{"columns": 3},
				},
				{
					ID:   "w-notifs",
					Type: "notifications",
					X:    8, Y: 0, W: 4, H: 6,
					Options: map[string]any{},
				},
			},
		},
		{
			ID:      "hardware",
			Name:    "Pin & Phần cứng",
			Enabled: false,
			IsHome:  false,
			Widgets: []WidgetItem{
				{ID: "h-bat", Type: "batteries", X: 0, Y: 0, W: 5, H: 4, Options: map[string]any{"scope": "all"}},
				{ID: "h-chart", Type: "chart", X: 5, Y: 0, W: 7, H: 4, Options: map[string]any{"metric": "cpu", "color": "#2dd4bf"}},
				{ID: "h-g1", Type: "gauge", X: 0, Y: 4, W: 3, H: 2, Options: map[string]any{"metric": "cpu", "color": "#2dd4bf"}},
				{ID: "h-g2", Type: "gauge", X: 3, Y: 4, W: 3, H: 2, Options: map[string]any{"metric": "gpu", "color": "#84cc16"}},
				{ID: "h-g3", Type: "gauge", X: 6, Y: 4, W: 3, H: 2, Options: map[string]any{"metric": "ram", "color": "#a78bfa"}},
				{ID: "h-disks", Type: "disks", X: 9, Y: 4, W: 3, H: 2, Options: map[string]any{}},
			},
		},
		{
			ID:      "system",
			Name:    "Hệ thống",
			Enabled: false,
			IsHome:  false,
			Widgets: []WidgetItem{
				{ID: "s-cpu", Type: "stat", X: 0, Y: 0, W: 3, H: 2, Options: map[string]any{"metric": "cpu", "label": "CPU", "color": "#2dd4bf"}},
				{ID: "s-gpu", Type: "stat", X: 3, Y: 0, W: 3, H: 2, Options: map[string]any{"metric": "gpu", "label": "GPU", "color": "#84cc16"}},
				{ID: "s-ram", Type: "stat", X: 6, Y: 0, W: 3, H: 2, Options: map[string]any{"metric": "ram", "label": "RAM", "color": "#a78bfa"}},
				{ID: "s-disk", Type: "stat", X: 9, Y: 0, W: 3, H: 2, Options: map[string]any{"metric": "disk", "label": "Ổ cứng", "color": "#38bdf8"}},
				{ID: "s-procs", Type: "topprocs", X: 0, Y: 2, W: 8, H: 4, Options: map[string]any{}},
				{ID: "s-ping", Type: "stat", X: 8, Y: 2, W: 4, H: 2, Options: map[string]any{"metric": "ping", "label": "Ping", "color": "#f59e0b"}},
				{ID: "s-net", Type: "stat", X: 8, Y: 4, W: 4, H: 2, Options: map[string]any{"metric": "net", "label": "Mạng", "color": "#f97316"}},
			},
		},
	}
}

func DefaultDeckActions() []DeckAction {
	return []DeckAction{
		{ID: "terminal", Label: "Terminal", Icon: "⌨️", IconStyle: "tile", Color: "#2dd4bf", Type: "app", Target: "wt.exe"},
		{ID: "explorer", Label: "Files", Icon: "📁", IconStyle: "tile", Color: "#eab308", Type: "app", Target: "explorer.exe"},
		{ID: "browser", Label: "YouTube", Icon: "🌐", IconStyle: "tile", Color: "#3b82f6", Type: "url", Target: "https://www.youtube.com"},
		{ID: "calc", Label: "Calculator", Icon: "🧮", IconStyle: "tile", Color: "#84cc16", Type: "app", Target: "calc.exe"},
		{ID: "taskmgr", Label: "Task Manager", Icon: "📊", IconStyle: "tile", Color: "#10b981", Type: "app", Target: "taskmgr.exe"},
		{ID: "play-pause", Label: "Play / Pause", Icon: "⏯️", IconStyle: "tile", Color: "#8b5cf6", Type: "media_key", Target: "play_pause"},
		{ID: "mute-toggle", Label: "Mute", Icon: "🔇", IconStyle: "tile", Color: "#f59e0b", Type: "media_key", Target: "mute"},
		{ID: "lock-pc", Label: "Lock", Icon: "🔒", IconStyle: "tile", Color: "#ef4444", Type: "lock", Target: ""},
	}
}

func Default() *Config {
	return &Config{
		Listen:         ":5353",
		APIToken:       generateToken(),
		PollIntervalMs: 1500,
		Customized:     false,
		Pages:       DefaultPages(),
		DeckActions: DefaultDeckActions(),
		Notes: []NoteItem{
			{ID: "n1", Text: "Kiểm tra pin chuột & tai nghe", Done: false},
			{ID: "n2", Text: "Tùy biến lưới 12×6 trên Windows", Done: true},
		},
		Weather: WeatherSettings{
			CityName:  "Hà Nội",
			Country:   "Việt Nam",
			Latitude:  21.0285,
			Longitude: 105.8542,
		},
		Ping: PingSettings{
			Host:      "1.1.1.1",
			SpeedUnit: "Mbps",
		},
		NowPlaying: NowPlayingSettings{
			DefaultSource: "auto",
			ShowVolume:    true,
		},
		Appearance: AppearanceSettings{
			Theme:               "oled",
			AccentColor:         "#2dd4bf",
			CornerRadius:        20,
			WidgetSpacing:       10,
			BgOpacity:           85,
			VisualizerEnabled:   true,
			VisualizerColorMode: "rgb",
			VisualizerColor:     "#2dd4bf",
			WidgetEffects:       true,
		},
		Device: DeviceSettings{
			NightMode:       false,
			NightStart:      "23:00",
			NightEnd:        "06:30",
			NightDimPercent: 55,
			OledProtection:  false,
			AutoRotatePages: false,
			RotateEverySec:  15,
			BackHomeSec:     0,
		},
	}
}

func LoadOrCreate(path string) (*Config, bool, error) {
	data, err := os.ReadFile(path)
	if err != nil {
		if errors.Is(err, os.ErrNotExist) {
			cfg := Default()
			if saveErr := Save(path, cfg); saveErr != nil {
				return cfg, true, saveErr
			}
			return cfg, true, nil
		}
		return nil, false, err
	}

	var cfg Config
	if err := json.Unmarshal(data, &cfg); err != nil {
		return nil, false, err
	}

	if cfg.Normalize() {
		_ = Save(path, &cfg)
	}
	return &cfg, false, nil
}

func (c *Config) Normalize() bool {
	changed := false
	def := Default()

	curMach := CurrentMachineID()
	if strings.TrimSpace(c.MachineID) == "" {
		c.MachineID = curMach
		changed = true
	} else if c.MachineID != curMach {
		// Config was copied from a different computer -> rotate token so machines stay 100% isolated!
		c.MachineID = curMach
		c.APIToken = generateToken()
		changed = true
	}
	if strings.TrimSpace(c.Listen) == "" {
		c.Listen = ":5353"
		changed = true
	}
	if strings.TrimSpace(c.APIToken) == "" || strings.HasPrefix(c.APIToken, "CHANGE_ME") {
		c.APIToken = generateToken()
		changed = true
	}
	if c.PollIntervalMs < 500 || c.PollIntervalMs > 10000 {
		c.PollIntervalMs = 1500
		changed = true
	}
	if len(c.Pages) == 0 {
		c.Pages = def.Pages
		changed = true
	}
	for i := range c.Pages {
		if strings.TrimSpace(c.Pages[i].ID) == "" {
			c.Pages[i].ID = "page-" + generateToken()[:6]
			changed = true
		}
		if strings.TrimSpace(c.Pages[i].Name) == "" {
			c.Pages[i].Name = "Page"
			changed = true
		}
		for j := range c.Pages[i].Widgets {
			w := &c.Pages[i].Widgets[j]
			if w.X < 0 {
				w.X = 0
			}
			if w.X > 11 {
				w.X = 11
			}
			if w.Y < 0 {
				w.Y = 0
			}
			if w.Y > 5 {
				w.Y = 5
			}
			if w.W < 1 {
				w.W = 2
			}
			if w.X+w.W > 12 {
				w.W = 12 - w.X
			}
			if w.H < 1 {
				w.H = 1
			}
			if w.Y+w.H > 6 {
				w.H = 6 - w.Y
			}
			if w.Options == nil {
				w.Options = map[string]any{}
			}
		}
	}
	if c.DeckActions == nil {
		c.DeckActions = def.DeckActions
		changed = true
	}
	if c.Notes == nil {
		c.Notes = def.Notes
	}
	if strings.TrimSpace(c.Weather.CityName) == "" && c.Weather.Latitude == 0 && c.Weather.Longitude == 0 {
		c.Weather = def.Weather
		changed = true
	}
	if strings.TrimSpace(c.Ping.SpeedUnit) == "" {
		c.Ping = def.Ping
		changed = true
	}
	if strings.TrimSpace(c.NowPlaying.DefaultSource) == "" {
		c.NowPlaying = def.NowPlaying
		changed = true
	}
	if strings.TrimSpace(c.Appearance.AccentColor) == "" {
		c.Appearance = def.Appearance
		changed = true
	}
	if strings.TrimSpace(c.Appearance.VisualizerColorMode) == "" {
		c.Appearance.VisualizerColorMode = "rgb"
	}
	if strings.TrimSpace(c.Appearance.VisualizerColor) == "" {
		c.Appearance.VisualizerColor = "#2dd4bf"
	}
	if c.Appearance.CornerRadius < 6 || c.Appearance.CornerRadius > 36 {
		c.Appearance.CornerRadius = 20
	}
	if c.Appearance.WidgetSpacing < 2 || c.Appearance.WidgetSpacing > 24 {
		c.Appearance.WidgetSpacing = 10
	}
	if c.Appearance.BgOpacity < 30 || c.Appearance.BgOpacity > 100 {
		c.Appearance.BgOpacity = 100
	}
	if c.Device.RotateEverySec < 5 {
		c.Device.RotateEverySec = 15
	}
	if c.Device.NightDimPercent < 10 || c.Device.NightDimPercent > 90 {
		c.Device.NightDimPercent = 55
	}
	if strings.TrimSpace(c.Device.NightStart) == "" {
		c.Device.NightStart = "23:00"
		c.Device.NightEnd = "06:30"
	}
	if c.ExtDisplay.FPS < 60 || c.ExtDisplay.FPS > 144 {
		c.ExtDisplay.FPS = 60
		if c.ExtDisplay.MaxWidth < 640 {
			c.ExtDisplay.MonitorIndex = -1
			c.ExtDisplay.Quality = 72
			c.ExtDisplay.MaxWidth = 1280
			c.ExtDisplay.TouchEnabled = true
		}
	}
	return changed
}

func (c *Config) PublicDeck() []PublicDeckAction {
	out := make([]PublicDeckAction, 0, len(c.DeckActions))
	for _, a := range c.DeckActions {
		if strings.TrimSpace(a.ID) == "" {
			continue
		}
		out = append(out, PublicDeckAction{
			ID:        a.ID,
			Label:     a.Label,
			Icon:      a.Icon,
			IconStyle: a.IconStyle,
			Color:     a.Color,
		})
	}
	return out
}

func (c *Config) EnabledPages() []PageConfig {
	out := make([]PageConfig, 0, len(c.Pages))
	for _, p := range c.Pages {
		if p.Enabled {
			out = append(out, p)
		}
	}
	if len(out) == 0 && len(c.Pages) > 0 {
		out = append(out, c.Pages[0])
	}
	return out
}

func (c *Config) FindAction(id string) (DeckAction, bool) {
	for _, a := range c.DeckActions {
		if a.ID == id {
			return a, true
		}
	}
	return DeckAction{}, false
}

// DefaultIsolatedConfigPath stores each computer's config in its own OS user config directory
// (%APPDATA%\MonitorBoxLite\<machineId>\config.json on Windows) so copying the exe folder never shares data.
func DefaultIsolatedConfigPath() string {
	baseDir, err := os.UserConfigDir()
	if err != nil || strings.TrimSpace(baseDir) == "" {
		baseDir = "."
	}
	return filepath.Join(baseDir, "MonitorBoxLite", CurrentMachineID(), "config.json")
}

func Save(path string, cfg *Config) error {
	if dir := filepath.Dir(path); dir != "" && dir != "." {
		_ = os.MkdirAll(dir, 0o700)
	}
	raw, err := json.MarshalIndent(cfg, "", "  ")
	if err != nil {
		return err
	}
	return os.WriteFile(path, raw, 0o600)
}

func generateToken() string {
	buf := make([]byte, 16)
	if _, err := rand.Read(buf); err != nil {
		return "monitorbox-dev-token-0001"
	}
	return hex.EncodeToString(buf)
}
