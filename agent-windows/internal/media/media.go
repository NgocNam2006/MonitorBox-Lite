package media

import "context"

type State struct {
	Title         string `json:"title"`
	Artist        string `json:"artist"`
	AppName       string `json:"appName"`
	IsPlaying     bool   `json:"isPlaying"`
	Volume        int    `json:"volume"` // -1 if unavailable
	Muted         bool   `json:"muted"`
	PositionSec   int64  `json:"positionSec"`
	DurationSec   int64  `json:"durationSec"`
	ArtworkBase64 string `json:"artworkBase64,omitempty"`
}

type Command struct {
	Action string `json:"action"` // play_pause | next | prev | mute | vol_up | vol_down
	Value  int    `json:"value,omitempty"`
}

type Controller interface {
	Snapshot(ctx context.Context) State
	Execute(ctx context.Context, cmd Command) error
}
