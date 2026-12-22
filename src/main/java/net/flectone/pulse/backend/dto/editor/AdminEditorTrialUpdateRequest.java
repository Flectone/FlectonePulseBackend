package net.flectone.pulse.backend.dto.editor;

public record AdminEditorTrialUpdateRequest(
        Integer usedApplies,
        Integer maxApplies,
        Boolean valid
) {
}
