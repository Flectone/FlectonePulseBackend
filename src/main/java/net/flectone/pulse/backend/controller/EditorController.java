package net.flectone.pulse.backend.controller;

import lombok.RequiredArgsConstructor;
import net.flectone.pulse.backend.dto.editor.*;
import net.flectone.pulse.backend.service.EditorService;
import net.flectone.pulse.backend.util.HttpUtils;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/pulse/editor")
@RequiredArgsConstructor
public class EditorController {

    private static final String BEARER_PREFIX = "Bearer ";

    private final EditorService editorService;
    private final HttpUtils httpUtils;

    @PostMapping("/sessions")
    @ResponseStatus(HttpStatus.CREATED)
    public EditorSessionCreateResponse createSession(@RequestHeader(value = "Authorization", required = false) String authorization,
                                                     @RequestBody EditorSessionCreateRequest request) {
        return editorService.createSession(request, extractBearerToken(authorization), httpUtils.getClientIpAddressIfServletRequestExist());
    }

    @GetMapping("/sessions/{sessionId}")
    @ResponseStatus(HttpStatus.OK)
    public EditorSessionResponse getSession(@PathVariable String sessionId) {
        return editorService.getSession(sessionId);
    }

    @PostMapping("/sessions/{sessionId}/heartbeat")
    @ResponseStatus(HttpStatus.OK)
    public EditorSessionHeartbeatResponse heartbeat(@PathVariable String sessionId,
                                                    @RequestHeader(value = "X-Patch-Secret", required = false) String patchSecret) {
        return editorService.touchSession(sessionId, patchSecret);
    }

    @PostMapping("/sessions/{sessionId}/patch")
    @ResponseStatus(HttpStatus.CREATED)
    public EditorPatchCreateResponse createPatch(@PathVariable String sessionId,
                                                 @RequestHeader(value = "X-Patch-Secret", required = false) String patchSecret,
                                                 @RequestBody EditorPatchCreateRequest request) {
        return editorService.createPatch(sessionId, patchSecret, request);
    }

    @PostMapping("/apply/{code}")
    @ResponseStatus(HttpStatus.OK)
    public EditorApplyResponse applyPatch(@PathVariable String code,
                                          @RequestHeader(value = "Authorization", required = false) String authorization,
                                          @RequestBody EditorApplyRequest request) {
        return editorService.applyPatch(code, request, extractBearerToken(authorization), httpUtils.getClientIpAddressIfServletRequestExist());
    }

    private String extractBearerToken(String authorization) {
        if (authorization == null || authorization.isBlank()) {
            return null;
        }

        String trimmed = authorization.trim();
        if (trimmed.regionMatches(true, 0, BEARER_PREFIX, 0, BEARER_PREFIX.length())) {
            return trimmed.substring(BEARER_PREFIX.length()).trim();
        }

        return trimmed;
    }

}
