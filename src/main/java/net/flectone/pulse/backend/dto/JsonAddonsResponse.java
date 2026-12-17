package net.flectone.pulse.backend.dto;

import java.util.List;

public record JsonAddonsResponse(
        int page,
        int size,
        long totalElements,
        int totalPages,
        List<AddonDTO> addons
) {
}
