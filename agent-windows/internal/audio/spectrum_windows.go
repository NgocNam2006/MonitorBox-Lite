//go:build windows

package audio

import (
	"math"
	"math/cmplx"
	"sync"
	"syscall"
	"time"
	"unicode/utf16"
	"unsafe"
)

var (
	ole32               = syscall.NewLazyDLL("ole32.dll")
	procCoInitializeEx  = ole32.NewProc("CoInitializeEx")
	procCoCreateInstance = ole32.NewProc("CoCreateInstance")
	procCoTaskMemFree   = ole32.NewProc("CoTaskMemFree")
	procPropVariantClear = ole32.NewProc("PropVariantClear")
)

const (
	coinitMultithreaded = 0x0
	clsctxAll           = 0x17
	eRender             = 0
	eConsole            = 0
	stgmRead            = 0
	audclntShareShared  = 0
	audclntStreamLoopback = 0x00020000
	audclntBufferSilent = 0x2
	audclntDevInvalid   = 0x88890004
	fftSize             = 2048
	numBands            = 24
)

type guid struct {
	Data1 uint32
	Data2 uint16
	Data3 uint16
	Data4 [8]byte
}

var (
	clsidMMDeviceEnumerator = guid{0xBCDE0395, 0xE52F, 0x467C, [8]byte{0x8E, 0x3D, 0xC4, 0x57, 0x92, 0x91, 0x69, 0x2E}}
	iidIMMDeviceEnumerator  = guid{0xA95664D2, 0x9614, 0x4F35, [8]byte{0xA7, 0x46, 0xDE, 0x8D, 0xB6, 0x36, 0x17, 0xE6}}
	iidIAudioEndpointVolume = guid{0x5CDF2C82, 0x841E, 0x4546, [8]byte{0x97, 0x22, 0x0C, 0xF7, 0x40, 0x78, 0x22, 0x9A}}
	iidIAudioMeterInfo      = guid{0xC02216F6, 0x8C67, 0x4B5B, [8]byte{0x9D, 0x00, 0xD0, 0x08, 0xE7, 0x3E, 0x00, 0x64}}
	iidIAudioClient         = guid{0x1CB9AD4C, 0xDBFA, 0x4C32, [8]byte{0xB1, 0x78, 0xC2, 0xF5, 0x68, 0xA7, 0x03, 0xB2}}
	iidIAudioCaptureClient  = guid{0xC8ADBD64, 0xE71E, 0x48A0, [8]byte{0xA4, 0xDE, 0x18, 0x5C, 0x39, 0x5C, 0xD3, 0x17}}
	subtypeIEEEFloat        = guid{0x00000003, 0x0000, 0x0010, [8]byte{0x80, 0x00, 0x00, 0xAA, 0x00, 0x38, 0x9B, 0x71}}
)

type propertyKey struct {
	fmtid guid
	pid   uint32
}

var pkeyDeviceFriendlyName = propertyKey{
	fmtid: guid{0xA45C254E, 0xDF1C, 0x4EFD, [8]byte{0x80, 0x20, 0x67, 0xD1, 0x46, 0xA8, 0x50, 0xE0}},
	pid:   14,
}

type waveFormatEx struct {
	WFormatTag      uint16
	NChannels       uint16
	NSamplesPerSec  uint32
	NAvgBytesPerSec uint32
	NBlockAlign     uint16
	WBitsPerSample  uint16
	CbSize          uint16
}

type waveFormatExtensible struct {
	Format      waveFormatEx
	Samples     uint16
	ChannelMask uint32
	SubFormat   guid
}

type propVariant struct {
	vt   uint16
	r1   uint16
	r2   uint16
	r3   uint16
	val1 uintptr
	val2 uintptr
}

type Capturer struct {
	mu           sync.Mutex
	ring         [fftSize]float64
	ringPos      int
	smoothBands  [numBands]float64
	smoothBass   float64
	smoothPeak   float64
	agcScale     float64
	sampleRate   uint32
	lastActiveAt time.Time

	// COM pointers (owned by background loop goroutine)
	enumPtr    uintptr
	devPtr     uintptr
	volPtr     uintptr
	meterPtr   uintptr
	clientPtr  uintptr
	capturePtr uintptr
	channels   int
	isFloat    bool
	bits       int
	deviceName string
	volume     int
	muted      bool

	stopCh chan struct{}
	doneCh chan struct{}
}

