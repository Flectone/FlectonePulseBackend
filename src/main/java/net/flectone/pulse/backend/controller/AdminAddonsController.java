package net.flectone.pulse.backend.controller;

import lombok.RequiredArgsConstructor;
import net.flectone.pulse.backend.dto.AdminAddonDTO;
import net.flectone.pulse.backend.dto.AdminAddonRequest;
import net.flectone.pulse.backend.dto.AdminAddonValidRequest;
import net.flectone.pulse.backend.service.AddonsService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;

@RestController
@RequestMapping("/api/pulse/addons/admin")
@RequiredArgsConstructor
public class AdminAddonsController {

    private static final String TOKEN_HEADER = "X-Admin-Token";

    private final AddonsService addonsService;

    @Value("${addons.admin-token:}")
    private String adminToken;

    @GetMapping
    @ResponseStatus(HttpStatus.OK)
    public List<AdminAddonDTO> listAddons(@RequestHeader(value = TOKEN_HEADER, required = false) String token) {
        verifyToken(token);
        return addonsService.getAllAddonsForAdmin();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AdminAddonDTO createAddon(
            @RequestHeader(value = TOKEN_HEADER, required = false) String token,
            @RequestBody AdminAddonRequest request
    ) {
        verifyToken(token);
        return addonsService.createAddon(request);
    }

    @PutMapping("/{id}")
    @ResponseStatus(HttpStatus.OK)
    public AdminAddonDTO updateAddon(
            @RequestHeader(value = TOKEN_HEADER, required = false) String token,
            @PathVariable Long id,
            @RequestBody AdminAddonRequest request
    ) {
        verifyToken(token);
        return addonsService.updateAddon(id, request);
    }

    @PatchMapping("/{id}/valid")
    @ResponseStatus(HttpStatus.OK)
    public AdminAddonDTO setValid(
            @RequestHeader(value = TOKEN_HEADER, required = false) String token,
            @PathVariable Long id,
            @RequestBody AdminAddonValidRequest request
    ) {
        verifyToken(token);
        if (request == null) {
            throw new IllegalArgumentException("Request body is required");
        }
        return addonsService.setAddonValid(id, request.valid());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.OK)
    public AdminAddonDTO softDeleteAddon(
            @RequestHeader(value = TOKEN_HEADER, required = false) String token,
            @PathVariable Long id
    ) {
        verifyToken(token);
        return addonsService.setAddonValid(id, false);
    }

    void setAdminToken(String adminToken) {
        this.adminToken = adminToken;
    }

    private void verifyToken(String providedToken) {
        if (adminToken == null || adminToken.isBlank()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Admin token is not configured");
        }
        if (providedToken == null || !MessageDigest.isEqual(
                providedToken.getBytes(StandardCharsets.UTF_8),
                adminToken.getBytes(StandardCharsets.UTF_8)
        )) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid admin token");
        }
    }
}
