package main

/*
#include <stdlib.h>
*/
import "C"

import (
	"context"
	"errors"
	"fmt"
	"io"
	"encoding/json"
	"os"
	"path/filepath"
	"regexp"
	"strings"
	"sync"
	"sync/atomic"
	"time"
	"unsafe"

	"github.com/modelcontextprotocol/go-sdk/mcp"
	tunnelclient "github.com/openai/tunnel-client"
)

var (
	stateMu     sync.Mutex
	activeCancel context.CancelFunc
	activeDone   chan struct{}
	lastError    string
	tunnelState  int32 // 0 stopped, 1 starting, 2 ready, -1 failed
)

var (
	tunnelIDPattern = regexp.MustCompile("^[A-Za-z0-9][A-Za-z0-9_-]{7,127}$")
	revisionPattern = regexp.MustCompile("^[0-9a-fA-F]{40}$")
)

func validTunnelConfig(tunnelID, apiKey, sourceRevision string) bool {
	return tunnelIDPattern.MatchString(tunnelID) &&
		len(apiKey) >= 16 && len(apiKey) <= 512 &&
		revisionPattern.MatchString(sourceRevision)
}

//export FridayTunnelStart
func FridayTunnelStart(tunnelIDValue *C.char, apiKeyValue *C.char, sourceRevisionValue *C.char, snapshotPathValue *C.char) C.int {
	tunnelID := strings.TrimSpace(C.GoString(tunnelIDValue))
	apiKey := strings.TrimSpace(C.GoString(apiKeyValue))
	sourceRevision := strings.ToLower(strings.TrimSpace(C.GoString(sourceRevisionValue)))
	snapshotPath := strings.TrimSpace(C.GoString(snapshotPathValue))
	if !validTunnelConfig(tunnelID, apiKey, sourceRevision) || !filepath.IsAbs(snapshotPath) || len(snapshotPath) > 1024 {
		return 1
	}

	stateMu.Lock()
	if activeCancel != nil {
		stateMu.Unlock()
		return 2
	}
	ctx, cancel := context.WithCancel(context.Background())
	done := make(chan struct{})
	activeCancel = cancel
	activeDone = done
	lastError = ""
	atomic.StoreInt32(&tunnelState, 1)
	stateMu.Unlock()

	go runTunnel(ctx, cancel, done, tunnelID, apiKey, sourceRevision, snapshotPath)
	return 0
}

//export FridayTunnelStatus
func FridayTunnelStatus() C.int {
	return C.int(atomic.LoadInt32(&tunnelState))
}

//export FridayTunnelLastError
func FridayTunnelLastError() *C.char {
	stateMu.Lock()
	value := lastError
	stateMu.Unlock()
	return C.CString(value)
}

//export FridayTunnelFreeString
func FridayTunnelFreeString(value *C.char) {
	C.free(unsafe.Pointer(value))
}

//export FridayTunnelStop
func FridayTunnelStop() C.int {
	stateMu.Lock()
	cancel := activeCancel
	done := activeDone
	stateMu.Unlock()
	if cancel == nil || done == nil {
		return 0
	}
	cancel()
	select {
	case <-done:
		return 0
	case <-time.After(8 * time.Second):
		return 1
	}
}

