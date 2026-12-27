package com.zaalima.orchestrator.core;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

public final class TokenVerifier {
    private final byte[] expected;

    public TokenVerifier(String token) {
        if (token == null || token.isBlank()) throw new IllegalArgumentException("AGENT_TOKEN must be set");
        this.expected = token.getBytes(StandardCharsets.UTF_8);
    }

    public boolean matches(String candidate) {
        return candidate != null && MessageDigest.isEqual(expected, candidate.getBytes(StandardCharsets.UTF_8));
    }
}
