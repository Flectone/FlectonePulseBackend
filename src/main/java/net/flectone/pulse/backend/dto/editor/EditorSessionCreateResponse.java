package net.flectone.pulse.backend.dto.editor;

import java.time.Instant;

public record EditorSessionCreateResponse(
        String sessionId,
        String url,
        String authMode,
        Integer trialRemaining,
        Integer trialLimit,
        Instant expiresAt
) {
}
