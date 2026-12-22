package net.flectone.pulse.backend.service;

import net.flectone.pulse.backend.config.CacheConfig;
import net.flectone.pulse.backend.config.EditorProperties;
import net.flectone.pulse.backend.controller.AdminEditorController;
import net.flectone.pulse.backend.dto.editor.*;
import net.flectone.pulse.backend.exception.EditorApiException;
import net.flectone.pulse.backend.model.EditorToken;
import net.flectone.pulse.backend.model.EditorTokenServer;
import net.flectone.pulse.backend.model.EditorTrial;
import net.flectone.pulse.backend.repository.EditorTokenRepository;
import net.flectone.pulse.backend.repository.EditorTokenServerRepository;
import net.flectone.pulse.backend.repository.EditorTrialRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.cache.CacheManager;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class EditorServiceTest {

    private EditorTokenRepository tokenRepo;
    private EditorTokenServerRepository tokenServerRepo;
    private EditorTrialRepository trialRepo;
    private EditorProperties properties;
    private EditorService service;

    private final Map<Long, EditorToken> tokensById = new HashMap<>();
    private final Map<String, EditorToken> tokensByHash = new HashMap<>();
    private final List<EditorTokenServer> tokenServers = new ArrayList<>();
    private final Map<String, EditorTrial> trialsByServer = new HashMap<>();
    private final AtomicLong idSeq = new AtomicLong(1);

    @BeforeEach
    void setUp() {
        tokensById.clear();
        tokensByHash.clear();
        tokenServers.clear();
        trialsByServer.clear();
        idSeq.set(1);

        tokenRepo = mock(EditorTokenRepository.class);
        tokenServerRepo = mock(EditorTokenServerRepository.class);
        trialRepo = mock(EditorTrialRepository.class);

        when(tokenRepo.save(any(EditorToken.class))).thenAnswer(inv -> {
            EditorToken t = inv.getArgument(0);
            if (t.getId() == null) {
                t.setId(idSeq.getAndIncrement());
            }

            tokensById.put(t.getId(), t);
            tokensByHash.put(t.getTokenHash(), t);
            return t;
        });

        when(tokenRepo.findById(anyLong())).thenAnswer(inv -> Optional.ofNullable(tokensById.get(inv.getArgument(0))));
        when(tokenRepo.findByTokenHash(anyString())).thenAnswer(inv -> Optional.ofNullable(tokensByHash.get(inv.getArgument(0))));
        when(tokenRepo.findAllByOrderByIdDesc()).thenAnswer(inv -> new ArrayList<>(tokensById.values()));

        when(tokenServerRepo.save(any(EditorTokenServer.class))).thenAnswer(inv -> {
            EditorTokenServer s = inv.getArgument(0);
            if (s.getId() == null) {
                s.setId(idSeq.getAndIncrement());
                tokenServers.add(s);
            }

            return s;
        });

        when(tokenServerRepo.findByTokenIdAndServerUuid(anyLong(), anyString())).thenAnswer(inv -> {
            Long tid = inv.getArgument(0);
            String uuid = inv.getArgument(1);
            return tokenServers.stream().filter(s -> s.getTokenId().equals(tid) && s.getServerUuid().equals(uuid)).findFirst();
        });

        when(tokenServerRepo.countByTokenId(anyLong())).thenAnswer(inv -> {
            Long tid = inv.getArgument(0);
            return tokenServers.stream().filter(s -> s.getTokenId().equals(tid)).count();
        });

        when(tokenServerRepo.findAllByTokenIdOrderByLastSeenAtDesc(anyLong())).thenAnswer(inv -> {
            Long tid = inv.getArgument(0);
            return tokenServers.stream().filter(s -> s.getTokenId().equals(tid)).toList();
        });

        when(trialRepo.save(any(EditorTrial.class))).thenAnswer(inv -> {
            EditorTrial tr = inv.getArgument(0);
            if (tr.getId() == null) {
                tr.setId(idSeq.getAndIncrement());
            }

            trialsByServer.put(tr.getServerUuid(), tr);
            return tr;
        });

        when(trialRepo.findByServerUuid(anyString())).thenAnswer(inv -> Optional.ofNullable(trialsByServer.get(inv.getArgument(0))));
        when(trialRepo.countByFirstIp(anyString())).thenAnswer(inv -> {
            String ip = inv.getArgument(0);
            return trialsByServer.values().stream().filter(tr -> ip.equals(tr.getFirstIp())).count();
        });

        properties = new EditorProperties();
        properties.setTrialMaxApplies(3);
        properties.setWebBaseUrl("https://flectone.net");

        CacheManager cacheManager = new CacheConfig().cacheManager(properties);
        service = new EditorService(tokenRepo, tokenServerRepo, trialRepo, cacheManager, properties);
    }

    @Test
    void trialFlowCountsAppliesAndMarksInvalidWhenExhausted() {
        String serverUuid = "srv-trial-1";
        Map<String, Object> bundle = Map.of("config", Map.of("version", "1.9.0"));

        Instant t0 = Instant.parse("2026-06-01T12:00:00Z");
        service.setClock(Clock.fixed(t0, ZoneOffset.UTC));

        EditorSessionCreateRequest createReq = new EditorSessionCreateRequest(serverUuid, "1.9.0", "Paper", "1.21.4", "minecraft", "ru_ru", List.of("TAB"), bundle);
        EditorSessionCreateResponse session = service.createSession(createReq, null, "1.2.3.4");

        assertEquals("TRIAL", session.authMode());
        assertEquals(3, session.trialRemaining());
        assertEquals(3, session.trialLimit());
        assertTrue(session.url().startsWith("https://flectone.net/ru/pulse/editor?session="));
        assertFalse(session.url().contains("token"));

        EditorSessionResponse loaded = service.getSession(session.sessionId());
        assertEquals("TRIAL", loaded.authMode());
        assertEquals(3, loaded.trialRemaining());
        assertEquals(List.of("TAB"), loaded.plugins());
        assertNotNull(loaded.patchSecret());

        service.setClock(Clock.fixed(t0.plus(Duration.ofMinutes(20)), ZoneOffset.UTC));
        EditorSessionResponse reopened = service.getSession(session.sessionId());
        assertEquals(loaded.sessionId(), reopened.sessionId());
        assertEquals(t0.plus(Duration.ofMinutes(50)), reopened.expiresAt());

        service.setClock(Clock.fixed(t0.plus(Duration.ofMinutes(40)), ZoneOffset.UTC));
        EditorSessionHeartbeatResponse hb = service.touchSession(session.sessionId(), loaded.patchSecret());
        assertEquals(t0.plus(Duration.ofMinutes(70)), hb.expiresAt());

        EditorPatchCreateRequest patchReq = new EditorPatchCreateRequest(List.of(new EditorPatchOperation("config.yml", "replace", "/language/type", "en_us")));
        EditorApiException badSecret = assertThrows(EditorApiException.class, () -> service.createPatch(session.sessionId(), "wrong-secret", patchReq));
        assertEquals("INVALID_PATCH_SECRET", badSecret.getCode());

        for (int expectedRemaining : new int[]{2, 1, 0}) {
            EditorPatchCreateResponse patch = service.createPatch(session.sessionId(), loaded.patchSecret(), patchReq);
            assertEquals("/fp editor apply " + patch.applyCode(), patch.command());

            EditorApplyResponse applied = service.applyPatch(patch.applyCode(), new EditorApplyRequest(serverUuid), null, "1.2.3.4");
            assertEquals("TRIAL", applied.authMode());
            assertEquals(expectedRemaining, applied.trialRemaining());
        }

        EditorTrial trial = trialsByServer.get(serverUuid);
        assertNotNull(trial);
        assertFalse(trial.isValid());
        assertEquals(3, trial.getUsedApplies());

        EditorSessionCreateRequest retryReq = new EditorSessionCreateRequest(serverUuid, "1.9.0", "Paper", "1.21.4", "minecraft", "ru_ru", List.of(), bundle);
        EditorApiException exhausted = assertThrows(EditorApiException.class, () -> service.createSession(retryReq, null, "1.2.3.4"));
        assertEquals("TRIAL_EXHAUSTED", exhausted.getCode());
        assertEquals(HttpStatus.FORBIDDEN, exhausted.getStatus());
        assertEquals(0, exhausted.getTrialRemaining());
    }

    @Test
    void tokenFlowNeverLeaksTokenInUrlAndHandlesExpirationByFlippingValid() {
        Instant t0 = Instant.parse("2026-01-01T00:00:00Z");
        service.setClock(Clock.fixed(t0, ZoneOffset.UTC));

        AdminEditorTokenCreateResponse created = service.createToken(new AdminEditorTokenCreateRequest("TheFaser", "123456789", 1, t0.plus(Duration.ofDays(7)), null));
        assertTrue(created.token().startsWith("fp_"));
        assertTrue(created.metadata().valid());
        assertFalse(created.metadata().expired());

        Map<String, Object> bundle = Map.of("config", Map.of("version", "1.9.0"));
        EditorSessionCreateRequest req1 = new EditorSessionCreateRequest("srv-1", "1.9.0", "Paper", "1.21.4", "minecraft", "en_us", List.of(), bundle);
        EditorSessionCreateResponse session = service.createSession(req1, created.token(), "5.6.7.8");

        assertEquals("TOKEN", session.authMode());
        assertNull(session.trialRemaining());
        assertFalse(session.url().contains(created.token()));
        assertTrue(session.url().startsWith("https://flectone.net/en/pulse/editor?session="));

        EditorSessionCreateRequest req2 = new EditorSessionCreateRequest("srv-2", "1.9.0", "Paper", "1.21.4", "minecraft", "en_us", List.of(), bundle);
        EditorApiException serverLimit = assertThrows(EditorApiException.class, () -> service.createSession(req2, created.token(), "5.6.7.8"));
        assertEquals("TOKEN_SERVER_LIMIT", serverLimit.getCode());

        service.setClock(Clock.fixed(t0.plus(Duration.ofDays(8)), ZoneOffset.UTC));
        EditorApiException expired = assertThrows(EditorApiException.class, () -> service.createSession(req1, created.token(), "5.6.7.8"));
        assertEquals("TOKEN_EXPIRED", expired.getCode());
        assertFalse(tokensById.get(created.metadata().id()).isValid());
    }

    @Test
    void applyRejectsWrongServerAndDuplicateUse() {
        Map<String, Object> bundle = Map.of("config", Map.of("version", "1.9.0"));
        EditorSessionCreateRequest req = new EditorSessionCreateRequest("srv-owner", "1.9.0", "Paper", "1.21.4", "minecraft", "ru_ru", List.of(), bundle);
        EditorSessionCreateResponse session = service.createSession(req, null, "9.9.9.9");

        EditorSessionResponse loaded = service.getSession(session.sessionId());
        EditorPatchCreateRequest patchReq = new EditorPatchCreateRequest(List.of(new EditorPatchOperation("config.yml", "replace", "/language/type", "en_us")));
        EditorPatchCreateResponse patch = service.createPatch(session.sessionId(), loaded.patchSecret(), patchReq);

        EditorApiException mismatch = assertThrows(EditorApiException.class, () -> service.applyPatch(patch.applyCode(), new EditorApplyRequest("srv-other"), null, "9.9.9.9"));
        assertEquals("SERVER_MISMATCH", mismatch.getCode());

        service.applyPatch(patch.applyCode(), new EditorApplyRequest("srv-owner"), null, "9.9.9.9");

        EditorApiException reused = assertThrows(EditorApiException.class, () -> service.applyPatch(patch.applyCode(), new EditorApplyRequest("srv-owner"), null, "9.9.9.9"));
        assertEquals("APPLY_CODE_USED", reused.getCode());
    }

    @Test
    void adminControllerEnforcesAdminToken() {
        AdminEditorController controller = new AdminEditorController(service, properties);

        properties.setAdminToken("");
        ResponseStatusException unconfigured = assertThrows(ResponseStatusException.class, () -> controller.listTokens("any", null));
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, unconfigured.getStatusCode());

        properties.setAdminToken("secret-admin-key");
        ResponseStatusException unauthorized = assertThrows(ResponseStatusException.class, () -> controller.listTokens("wrong", null));
        assertEquals(HttpStatus.UNAUTHORIZED, unauthorized.getStatusCode());

        assertEquals(List.of(), controller.listTokens("secret-admin-key", null));
    }

}
