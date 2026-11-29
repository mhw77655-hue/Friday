package main

import "testing"

func TestValidTunnelConfigAcceptsProviderIdentifiersAndExactSourceRevision(t *testing.T) {
	revision := "0123456789abcdef0123456789abcdef01234567"
	for _, tunnelID := range []string{
		"tunnel_0123456789abcdef0123456789abcdef",
		"12345678-1234-1234-1234-123456789abc",
	} {
		if !validTunnelConfig(tunnelID, "sk-test-placeholder-key", revision) {
			t.Fatalf("expected valid tunnel configuration for %q", tunnelID)
		}
	}
}

func TestValidTunnelConfigRejectsMalformedOrUnboundedInputs(t *testing.T) {
	revision := "0123456789abcdef0123456789abcdef01234567"
	cases := []struct {
		name, tunnelID, apiKey, sourceRevision string
	}{
		{name: "empty tunnel ID", tunnelID: "", apiKey: "sk-test-placeholder-key", sourceRevision: revision},
		{name: "path-like tunnel ID", tunnelID: "../tunnel", apiKey: "sk-test-placeholder-key", sourceRevision: revision},
		{name: "short API key", tunnelID: "tunnel_0123456789abcdef", apiKey: "short", sourceRevision: revision},
		{name: "oversized API key", tunnelID: "tunnel_0123456789abcdef", apiKey: string(make([]byte, 513)), sourceRevision: revision},
		{name: "non-hex source revision", tunnelID: "tunnel_0123456789abcdef", apiKey: "sk-test-placeholder-key", sourceRevision: "z" + revision[1:]},
		{name: "short source revision", tunnelID: "tunnel_0123456789abcdef", apiKey: "sk-test-placeholder-key", sourceRevision: revision[:39]},
	}
	for _, tc := range cases {
		t.Run(tc.name, func(t *testing.T) {
			if validTunnelConfig(tc.tunnelID, tc.apiKey, tc.sourceRevision) {
				t.Fatal("expected configuration to be rejected")
			}
		})
	}
}
