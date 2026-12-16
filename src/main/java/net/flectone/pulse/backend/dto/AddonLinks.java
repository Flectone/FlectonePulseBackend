package net.flectone.pulse.backend.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record AddonLinks(String github, String modrinth) {
}
