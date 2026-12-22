package net.flectone.pulse.backend.dto.editor;

import java.util.List;

public record EditorApplyResponse(
        String applyCode,
        List<EditorPatchOperation> operations,
        String authMode,
        Integer trialRemaining,
        Integer trialLimit
) {
}
