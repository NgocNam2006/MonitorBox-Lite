package webhook

import (
	"fmt"
	"sync"
	"time"
)

type Notification struct {
	ID          string `json:"id"`
	Title       string `json:"title"`
	Message     string `json:"message"`
	Level       string `json:"level"`       // info | warn | error
	DurationSec int    `json:"durationSec"` // default 8
	CreatedAt   int64  `json:"createdAt"`
}

type PushValue struct {
	Key       string `json:"key"`
	Label     string `json:"label"`
	Value     string `json:"value"`
	Color     string `json:"color"`
	UpdatedAt int64  `json:"updatedAt"`
}

type Store struct {
	mu            sync.RWMutex
	pushes        map[string]PushValue
	notifications []Notification
	maxNotify     int
}

func NewStore() *Store {
	return &Store{
		pushes:    make(map[string]PushValue),
		maxNotify: 20,
	}
}

func (s *Store) AddNotification(n Notification) Notification {
	now := time.Now().UnixMilli()
	if n.ID == "" {
		n.ID = fmt.Sprintf("n-%d", now)
	}
	if n.Level == "" {
		n.Level = "info"
	}
	if n.DurationSec <= 0 || n.DurationSec > 60 {
		n.DurationSec = 8
	}
	n.CreatedAt = now

	s.mu.Lock()
	defer s.mu.Unlock()
	s.notifications = append([]Notification{n}, s.notifications...)
	if len(s.notifications) > s.maxNotify {
		s.notifications = s.notifications[:s.maxNotify]
	}
	return n
}

func (s *Store) SetPush(p PushValue) PushValue {
	p.UpdatedAt = time.Now().UnixMilli()
	if p.Label == "" {
		p.Label = p.Key
	}
	if p.Color == "" {
		p.Color = "#38bdf8"
	}
	s.mu.Lock()
	defer s.mu.Unlock()
	s.pushes[p.Key] = p
	return p
}

func (s *Store) ClearPushes() {
	s.mu.Lock()
	s.pushes = make(map[string]PushValue)
	s.mu.Unlock()
}

func (s *Store) Snapshot() ([]PushValue, []Notification) {
	s.mu.RLock()
	defer s.mu.RUnlock()
	pushes := make([]PushValue, 0, len(s.pushes))
	for _, v := range s.pushes {
		pushes = append(pushes, v)
	}
	notifs := make([]Notification, len(s.notifications))
	copy(notifs, s.notifications)
	return pushes, notifs
}
