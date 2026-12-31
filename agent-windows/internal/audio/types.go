package audio

// SpectrumSnapshot represents live system audio output levels and frequency bands.
type SpectrumSnapshot struct {
	Bands      []float64 `json:"bands"`      // 24 normalized frequency bands [0..1]
	Bass       float64   `json:"bass"`       // 0..1 sub-bass + bass punch
	Peak       float64   `json:"peak"`       // 0..1 master peak meter
	Volume     int       `json:"volume"`     // 0..100 (-1 if unavailable)
	Muted      bool      `json:"muted"`
	DeviceName string    `json:"deviceName"`
	Active     bool      `json:"active"` // true if non-silent audio detected recently
}
