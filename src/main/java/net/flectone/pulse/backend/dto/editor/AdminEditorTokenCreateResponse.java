package net.flectone.pulse.backend.dto.editor;

public record AdminEditorTokenCreateResponse(
        String token,
        AdminEditorTokenDTO metadata
) {
}
