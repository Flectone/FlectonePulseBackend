package net.flectone.pulse.backend.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.flectone.pulse.backend.config.CacheConfig;
import net.flectone.pulse.backend.dto.AddonDTO;
import net.flectone.pulse.backend.dto.AddonDescription;
import net.flectone.pulse.backend.dto.AdminAddonDTO;
import net.flectone.pulse.backend.dto.AdminAddonRequest;
import net.flectone.pulse.backend.dto.JsonAddonsResponse;
import net.flectone.pulse.backend.model.Addon;
import net.flectone.pulse.backend.repository.AddonsRepository;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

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
                ? addonsRepository.findRandomValid(pageable)
                : (search == null || search.isBlank())
                        ? addonsRepository.findAllByValidTrueOrderByIdAsc(pageable)
                        : addonsRepository.searchValid(search.trim(), pageable);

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

    public List<AdminAddonDTO> getAllAddonsForAdmin() {
        return addonsRepository.findAllByOrderByIdDesc().stream()
                .map(this::toAdminDto)
                .toList();
    }

    @CacheEvict(value = CacheConfig.ADDONS_CACHE, allEntries = true)
    public AdminAddonDTO createAddon(AdminAddonRequest request) {
        Addon addon = new Addon();
        applyRequest(addon, request, true);
        Addon saved = addonsRepository.save(addon);
        log.info("Created addon id={} name='{}' valid={}", saved.getId(), saved.getName(), saved.isValid());
        return toAdminDto(saved);
    }

    @CacheEvict(value = CacheConfig.ADDONS_CACHE, allEntries = true)
    public AdminAddonDTO updateAddon(Long id, AdminAddonRequest request) {
        Addon addon = addonsRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Addon not found: " + id));
        applyRequest(addon, request, false);
        Addon saved = addonsRepository.save(addon);
        log.info("Updated addon id={} name='{}' valid={}", saved.getId(), saved.getName(), saved.isValid());
        return toAdminDto(saved);
    }

    @CacheEvict(value = CacheConfig.ADDONS_CACHE, allEntries = true)
    public AdminAddonDTO setAddonValid(Long id, boolean valid) {
        Addon addon = addonsRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Addon not found: " + id));
        addon.setValid(valid);
        Addon saved = addonsRepository.save(addon);
        log.info("Set addon id={} name='{}' valid={}", saved.getId(), saved.getName(), saved.isValid());
        return toAdminDto(saved);
    }

    private void applyRequest(Addon addon, AdminAddonRequest request, boolean isCreate) {
        if (request == null) {
            throw new IllegalArgumentException("Request body is required");
        }

        String name = requireNonBlank(request.name(), "name");
        String descriptionRu = requireNonBlank(request.descriptionRu(), "descriptionRu");
        String descriptionEn = requireNonBlank(request.descriptionEn(), "descriptionEn");

        addon.setName(name);
        addon.setDescriptionRu(descriptionRu);
        addon.setDescriptionEn(descriptionEn);
        addon.setAuthor(normalizeString(request.author()));
        addon.setAvatarUrl(normalizeString(request.avatarUrl()));
        addon.setProjectUrl(normalizeString(request.projectUrl()));

        if (request.valid() != null) {
            addon.setValid(request.valid());
        } else if (isCreate) {
            addon.setValid(true);
        }
    }

    private String requireNonBlank(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Field '" + fieldName + "' is required");
        }
        return value.trim();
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

    private AdminAddonDTO toAdminDto(Addon addon) {
        return new AdminAddonDTO(
                addon.getId(),
                addon.getName(),
                normalizeString(addon.getAuthor()),
                normalizeString(addon.getAvatarUrl()),
                addon.getDescriptionRu(),
                addon.getDescriptionEn(),
                normalizeString(addon.getProjectUrl()),
                addon.isValid()
        );
    }

    private String normalizeString(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }

        return value.trim();
    }

}
