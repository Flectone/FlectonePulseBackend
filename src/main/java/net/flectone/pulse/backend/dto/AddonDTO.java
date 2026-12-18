package net.flectone.pulse.backend.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record AddonDTO(
        String name,
        String author,
        String avatar,
        AddonDescription description,
        String projectUrl
) {
}
