package webhook

import "testing"

func TestStoreNotificationsAndPush(t *testing.T) {
	st := NewStore()
	n := st.AddNotification(Notification{Title: "Hi", Message: "Hello"})
	if n.ID == "" || n.Level != "info" || n.DurationSec != 8 {
		t.Fatalf("unexpected defaults: %+v", n)
	}

	p := st.SetPush(PushValue{Key: "ci", Value: "PASS"})
	if p.Label != "ci" || p.Color == "" {
		t.Fatalf("unexpected push defaults: %+v", p)
	}

	pushes, notifs := st.Snapshot()
	if len(pushes) != 1 || len(notifs) != 1 {
		t.Fatalf("expected 1 push and 1 notif, got %d / %d", len(pushes), len(notifs))
	}
}
