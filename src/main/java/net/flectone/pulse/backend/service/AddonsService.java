package net.flectone.pulse.backend.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.flectone.pulse.backend.dto.AddonDTO;
import net.flectone.pulse.backend.dto.AddonDescription;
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
        String author = normalizeString(addon.getAuthor());
        String avatar = normalizeString(addon.getAvatarUrl());
        String projectUrl = normalizeString(addon.getProjectUrl());

        return new AddonDTO(
                addon.getName(),
                author,
                avatar,
                new AddonDescription(addon.getDescriptionRu(), addon.getDescriptionEn()),
                projectUrl
        );
    }

    private String normalizeString(String value) {
        if (value != null && value.isBlank()) {
            return null;
        }

        return value;
    }

}