func runTunnel(
	ctx context.Context,
	cancel context.CancelFunc,
	done chan struct{},
	tunnelID string,
	apiKey string,
	sourceRevision string,
	snapshotPath string,
) {
	var client *tunnelclient.Client
	var stopServer context.CancelFunc
	defer func() {
		if ctx.Err() != nil {
			atomic.StoreInt32(&tunnelState, 0)
		}
		if stopServer != nil {
			stopServer()
		}
		if client != nil {
			stopCtx, stopCancel := context.WithTimeout(context.Background(), 5*time.Second)
			_ = client.Stop(stopCtx)
			stopCancel()
		}
		cancel()
		stateMu.Lock()
		if activeDone == done {
			activeCancel = nil
			activeDone = nil
		}
		close(done)
		stateMu.Unlock()
	}()

	server := mcp.NewServer(&mcp.Implementation{
		Name:    "friday-android",
		Version: "0.1.0",
	}, nil)
	mcp.AddTool(server, &mcp.Tool{
		Name:        "friday_bridge_health",
		Description: "Verify that Friday's Android-hosted MCP bridge is connected. Returns only bridge readiness and the packaged app source revision.",
	}, func(_ context.Context, _ *mcp.CallToolRequest, _ map[string]any) (*mcp.CallToolResult, map[string]string, error) {
		text := fmt.Sprintf("Friday Android MCP bridge ready; source_revision=%s", sourceRevision)
		return &mcp.CallToolResult{
			Content: []mcp.Content{&mcp.TextContent{Text: text}},
		}, map[string]string{"source_revision": sourceRevision}, nil
	})

	mcp.AddTool(server, &mcp.Tool{
		Name: "friday_inspection_snapshot",
		Description: "Read Friday's current privacy-minimised Android operational snapshot. Includes only app/build identity, coarse subsystem readiness, resource availability and closed-enum lifecycle diagnostics. Never includes conversations, transcripts, screen content, personal files, memory or credentials.",
	}, func(_ context.Context, _ *mcp.CallToolRequest, _ map[string]any) (*mcp.CallToolResult, map[string]string, error) {
		payload, err := os.ReadFile(snapshotPath)
		if err != nil {
			return nil, nil, fmt.Errorf("Friday inspection snapshot unavailable: %w", err)
		}
		encoded, freshness, err := buildInspectionSnapshotResponse(payload, sourceRevision, time.Now())
		if err != nil {
			return nil, nil, err
		}
		return &mcp.CallToolResult{
			Content: []mcp.Content{&mcp.TextContent{Text: string(encoded)}},
		}, map[string]string{"snapshot_freshness": snapshot["bridge_snapshot_freshness"].(string)}, nil
	})

	serverTransport, clientTransport := mcp.NewInMemoryTransports()
	serverCtx, stop := context.WithCancel(ctx)
	stopServer = stop
	serverDone := make(chan error, 1)
	go func() {
		serverDone <- server.Run(serverCtx, serverTransport)
	}()

	client, err := tunnelclient.New(tunnelclient.Config{
		TunnelID: tunnelID,
		APIKey:   apiKey,
		LogWriter: io.Discard,
	}, clientTransport)
	if err != nil {
		setFailure(err, apiKey)
		return
	}
	if err := client.Start(ctx); err != nil {
		setFailure(err, apiKey)
		return
	}
	if err := client.WaitUntilReady(ctx); err != nil {
		if !errors.Is(err, context.Canceled) {
			setFailure(err, apiKey)
		}
		return
	}
	atomic.StoreInt32(&tunnelState, 2)

	select {
	case <-ctx.Done():
		atomic.StoreInt32(&tunnelState, 0)
	case <-client.Done():
		if ctx.Err() != nil {
			atomic.StoreInt32(&tunnelState, 0)
		} else {
			setFailure(errors.New("OpenAI tunnel client stopped unexpectedly"), apiKey)
		}
	case err := <-serverDone:
		if ctx.Err() != nil || errors.Is(err, context.Canceled) {
			atomic.StoreInt32(&tunnelState, 0)
		} else if err != nil {
			setFailure(fmt.Errorf("Friday MCP server stopped: %w", err), apiKey)
		} else {
			setFailure(errors.New("Friday MCP server stopped unexpectedly"), apiKey)
		}
	}
}


func buildInspectionSnapshotResponse(payload []byte, sourceRevision string, now time.Time) ([]byte, string, error) {
	if len(payload) == 0 || len(payload) > 64*1024 {
		return nil, "", errors.New("Friday inspection snapshot is empty or exceeds the 64 KiB limit")
	}
	var snapshot map[string]any
	if err := json.Unmarshal(payload, &snapshot); err != nil {
		return nil, "", errors.New("Friday inspection snapshot is not valid JSON")
	}
	if snapshot["schema"] != "friday-live-inspection-v1" ||
		snapshot["source_revision"] != sourceRevision {
		return nil, "", errors.New("Friday inspection snapshot schema or source revision does not match this running build")
	}
	privacy, ok := snapshot["privacy"].(map[string]any)
	if !ok || privacy["conversation_content_included"] != false ||
		privacy["transcripts_or_audio_included"] != false ||
		privacy["screen_or_notification_content_included"] != false ||
		privacy["personal_files_or_memory_included"] != false ||
		privacy["credentials_or_tokens_included"] != false ||
		privacy["raw_events_or_failure_messages_included"] != false {
		return nil, "", errors.New("Friday inspection snapshot failed its privacy contract")
	}
	capturedAt, ok := snapshot["captured_at_epoch_ms"].(float64)
	if !ok || capturedAt <= 0 {
		return nil, "", errors.New("Friday inspection snapshot has no valid capture timestamp")
	}
	age := now.UnixMilli() - int64(capturedAt)
	if age < -60_000 {
		return nil, "", errors.New("Friday inspection snapshot timestamp is in the future")
	}
	freshness := "fresh"
	if age > 60_000 {
		freshness = "stale"
	}
	snapshot["bridge_snapshot_age_ms"] = max(int64(0), age)
	snapshot["bridge_snapshot_freshness"] = freshness
	encoded, err := json.Marshal(snapshot)
	if err != nil {
		return nil, "", errors.New("Friday inspection snapshot could not be encoded")
	}
	return encoded, freshness, nil
}

func setFailure(err error, apiKey string) {
	message := strings.ReplaceAll(err.Error(), apiKey, "[redacted]")
	stateMu.Lock()
	lastError = message
	stateMu.Unlock()
	atomic.StoreInt32(&tunnelState, -1)
}

func main() {}
