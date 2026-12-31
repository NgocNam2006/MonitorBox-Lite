//go:build !windows

package server

import "context"

func readWindowsClipboard() string { return "" }
func writeWindowsClipboard(_ string) error { return nil }
func listWindowsAppAudioSessions(_ context.Context) []AppAudioSession { return nil }
func setWindowsAppAudioVolume(_ int, _ int, _ *bool) error { return nil }
