//go:build !windows

package audio

type Capturer struct{}

func NewCapturer() *Capturer { return &Capturer{} }

func (c *Capturer) Snapshot() SpectrumSnapshot {
	return SpectrumSnapshot{Volume: -1}
}

func (c *Capturer) Close() {}