func NewCapturer() *Capturer {
	c := &Capturer{
		agcScale:   1.0,
		sampleRate: 48000,
		volume:     -1,
		stopCh:     make(chan struct{}),
		doneCh:     make(chan struct{}),
	}
	go c.loop()
	return c
}

func (c *Capturer) Close() {
	select {
	case <-c.stopCh:
	default:
		close(c.stopCh)
	}
	<-c.doneCh
}

func (c *Capturer) Snapshot() SpectrumSnapshot {
	c.mu.Lock()
	defer c.mu.Unlock()
	bands := make([]float64, numBands)
	copy(bands, c.smoothBands[:])
	active := time.Since(c.lastActiveAt) < 1200*time.Millisecond
	return SpectrumSnapshot{
		Bands:      bands,
		Bass:       c.smoothBass,
		Peak:       c.smoothPeak,
		Volume:     c.volume,
		Muted:      c.muted,
		DeviceName: c.deviceName,
		Active:     active,
	}
}

func comMethod(obj uintptr, index int) uintptr {
	vtbl := *(*uintptr)(unsafe.Pointer(obj))
	return *(*uintptr)(unsafe.Pointer(vtbl + uintptr(index)*unsafe.Sizeof(uintptr(0))))
}

func comRelease(obj *uintptr) {
	if obj != nil && *obj != 0 {
		syscall.SyscallN(comMethod(*obj, 2), *obj)
		*obj = 0
	}
}

func (c *Capturer) releaseAudioObjects() {
	if c.clientPtr != 0 {
		syscall.SyscallN(comMethod(c.clientPtr, 11), c.clientPtr) // Stop
	}
	comRelease(&c.capturePtr)
	comRelease(&c.clientPtr)
	comRelease(&c.meterPtr)
	comRelease(&c.volPtr)
	comRelease(&c.devPtr)
}

