package net.flectone.pulse.backend.dto.editor;

import java.time.Instant;

public record AdminEditorTokenUpdateRequest(
        String label,
        String discordUserId,
        Integer maxServers,
        Instant expiresAt,
        Boolean clearExpiration,
        Boolean valid
) {
}
