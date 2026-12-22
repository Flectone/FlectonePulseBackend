package net.flectone.pulse.backend.dto.editor;

public record EditorPatchOperation(
        String file,
        String op,
        String path,
        Object value
) {
}
