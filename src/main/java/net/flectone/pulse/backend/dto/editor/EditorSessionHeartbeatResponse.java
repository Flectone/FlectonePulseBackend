package net.flectone.pulse.backend.dto.editor;

import java.time.Instant;

public record EditorSessionHeartbeatResponse(
        String sessionId,
        Instant expiresAt
) {
}
