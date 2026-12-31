package server

import (
	"encoding/json"
	"fmt"
	"io"
	"net/http"
	"os"
	"os/exec"
	"path/filepath"
	"runtime"
	"strings"
	"time"

	"github.com/NgocNam2006/MonitorBox-Lite/agent-windows/internal/desktop"
)

const githubRepo = "NgocNam2006/MonitorBox-Lite"

type otaReleaseInfo struct {
	CurrentVersion string `json:"currentVersion"`
	LatestVersion  string `json:"latestVersion"`
	HasUpdate      bool   `json:"hasUpdate"`
	Title          string `json:"title"`
	NotesMarkdown  string `json:"notesMarkdown"`
	ExeURL         string `json:"exeUrl"`
	ApkURL         string `json:"apkUrl"`
	PublishedAt    string `json:"publishedAt"`
}

func normalizeVer(v string) string {
	return strings.TrimPrefix(strings.TrimSpace(strings.ToLower(v)), "v")
}

func (s *Server) handleLocalOTACheck(w http.ResponseWriter, _ *http.Request) {
	client := &http.Client{Timeout: 10 * time.Second}
	req, _ := http.NewRequest("GET", "https://api.github.com/repos/"+githubRepo+"/releases/latest", nil)
	req.Header.Set("Accept", "application/vnd.github+json")
	req.Header.Set("User-Agent", "MonitorBox-Lite/"+s.version)

	resp, err := client.Do(req)
	if err != nil {
		writeJSON(w, http.StatusBadGateway, map[string]string{"error": "Không kết nối được GitHub: " + err.Error()})
		return
	}
	defer resp.Body.Close()
	if resp.StatusCode != http.StatusOK {
		writeJSON(w, http.StatusBadGateway, map[string]string{"error": fmt.Sprintf("GitHub trả về mã %d", resp.StatusCode)})
		return
	}

	var rel struct {
		TagName     string `json:"tag_name"`
		Name        string `json:"name"`
		Body        string `json:"body"`
		PublishedAt string `json:"published_at"`
		Assets      []struct {
			Name               string `json:"name"`
			BrowserDownloadURL string `json:"browser_download_url"`
		} `json:"assets"`
	}
	if err := json.NewDecoder(resp.Body).Decode(&rel); err != nil {
		writeJSON(w, http.StatusInternalServerError, map[string]string{"error": err.Error()})
		return
	}

	var exeURL, apkURL string
	for _, a := range rel.Assets {
		low := strings.ToLower(a.Name)
		if strings.HasSuffix(low, ".exe") && !strings.Contains(low, "setup") {
			exeURL = a.BrowserDownloadURL
		} else if strings.HasSuffix(low, ".apk") {
			apkURL = a.BrowserDownloadURL
		}
	}

	cur := normalizeVer(s.version)
	lat := normalizeVer(rel.TagName)
	hasUpd := lat != "" && cur != "" && lat != cur && !strings.HasPrefix(cur, "dev")

	writeJSON(w, http.StatusOK, otaReleaseInfo{
		CurrentVersion: s.version,
		LatestVersion:  rel.TagName,
		HasUpdate:      hasUpd,
		Title:          rel.Name,
		NotesMarkdown:  rel.Body,
		ExeURL:         exeURL,
		ApkURL:         apkURL,
		PublishedAt:    rel.PublishedAt,
	})
}

func (s *Server) handleLocalOTAApply(w http.ResponseWriter, r *http.Request) {
	if runtime.GOOS != "windows" {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": "Tự cập nhật trực tiếp chỉ hỗ trợ Windows"})
		return
	}
	var body struct {
		ExeURL string `json:"exeUrl"`
	}
	if err := json.NewDecoder(http.MaxBytesReader(w, r.Body, 4096)).Decode(&body); err != nil || !strings.HasPrefix(body.ExeURL, "https://github.com/") {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": "URL tải bản cập nhật không hợp lệ"})
		return
	}

	exePath, err := os.Executable()
	if err != nil {
		writeJSON(w, http.StatusInternalServerError, map[string]string{"error": err.Error()})
		return
	}
	newPath := exePath + ".new"

	client := &http.Client{Timeout: 120 * time.Second}
	req, _ := http.NewRequest("GET", body.ExeURL, nil)
	req.Header.Set("User-Agent", "MonitorBox-Lite/"+s.version)
	resp, err := client.Do(req)
	if err != nil {
		writeJSON(w, http.StatusBadGateway, map[string]string{"error": "Tải file thất bại: " + err.Error()})
		return
	}
	defer resp.Body.Close()
	if resp.StatusCode != http.StatusOK {
		writeJSON(w, http.StatusBadGateway, map[string]string{"error": fmt.Sprintf("Lỗi tải file (HTTP %d)", resp.StatusCode)})
		return
	}

	out, err := os.Create(newPath)
	if err != nil {
		writeJSON(w, http.StatusInternalServerError, map[string]string{"error": err.Error()})
		return
	}
	if _, err := io.Copy(out, io.LimitReader(resp.Body, 80<<20)); err != nil {
		out.Close()
		os.Remove(newPath)
		writeJSON(w, http.StatusInternalServerError, map[string]string{"error": err.Error()})
		return
	}
	out.Close()

	// Write a tiny batch helper to swap the running .exe and relaunch cleanly
	batPath := filepath.Join(os.TempDir(), "monitorbox-ota-swap.bat")
	batContent := fmt.Sprintf("@echo off\r\nping 127.0.0.1 -n 3 >nul\r\nmove /Y \"%s\" \"%s\" >nul\r\nstart \"\" \"%s\"\r\ndel \"%%~f0\"\r\n", newPath, exePath, exePath)
	if err := os.WriteFile(batPath, []byte(batContent), 0o644); err != nil {
		writeJSON(w, http.StatusInternalServerError, map[string]string{"error": err.Error()})
		return
	}

	writeJSON(w, http.StatusOK, map[string]any{"ok": true, "message": "Đã tải xong! Đang khởi động lại phiên bản mới..."})

	go func() {
		time.Sleep(350 * time.Millisecond)
		cmd := exec.Command("cmd", "/C", batPath)
		desktop.HideCommandWindow(cmd)
		_ = cmd.Start()
		if s.onQuit != nil {
			s.onQuit()
		} else {
			os.Exit(0)
		}
	}()
}
