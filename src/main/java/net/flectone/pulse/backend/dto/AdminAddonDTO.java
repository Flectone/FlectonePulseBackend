package net.flectone.pulse.backend.dto;

public record AdminAddonDTO(
        Long id,
        String name,
        String author,
        String avatarUrl,
        String descriptionRu,
        String descriptionEn,
        String projectUrl,
        boolean valid
) {
}
