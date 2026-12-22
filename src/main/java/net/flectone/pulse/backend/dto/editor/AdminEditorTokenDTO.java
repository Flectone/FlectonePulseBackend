package net.flectone.pulse.backend.dto.editor;

import java.time.Instant;
import java.util.List;

public record AdminEditorTokenDTO(
        Long id,
        String tokenPrefix,
        String label,
        String discordUserId,
        int maxServers,
        long boundServerCount,
        List<String> boundServers,
        boolean valid,
        boolean expired,
        Instant expiresAt,
        Instant createdAt,
        Instant lastUsedAt
) {
}
