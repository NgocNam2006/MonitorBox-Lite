//go:build !windows

package media

import "context"

type noopController struct{}

func NewController() Controller {
	return &noopController{}
}

func (n *noopController) Snapshot(_ context.Context) State {
	return State{Volume: -1}
}

func (n *noopController) Execute(_ context.Context, _ Command) error {
	return nil
}
