package net.flectone.pulse.backend.controller;

import lombok.RequiredArgsConstructor;
import net.flectone.pulse.backend.config.EditorProperties;
import net.flectone.pulse.backend.dto.editor.*;
import net.flectone.pulse.backend.service.EditorService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;

@RestController
@RequestMapping("/api/pulse/editor/admin")
@RequiredArgsConstructor
public class AdminEditorController {

    private static final String TOKEN_HEADER = "X-Admin-Token";

    private final EditorService editorService;
    private final EditorProperties editorProperties;

    @GetMapping("/tokens")
    @ResponseStatus(HttpStatus.OK)
    public List<AdminEditorTokenDTO> listTokens(@RequestHeader(value = TOKEN_HEADER, required = false) String adminToken,
                                                @RequestParam(required = false) String discordUserId) {
        verifyAdminToken(adminToken);
        return editorService.listTokens(discordUserId);
    }

    @PostMapping("/tokens")
    @ResponseStatus(HttpStatus.CREATED)
    public AdminEditorTokenCreateResponse createToken(@RequestHeader(value = TOKEN_HEADER, required = false) String adminToken,
                                                      @RequestBody(required = false) AdminEditorTokenCreateRequest request) {
        verifyAdminToken(adminToken);
        return editorService.createToken(request);
    }

    @PatchMapping("/tokens/{id}")
    @ResponseStatus(HttpStatus.OK)
    public AdminEditorTokenDTO updateToken(@RequestHeader(value = TOKEN_HEADER, required = false) String adminToken,
                                           @PathVariable Long id,
                                           @RequestBody AdminEditorTokenUpdateRequest request) {
        verifyAdminToken(adminToken);
        return editorService.updateToken(id, request);
    }

    @PatchMapping("/tokens/{id}/valid")
    @ResponseStatus(HttpStatus.OK)
    public AdminEditorTokenDTO setTokenValid(@RequestHeader(value = TOKEN_HEADER, required = false) String adminToken,
                                             @PathVariable Long id,
                                             @RequestBody AdminEditorTokenValidRequest request) {
        verifyAdminToken(adminToken);

        if (request == null) {
            throw new IllegalArgumentException("Request body is required");
        }

        return editorService.setTokenValid(id, request.valid());
    }

    @GetMapping("/trials")
    @ResponseStatus(HttpStatus.OK)
    public List<AdminEditorTrialDTO> listTrials(@RequestHeader(value = TOKEN_HEADER, required = false) String adminToken) {
        verifyAdminToken(adminToken);
        return editorService.listTrials();
    }

    @PatchMapping("/trials/{id}")
    @ResponseStatus(HttpStatus.OK)
    public AdminEditorTrialDTO updateTrial(@RequestHeader(value = TOKEN_HEADER, required = false) String adminToken,
                                           @PathVariable Long id,
                                           @RequestBody AdminEditorTrialUpdateRequest request) {
        verifyAdminToken(adminToken);
        return editorService.updateTrial(id, request);
    }

    private void verifyAdminToken(String providedToken) {
        String configured = editorProperties.getAdminToken();
        if (configured == null || configured.isBlank()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Editor admin token is not configured");
        }

        if (providedToken == null || !MessageDigest.isEqual(providedToken.getBytes(StandardCharsets.UTF_8), configured.getBytes(StandardCharsets.UTF_8))) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid admin token");
        }
    }

}