func (c *Capturer) initAudio() bool {
	c.releaseAudioObjects()
	if c.enumPtr == 0 {
		r, _, _ := procCoCreateInstance.Call(
			uintptr(unsafe.Pointer(&clsidMMDeviceEnumerator)),
			0,
			clsctxAll,
			uintptr(unsafe.Pointer(&iidIMMDeviceEnumerator)),
			uintptr(unsafe.Pointer(&c.enumPtr)),
		)
		if r != 0 || c.enumPtr == 0 {
			return false
		}
	}

	// GetDefaultAudioEndpoint(eRender, eConsole, &devPtr) -> vtbl[4]
	r, _, _ := syscall.SyscallN(
		comMethod(c.enumPtr, 4),
		c.enumPtr,
		eRender,
		eConsole,
		uintptr(unsafe.Pointer(&c.devPtr)),
	)
	if r != 0 || c.devPtr == 0 {
		return false
	}

	// Read device friendly name via OpenPropertyStore -> vtbl[4]
	var propStore uintptr
	r, _, _ = syscall.SyscallN(
		comMethod(c.devPtr, 4),
		c.devPtr,
		stgmRead,
		uintptr(unsafe.Pointer(&propStore)),
	)
	if r == 0 && propStore != 0 {
		var pv propVariant
		r2, _, _ := syscall.SyscallN(
			comMethod(propStore, 5),
			propStore,
			uintptr(unsafe.Pointer(&pkeyDeviceFriendlyName)),
			uintptr(unsafe.Pointer(&pv)),
		)
		if r2 == 0 && pv.vt == 31 && pv.val1 != 0 { // VT_LPWSTR = 31
			name := utf16PtrToString(pv.val1)
			c.mu.Lock()
			c.deviceName = name
			c.mu.Unlock()
		}
		procPropVariantClear.Call(uintptr(unsafe.Pointer(&pv)))
		comRelease(&propStore)
	}

	// Activate IAudioEndpointVolume
	syscall.SyscallN(
		comMethod(c.devPtr, 3),
		c.devPtr,
		uintptr(unsafe.Pointer(&iidIAudioEndpointVolume)),
		clsctxAll,
		0,
		uintptr(unsafe.Pointer(&c.volPtr)),
	)

	// Activate IAudioMeterInformation
	syscall.SyscallN(
		comMethod(c.devPtr, 3),
		c.devPtr,
		uintptr(unsafe.Pointer(&iidIAudioMeterInfo)),
		clsctxAll,
		0,
		uintptr(unsafe.Pointer(&c.meterPtr)),
	)

	// Activate IAudioClient
	r, _, _ = syscall.SyscallN(
		comMethod(c.devPtr, 3),
		c.devPtr,
		uintptr(unsafe.Pointer(&iidIAudioClient)),
		clsctxAll,
		0,
		uintptr(unsafe.Pointer(&c.clientPtr)),
	)
	if r != 0 || c.clientPtr == 0 {
		return true // volume & meter may still work
	}

	// GetMixFormat -> vtbl[8]
	var pFmt uintptr
	r, _, _ = syscall.SyscallN(
		comMethod(c.clientPtr, 8),
		c.clientPtr,
		uintptr(unsafe.Pointer(&pFmt)),
	)
	if r != 0 || pFmt == 0 {
		comRelease(&c.clientPtr)
		return true
	}
	defer procCoTaskMemFree.Call(pFmt)

	wfx := (*waveFormatEx)(unsafe.Pointer(pFmt))
	c.channels = int(wfx.NChannels)
	if c.channels < 1 {
		c.channels = 2
	}
	c.sampleRate = wfx.NSamplesPerSec
	if c.sampleRate == 0 {
		c.sampleRate = 48000
	}
	c.bits = int(wfx.WBitsPerSample)
	c.isFloat = wfx.WFormatTag == 3 // WAVE_FORMAT_IEEE_FLOAT
	if wfx.WFormatTag == 0xFFFE && wfx.CbSize >= 22 {
		wfxe := (*waveFormatExtensible)(unsafe.Pointer(pFmt))
		if wfxe.SubFormat == subtypeIEEEFloat {
			c.isFloat = true
		}
	}

	// Initialize(SHARED, LOOPBACK, 50ms = 500000 * 100ns, 0, pFmt, NULL) -> vtbl[3]
	r, _, _ = syscall.SyscallN(
		comMethod(c.clientPtr, 3),
		c.clientPtr,
		audclntShareShared,
		audclntStreamLoopback,
		500000,
		0,
		pFmt,
		0,
	)
	if r != 0 {
		comRelease(&c.clientPtr)
		return true
	}

	// GetService(IAudioCaptureClient) -> vtbl[14]
	r, _, _ = syscall.SyscallN(
		comMethod(c.clientPtr, 14),
		c.clientPtr,
		uintptr(unsafe.Pointer(&iidIAudioCaptureClient)),
		uintptr(unsafe.Pointer(&c.capturePtr)),
	)
	if r != 0 || c.capturePtr == 0 {
		comRelease(&c.clientPtr)
		return true
	}

	// Start() -> vtbl[10]
	syscall.SyscallN(comMethod(c.clientPtr, 10), c.clientPtr)
	return true
}

func (c *Capturer) loop() {
	defer close(c.doneCh)
	procCoInitializeEx.Call(0, coinitMultithreaded)
	defer func() {
		c.releaseAudioObjects()
		comRelease(&c.enumPtr)
	}()

	c.initAudio()
	ticker := time.NewTicker(33 * time.Millisecond) // ~30Hz capture
	defer ticker.Stop()
	lastRetry := time.Now()

	for {
		select {
		case <-c.stopCh:
			return
		case <-ticker.C:
			if c.devPtr == 0 && time.Since(lastRetry) > 3*time.Second {
				lastRetry = time.Now()
				c.initAudio()
			}
			c.pollOnce(&lastRetry)
		}
	}
}

