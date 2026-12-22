package net.flectone.pulse.backend.dto.editor;

import java.time.Instant;
import java.util.List;
import java.util.Map;

public record EditorSessionResponse(
        String sessionId,
        String patchSecret,
        String projectVersion,
        String serverCore,
        String serverVersion,
        String platform,
        String defaultLocale,
        List<String> plugins,
        String authMode,
        Integer trialRemaining,
        Integer trialLimit,
        Map<String, Object> bundle,
        Instant expiresAt
) {
}
