package net.flectone.pulse.backend.dto.editor;

import java.time.Instant;

public record AdminEditorTrialDTO(
        Long id,
        String serverUuid,
        String firstIp,
        String lastIp,
        int usedApplies,
        int maxApplies,
        int remainingApplies,
        boolean valid,
        Instant createdAt,
        Instant lastUsedAt
) {
}