func (c *Capturer) pollOnce(lastRetry *time.Time) {
	vol := -1
	muted := false
	if c.volPtr != 0 {
		var scalar float32
		r, _, _ := syscall.SyscallN(comMethod(c.volPtr, 9), c.volPtr, uintptr(unsafe.Pointer(&scalar)))
		if r == 0 {
			vol = int(math.Round(float64(scalar) * 100))
		}
		var m uint32
		r, _, _ = syscall.SyscallN(comMethod(c.volPtr, 15), c.volPtr, uintptr(unsafe.Pointer(&m)))
		if r == 0 {
			muted = m != 0
		}
	}

	var peakVal float32
	if c.meterPtr != 0 {
		syscall.SyscallN(comMethod(c.meterPtr, 3), c.meterPtr, uintptr(unsafe.Pointer(&peakVal)))
	}

	gotSamples := false
	if c.capturePtr != 0 {
		for {
			var packetFrames uint32
			r, _, _ := syscall.SyscallN(comMethod(c.capturePtr, 5), c.capturePtr, uintptr(unsafe.Pointer(&packetFrames)))
			if r == audclntDevInvalid {
				*lastRetry = time.Now()
				c.initAudio()
				break
			}
			if r != 0 || packetFrames == 0 {
				break
			}
			var pData uintptr
			var numFrames uint32
			var flags uint32
			r, _, _ = syscall.SyscallN(
				comMethod(c.capturePtr, 3),
				c.capturePtr,
				uintptr(unsafe.Pointer(&pData)),
				uintptr(unsafe.Pointer(&numFrames)),
				uintptr(unsafe.Pointer(&flags)),
				0,
				0,
			)
			if r == audclntDevInvalid {
				*lastRetry = time.Now()
				c.initAudio()
				break
			}
			if r != 0 || numFrames == 0 {
				break
			}
			if (flags&audclntBufferSilent) != 0 || pData == 0 {
				c.pushSilence(int(numFrames))
			} else {
				c.pushAudioData(pData, int(numFrames))
				gotSamples = true
			}
			syscall.SyscallN(comMethod(c.capturePtr, 4), c.capturePtr, uintptr(numFrames))
		}
	}

	c.computeSpectrum(vol, muted, float64(peakVal), gotSamples)
}

func (c *Capturer) pushSilence(frames int) {
	if frames > fftSize {
		frames = fftSize
	}
	for i := 0; i < frames; i++ {
		c.ring[c.ringPos] = 0
		c.ringPos = (c.ringPos + 1) % fftSize
	}
}

func (c *Capturer) pushAudioData(pData uintptr, frames int) {
	ch := c.channels
	if c.isFloat && c.bits == 32 {
		samples := unsafe.Slice((*float32)(unsafe.Pointer(pData)), frames*ch)
		for f := 0; f < frames; f++ {
			sum := 0.0
			base := f * ch
			for k := 0; k < ch; k++ {
				sum += float64(samples[base+k])
			}
			c.ring[c.ringPos] = sum / float64(ch)
			c.ringPos = (c.ringPos + 1) % fftSize
		}
	} else if !c.isFloat && c.bits == 16 {
		samples := unsafe.Slice((*int16)(unsafe.Pointer(pData)), frames*ch)
		for f := 0; f < frames; f++ {
			sum := 0.0
			base := f * ch
			for k := 0; k < ch; k++ {
				sum += float64(samples[base+k]) / 32768.0
			}
			c.ring[c.ringPos] = sum / float64(ch)
			c.ringPos = (c.ringPos + 1) % fftSize
		}
	}
}

