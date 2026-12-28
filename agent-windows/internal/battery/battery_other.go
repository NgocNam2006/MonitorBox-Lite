//go:build !windows

package battery

type Reader struct{}

func NewReader() *Reader {
	return &Reader{}
}

func (r *Reader) Read() Snapshot {
	return Snapshot{
		LaptopLevel: -1,
		Devices:     []DeviceBattery{},
	}
}

func DebugReport() []string { return nil }
