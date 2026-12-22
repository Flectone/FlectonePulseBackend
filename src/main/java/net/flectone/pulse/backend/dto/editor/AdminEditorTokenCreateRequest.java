package net.flectone.pulse.backend.dto.editor;

import java.time.Instant;

public record AdminEditorTokenCreateRequest(
        String label,
        String discordUserId,
        Integer maxServers,
        Instant expiresAt,
        Integer validDays
) {
}