func (c *Capturer) computeSpectrum(vol int, muted bool, meterPeak float64, gotSamples bool) {
	var buf [fftSize]complex128
	var maxAbs float64
	for i := 0; i < fftSize; i++ {
		idx := (c.ringPos + i) % fftSize
		s := c.ring[idx]
		if a := math.Abs(s); a > maxAbs {
			maxAbs = a
		}
		// Hann window
		w := 0.5 * (1.0 - math.Cos(2.0*math.Pi*float64(i)/float64(fftSize-1)))
		buf[i] = complex(s*w, 0)
	}

	fftInPlace(buf[:])

	sr := float64(c.sampleRate)
	if sr <= 0 {
		sr = 48000
	}
	binHz := sr / float64(fftSize)

	// 24 log-spaced bands from 32 Hz to 14000 Hz
	var rawBands [numBands]float64
	minF := 32.0
	maxF := 14000.0
	ratio := math.Pow(maxF/minF, 1.0/float64(numBands))
	bandMax := 0.0
	bassEnergy := 0.0
	bassCount := 0

	for b := 0; b < numBands; b++ {
		f0 := minF * math.Pow(ratio, float64(b))
		f1 := f0 * ratio
		k0 := int(math.Floor(f0 / binHz))
		k1 := int(math.Ceil(f1 / binHz))
		if k0 < 1 {
			k0 = 1
		}
		if k1 >= fftSize/2 {
			k1 = fftSize/2 - 1
		}
		if k1 < k0 {
			k1 = k0
		}
		sumSq := 0.0
		cnt := 0
		for k := k0; k <= k1; k++ {
			mag := cmplx.Abs(buf[k]) / (float64(fftSize) * 0.25)
			sumSq += mag * mag
			cnt++
		}
		rms := 0.0
		if cnt > 0 {
			rms = math.Sqrt(sumSq / float64(cnt))
		}
		// Subtle perceptual tilt for mids/highs so highs aren't invisible
		tilt := 1.0 + 0.14*float64(b)/float64(numBands)
		val := math.Pow(rms*tilt, 0.72)
		rawBands[b] = val
		if val > bandMax {
			bandMax = val
		}
		// Sub-bass & bass punch: 32..165 Hz (first ~7 bands)
		if b < 7 {
			bassEnergy += val * val
			bassCount++
		}
	}

	rawBass := 0.0
	if bassCount > 0 {
		rawBass = math.Sqrt(bassEnergy / float64(bassCount))
	}

	// Adaptive gain control so quiet & loud tracks both pulse cleanly
	if bandMax > 0.005 {
		if bandMax > c.agcScale {
			c.agcScale = c.agcScale*0.65 + bandMax*0.35
		} else {
			c.agcScale = c.agcScale*0.985 + bandMax*0.015
		}
	} else {
		c.agcScale = math.Max(0.08, c.agcScale*0.98)
	}
	norm := math.Max(0.06, c.agcScale)

	c.mu.Lock()
	defer c.mu.Unlock()
	c.volume = vol
	c.muted = muted

	peak := meterPeak
	if peak <= 0 && maxAbs > 0 {
		peak = math.Min(1.0, maxAbs)
	}
	if peak > c.smoothPeak {
		c.smoothPeak = c.smoothPeak*0.35 + peak*0.65
	} else {
		c.smoothPeak = c.smoothPeak*0.78 + peak*0.22
	}

	normBass := math.Min(1.0, rawBass/norm)
	if normBass > c.smoothBass {
		c.smoothBass = c.smoothBass*0.25 + normBass*0.75
	} else {
		c.smoothBass = c.smoothBass*0.76 + normBass*0.24
	}

	for b := 0; b < numBands; b++ {
		v := math.Min(1.0, rawBands[b]/norm)
		if !gotSamples && meterPeak < 0.002 {
			v = 0
		}
		if v > c.smoothBands[b] {
			c.smoothBands[b] = c.smoothBands[b]*0.30 + v*0.70
		} else {
			c.smoothBands[b] = c.smoothBands[b]*0.74 + v*0.26
		}
	}

	if peak > 0.004 || normBass > 0.03 {
		c.lastActiveAt = time.Now()
	}
}

func fftInPlace(a []complex128) {
	n := len(a)
	for i, j := 1, 0; i < n; i++ {
		bit := n >> 1
		for ; j&bit != 0; bit >>= 1 {
			j ^= bit
		}
		j ^= bit
		if i < j {
			a[i], a[j] = a[j], a[i]
		}
	}
	for size := 2; size <= n; size <<= 1 {
		half := size >> 1
		angle := -2.0 * math.Pi / float64(size)
		wLen := complex(math.Cos(angle), math.Sin(angle))
		for i := 0; i < n; i += size {
			w := complex(1, 0)
			for j := 0; j < half; j++ {
				u := a[i+j]
				v := a[i+j+half] * w
				a[i+j] = u + v
				a[i+j+half] = u - v
				w *= wLen
			}
		}
	}
}

func utf16PtrToString(ptr uintptr) string {
	if ptr == 0 {
		return ""
	}
	var buf []uint16
	for i := 0; i < 256; i++ {
		ch := *(*uint16)(unsafe.Pointer(ptr + uintptr(i*2)))
		if ch == 0 {
			break
		}
		buf = append(buf, ch)
	}
	return string(utf16.Decode(buf))
}
