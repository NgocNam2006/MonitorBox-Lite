package extdisplay

type MonitorInfo struct {
	Index     int    `json:"index"`
	Name      string `json:"name"`
	X         int    `json:"x"`
	Y         int    `json:"y"`
	Width     int    `json:"width"`
	Height    int    `json:"height"`
	IsPrimary bool   `json:"isPrimary"`
}

type InputEvent struct {
	Action string  `json:"action"` // move | tap | double_tap | right_click | down | up | scroll
	NX     float64 `json:"nx"`     // normalized 0.0..1.0 within target monitor
	NY     float64 `json:"ny"`     // normalized 0.0..1.0 within target monitor
	DeltaY int     `json:"deltaY,omitempty"`
}

type DriverStatus struct {
	Installed bool   `json:"installed"`
	Name      string `json:"name,omitempty"`
}
