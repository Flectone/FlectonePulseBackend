package net.flectone.pulse.backend.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.flectone.pulse.backend.dto.AddonDTO;
import net.flectone.pulse.backend.dto.AddonDescription;
import net.flectone.pulse.backend.dto.JsonAddonsResponse;
import net.flectone.pulse.backend.model.Addon;
import net.flectone.pulse.backend.repository.AddonsRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class AddonsService {

    private static final int MIN_SIZE = 1;
    private static final int MAX_SIZE = 50;

    private final AddonsRepository addonsRepository;

    public JsonAddonsResponse getAddons(int page, int size, String search, boolean random) {
        int safePage = random ? 0 : Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, MIN_SIZE), MAX_SIZE);
        Pageable pageable = PageRequest.of(safePage, safeSize);

        Page<Addon> addonsPage = random
                ? addonsRepository.findRandom(pageable)
                : (search == null || search.isBlank())
                        ? addonsRepository.findAllByOrderByIdAsc(pageable)
                        : addonsRepository.searchAll(search.trim(), pageable);

        List<AddonDTO> addons = addonsPage.getContent().stream()
                .map(this::toDto)
                .toList();

        return new JsonAddonsResponse(
                addonsPage.getNumber(),
                addonsPage.getSize(),
                addonsPage.getTotalElements(),
                addonsPage.getTotalPages(),
                addons
        );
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
