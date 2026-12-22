package net.flectone.pulse.backend.dto.editor;

import java.util.List;

public record EditorPatchCreateRequest(
        List<EditorPatchOperation> operations
) {
}
