package battery

import (
	"regexp"
	"sort"
	"strings"
)

// DeviceBattery represents a single battery reading (laptop internal battery or wireless peripheral).
type DeviceBattery struct {
	ID       string `json:"id"`
	Name     string `json:"name"`
	Level    int    `json:"level"`              // 0..100
	Kind     string `json:"kind"`               // laptop | mouse | headphones | keyboard | controller | other
	Charging bool   `json:"charging,omitempty"` // true when plugged in & charging
}

type Snapshot struct {
	HasLaptop      bool            `json:"hasLaptop"`
	LaptopLevel    int             `json:"laptopLevel"` // -1 if desktop PC without battery
	LaptopCharging bool            `json:"laptopCharging"`
	LaptopPlugged  bool            `json:"laptopPlugged"`
	Devices        []DeviceBattery `json:"devices"`
}

type RawNode struct {
	InstanceID string
	Name       string
	Level      int // -1 if node has no battery level property
	Connected  *bool
}

var (
	reHeadphones = regexp.MustCompile(`(?i)buds|airpods|headphone|headset|earbud|earphone|tai nghe|realfit|hands-free|audio|\bwh-|\bwf-|jabra|bose|beats|sennheiser|soundcore|\bqc\d|xm\d|arctis|hyperx|blackshark|barracuda|kraken|nari|kaira|opus|cetra|delta|pelta|edifier|marshall|soundpeats|baseus|anker|linkbuds|momentum|major iv|major v|space q|life q|moondrop|qcy|haylou|kz |tronsmart`)
	reMouse      = regexp.MustCompile(`(?i)mouse|chuột|mchose|mx master|mx anywhere|pebble|trackball|trackpad|\bm\d{3}\b|g\d{3}\b|pro x superlight|superlight|lightsync|basilisk|viper|deathadder|naga|orochi|cobra|lancehead|mamba|gladius|harpe|keris|chakram|aerox|rival|prime|pulsefire|model o|model d|pulsar|lamzu|atk|vxe|vgn|dragonfly|zaopin|rapoo|dareu|fantech|scryox|incotte|wlmouse`)
	reKeyboard   = regexp.MustCompile(`(?i)keyboard|bàn phím|keys|\bk\d{3}\b|mx mechanical|craft|magic keyboard|blackwidow|huntsman|deathstalker|ornata|tartarus|azoth|falchion|strix scope|keychron|nuphy|akko|aula|ajazz|rk\d{2,3}|monsgeek|leobog|rainy|wobkey|wooting|drunkdeer|epomaker|cidoo|xinmeng|langtu|nova75|f75|f99`)
	reController = regexp.MustCompile(`(?i)controller|gamepad|tay cầm|xbox|dualsense|dualshock|wireless controller|joy-con|pro controller|8bitdo|flydigi|gamesir|gulikit|machenike|easysmx|vader|apex`)
	reBtAddr     = regexp.MustCompile(`(?i)(?:DEV_|&|_)([0-9A-F]{12})(?:_C[0-9A-F]{8}|\\|$)`)
)

// KindOf classifies a peripheral into headphones, mouse, keyboard, controller, or other based on its name/instance ID.
func KindOf(name, instanceID string) string {
	combined := name + " " + instanceID
	switch {
	case reHeadphones.MatchString(combined):
		return "headphones"
	case reMouse.MatchString(combined):
		return "mouse"
	case reKeyboard.MatchString(combined):
		return "keyboard"
	case reController.MatchString(combined):
		return "controller"
	default:
		return "other"
	}
}

// DeduplicateNodes merges multiple Windows PnP / Bluetooth nodes belonging to the same physical device.
func DeduplicateNodes(nodes []RawNode) []DeviceBattery {
	type entry struct {
		node RawNode
		addr string
	}
	entries := make([]entry, 0, len(nodes))
	connectedAddrs := make(map[string]bool)

	// First pass: collect friendly names by Bluetooth MAC address even from sibling nodes that don't carry BatteryLevel
	namesByAddr := make(map[string]string)
	for _, n := range nodes {
		addr := ""
		if m := reBtAddr.FindStringSubmatch(n.InstanceID); len(m) >= 2 {
			addr = strings.ToUpper(m[1])
		}
		if addr != "" && strings.TrimSpace(n.Name) != "" {
			clean := cleanDeviceName(n.Name)
			if existing, ok := namesByAddr[addr]; !ok || (KindOf(clean, "") != "other" && KindOf(existing, "") == "other") {
				namesByAddr[addr] = clean
			}
		}
		if n.Connected != nil && *n.Connected && addr != "" {
			connectedAddrs[addr] = true
		}
		entries = append(entries, entry{node: n, addr: addr})
	}

	grouped := make(map[string][]entry)
	for _, e := range entries {
		if e.node.Level < 0 || e.node.Level > 100 {
			continue
		}
		// Skip explicitly disconnected Bluetooth nodes unless another sibling profile with same MAC is connected
		if e.node.Connected != nil && !*e.node.Connected {
			if e.addr == "" || !connectedAddrs[e.addr] {
				continue
			}
		}
		key := e.addr
		if key == "" {
			key = strings.ToLower(strings.TrimSpace(e.node.Name))
			if key == "" {
				key = strings.ToLower(e.node.InstanceID)
			}
		}
		grouped[key] = append(grouped[key], e)
	}

	out := make([]DeviceBattery, 0, len(grouped))
	for key, group := range grouped {
		// Prefer connected node with a recognized peripheral kind and non-empty friendly name
		sort.SliceStable(group, func(i, j int) bool {
			ci := group[i].node.Connected != nil && *group[i].node.Connected
			cj := group[j].node.Connected != nil && *group[j].node.Connected
			if ci != cj {
				return ci
			}
			ki := KindOf(group[i].node.Name, group[i].node.InstanceID) != "other"
			kj := KindOf(group[j].node.Name, group[j].node.InstanceID) != "other"
			if ki != kj {
				return ki
			}
			return len(strings.TrimSpace(group[i].node.Name)) > len(strings.TrimSpace(group[j].node.Name))
		})
		best := group[0]
		name := cleanDeviceName(best.node.Name)
		if (name == "" || KindOf(name, "") == "other") && best.addr != "" {
			if siblingName, ok := namesByAddr[best.addr]; ok && siblingName != "" {
				name = siblingName
			}
		}
		if name == "" {
			name = "Thiết bị không dây"
		}
		kind := KindOf(name, best.node.InstanceID)
		out = append(out, DeviceBattery{
			ID:    key,
			Name:  name,
			Level: best.node.Level,
			Kind:  kind,
		})
	}

	sort.Slice(out, func(i, j int) bool {
		order := func(k string) int {
			switch k {
			case "laptop":
				return 0
			case "mouse":
				return 1
			case "headphones":
				return 2
			case "keyboard":
				return 3
			case "controller":
				return 4
			default:
				return 5
			}
		}
		oi, oj := order(out[i].Kind), order(out[j].Kind)
		if oi != oj {
			return oi < oj
		}
		return strings.ToLower(out[i].Name) < strings.ToLower(out[j].Name)
	})
	return out
}

func cleanDeviceName(raw string) string {
	name := strings.TrimSpace(raw)
	for _, suf := range []string{" Hands-Free AG Audio", " Avrcp Transport", " Stereo", " LE"} {
		if strings.HasSuffix(name, suf) && len(name) > len(suf)+2 {
			name = strings.TrimSpace(strings.TrimSuffix(name, suf))
		}
	}
	return name
}
