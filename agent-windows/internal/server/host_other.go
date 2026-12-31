//go:build !windows

package server

import "os"

func readPCDisplayName() string {
	host, _ := os.Hostname()
	if host == "" {
		return "Windows PC"
	}
	return host
}
