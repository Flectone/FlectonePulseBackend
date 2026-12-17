package net.flectone.pulse.backend.controller;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.flectone.pulse.backend.config.CacheConfig;
import net.flectone.pulse.backend.dto.JsonAddonsResponse;
import net.flectone.pulse.backend.service.AddonsService;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Slf4j
@RestController
@RequestMapping("/api/pulse/addons")
@RequiredArgsConstructor
public class JsonAddonsController {

    private final AddonsService addonsService;

    @Cacheable(
            value = CacheConfig.ADDONS_CACHE,
            key = "#page + ':' + #size + ':' + (#search == null ? '' : #search.trim().toLowerCase())",
            condition = "!#random"
    )
    @ResponseStatus(HttpStatus.OK)
    @GetMapping("/json")
    public JsonAddonsResponse getAddonsJson(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "8") int size,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "false") boolean random
    ) {
        return addonsService.getAddons(page, size, search, random);
    }

}
