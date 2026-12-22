package net.flectone.pulse.backend.dto.editor;

import java.time.Instant;

public record EditorPatchCreateResponse(
        String applyCode,
        String command,
        Instant expiresAt
) {
}
