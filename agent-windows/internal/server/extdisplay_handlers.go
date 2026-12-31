package server

import (
	"encoding/json"
	"fmt"
	"net/http"
	"time"

	"github.com/NgocNam2006/MonitorBox-Lite/agent-windows/internal/extdisplay"
)

func (s *Server) handleLocalExtDisplayMonitors(w http.ResponseWriter, _ *http.Request) {
	mons := extdisplay.ListMonitors()
	drv := extdisplay.CheckVirtualDisplayDriver()
	writeJSON(w, http.StatusOK, map[string]any{
		"monitors": mons,
		"driver":   drv,
	})
}

func (s *Server) handleLocalOpenDisplaySettings(w http.ResponseWriter, _ *http.Request) {
	if err := extdisplay.OpenWindowsDisplaySettings(); err != nil {
		writeJSON(w, http.StatusInternalServerError, map[string]string{"error": err.Error()})
		return
	}
	writeJSON(w, http.StatusOK, map[string]any{"ok": true})
}

func (s *Server) handleExtDisplayStream(w http.ResponseWriter, r *http.Request) {
	flusher, ok := w.(http.Flusher)
	if !ok {
		http.Error(w, "streaming unsupported", http.StatusInternalServerError)
		return
	}

	w.Header().Set("Content-Type", "multipart/x-mixed-replace; boundary=frame")
	w.Header().Set("Cache-Control", "no-store, no-cache, must-revalidate")
	w.Header().Set("Pragma", "no-cache")
	w.Header().Set("Connection", "keep-alive")
	w.WriteHeader(http.StatusOK)

	ctx := r.Context()
	for {
		s.cfgMu.RLock()
		ed := s.cfg.ExtDisplay
		s.cfgMu.RUnlock()

		fps := ed.FPS
		if fps < 60 {
			fps = 60
		} else if fps > 144 {
			fps = 144
		}
		maxW := ed.MaxWidth
		if maxW < 640 {
			maxW = 1280
		}
		qual := ed.Quality
		if qual < 35 || qual > 95 {
			qual = 72
		}

		frameStart := time.Now()
		mon, found := extdisplay.PickMonitor(ed.MonitorIndex)
		if found {
			if jpg, err := extdisplay.CaptureMonitorJPEG(mon, maxW, qual); err == nil && len(jpg) > 0 {
				hdr := fmt.Sprintf("--frame\r\nContent-Type: image/jpeg\r\nContent-Length: %d\r\n\r\n", len(jpg))
				if _, err := w.Write([]byte(hdr)); err != nil {
					return
				}
				if _, err := w.Write(jpg); err != nil {
					return
				}
				if _, err := w.Write([]byte("\r\n")); err != nil {
					return
				}
				flusher.Flush()
			}
		}

		frameBudget := time.Second / time.Duration(fps)
		elapsed := time.Since(frameStart)
		wait := frameBudget - elapsed
		if wait > time.Millisecond {
			select {
			case <-ctx.Done():
				return
			case <-time.After(wait):
			}
		} else {
			select {
			case <-ctx.Done():
				return
			default:
			}
		}
	}
}

func (s *Server) handleExtDisplayInput(w http.ResponseWriter, r *http.Request) {
	s.cfgMu.RLock()
	ed := s.cfg.ExtDisplay
	s.cfgMu.RUnlock()
	if !ed.TouchEnabled {
		writeJSON(w, http.StatusOK, map[string]any{"ok": false, "reason": "touch disabled"})
		return
	}
	var ev extdisplay.InputEvent
	if err := json.NewDecoder(http.MaxBytesReader(w, r.Body, 4096)).Decode(&ev); err != nil {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": "invalid input payload"})
		return
	}
	mon, ok := extdisplay.PickMonitor(ed.MonitorIndex)
	if !ok {
		writeJSON(w, http.StatusNotFound, map[string]string{"error": "no monitor"})
		return
	}
	extdisplay.InjectInput(mon, ev)
	writeJSON(w, http.StatusOK, map[string]any{"ok": true})
}
