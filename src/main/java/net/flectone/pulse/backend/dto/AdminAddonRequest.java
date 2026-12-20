package net.flectone.pulse.backend.dto;

public record AdminAddonRequest(
        String name,
        String author,
        String avatarUrl,
        String descriptionRu,
        String descriptionEn,
        String projectUrl,
        Boolean valid
) {
}
