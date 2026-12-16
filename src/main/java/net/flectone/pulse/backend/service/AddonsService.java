package net.flectone.pulse.backend.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.flectone.pulse.backend.dto.AddonDTO;
import net.flectone.pulse.backend.dto.AddonDescription;
import net.flectone.pulse.backend.dto.AddonLinks;
import net.flectone.pulse.backend.dto.JsonAddonsResponse;
import net.flectone.pulse.backend.model.Addon;
import net.flectone.pulse.backend.repository.AddonsRepository;
import org.springframework.stereotype.Service;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class AddonsService {

    private final AddonsRepository addonsRepository;

    public JsonAddonsResponse getAddons() {
        List<AddonDTO> addons = addonsRepository.findAllByOrderByIdAsc().stream()
                .map(this::toDto)
                .toList();

        return new JsonAddonsResponse(addons);
    }

    private AddonDTO toDto(Addon addon) {
        String github = normalizeUrl(addon.getGithubUrl());
        String modrinth = normalizeUrl(addon.getModrinthUrl());

        return new AddonDTO(
                addon.getName(),
                new AddonDescription(addon.getDescriptionRu(), addon.getDescriptionEn()),
                new AddonLinks(github, modrinth)
        );
    }

    private String normalizeUrl(String url) {
        if (url != null && url.isBlank()) {
            return null;
        }

        return url;
    }

}
