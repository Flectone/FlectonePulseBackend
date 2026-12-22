package net.flectone.pulse.backend.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.flectone.pulse.backend.config.CacheConfig;
import net.flectone.pulse.backend.config.EditorProperties;
import net.flectone.pulse.backend.dto.editor.*;
import net.flectone.pulse.backend.exception.EditorApiException;
import net.flectone.pulse.backend.model.EditorToken;
import net.flectone.pulse.backend.model.EditorTokenServer;
import net.flectone.pulse.backend.model.EditorTrial;
import net.flectone.pulse.backend.repository.EditorTokenRepository;
import net.flectone.pulse.backend.repository.EditorTokenServerRepository;
import net.flectone.pulse.backend.repository.EditorTrialRepository;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

@Slf4j
@Service
@RequiredArgsConstructor
public class EditorService {

    public static final String AUTH_MODE_TOKEN = "TOKEN";
    public static final String AUTH_MODE_TRIAL = "TRIAL";

    private static final String TOKEN_PREFIX = "fp_";
    private static final String APPLY_CODE_ALPHABET = "abcdefghjkmnpqrstuvwxyz23456789";
    private static final int APPLY_CODE_LENGTH = 6;
    private static final int MAX_PATCH_OPERATIONS = 5_000;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final EditorTokenRepository tokenRepository;
    private final EditorTokenServerRepository tokenServerRepository;
    private final EditorTrialRepository trialRepository;
    private final CacheManager cacheManager;
    private final EditorProperties properties;
    private Clock clock = Clock.systemUTC();

    void setClock(Clock clock) {
        this.clock = clock;
    }

    @Transactional
    public EditorSessionCreateResponse createSession(EditorSessionCreateRequest request, String rawToken, String clientIp) {
        if (request == null) {
            throw new IllegalArgumentException("Request body is required");
        }

        String serverUuid = requireServerUuid(request.serverUuid());
        if (request.bundle() == null || request.bundle().isEmpty()) {
            throw new IllegalArgumentException("Field 'bundle' is required");
        }

        Instant now = Instant.now(clock);
        AccessGrant grant = authorizeAccess(serverUuid, rawToken, clientIp, now, true);

        String sessionId = generateSessionId();
        String patchSecret = generateSessionId();
        Instant expiresAt = now.plus(Duration.ofMinutes(Math.max(1, properties.getSessionTtlMinutes())));

        String normalizedLocale = normalizeLocale(request.locale());
        List<String> safePlugins = request.plugins() == null ? List.of() : request.plugins().stream()
                .filter(Objects::nonNull)
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .distinct()
                .limit(256)
                .toList();

        EditorSessionRecord sessionRecord = new EditorSessionRecord(
                sessionId,
                patchSecret,
                serverUuid,
                normalizeOptional(request.projectVersion()),
                normalizeOptional(request.serverCore()),
                normalizeOptional(request.serverVersion()),
                normalizeOptional(request.platform()),
                normalizedLocale,
                safePlugins,
                grant.authMode(),
                grant.trialRemaining(),
                grant.trialLimit(),
                request.bundle(),
                now,
                new AtomicReference<>(expiresAt)
        );

        getRequiredCache(CacheConfig.EDITOR_SESSION_CACHE).put(sessionId, sessionRecord);

        String url = buildEditorUrl(normalizedLocale, sessionId);
        log.info("Created editor session id={} serverUuid={} authMode={}", sessionId, serverUuid, grant.authMode());

        return new EditorSessionCreateResponse(sessionId, url, grant.authMode(), grant.trialRemaining(), grant.trialLimit(), expiresAt);
    }

    @Transactional(readOnly = true)
    public EditorSessionResponse getSession(String sessionId) {
        EditorSessionRecord record = findSessionAndTouch(sessionId);

        Integer trialRemaining = record.trialRemaining();
        Integer trialLimit = record.trialLimit();

        if (AUTH_MODE_TRIAL.equals(record.authMode())) {
            Optional<EditorTrial> trialOpt = trialRepository.findByServerUuid(record.serverUuid());
            if (trialOpt.isPresent()) {
                EditorTrial trial = trialOpt.get();
                trialRemaining = trial.getRemainingApplies();
                trialLimit = trial.getMaxApplies();
            }
        }

        return new EditorSessionResponse(
                record.sessionId(),
                record.patchSecret(),
                record.projectVersion(),
                record.serverCore(),
                record.serverVersion(),
                record.platform(),
                record.defaultLocale(),
                record.plugins(),
                record.authMode(),
                trialRemaining,
                trialLimit,
                record.bundle(),
                record.expiresAt().get()
        );
    }

    public EditorSessionHeartbeatResponse touchSession(String sessionId, String patchSecret) {
        EditorSessionRecord session = findSessionAndTouch(sessionId);
        verifyPatchSecret(session, patchSecret);

        return new EditorSessionHeartbeatResponse(session.sessionId(), session.expiresAt().get());
    }

    public EditorPatchCreateResponse createPatch(String sessionId, String patchSecret, EditorPatchCreateRequest request) {
        EditorSessionRecord session = findSessionAndTouch(sessionId);
        verifyPatchSecret(session, patchSecret);

        if (request == null || request.operations() == null || request.operations().isEmpty()) {
            throw new IllegalArgumentException("At least one patch operation is required");
        }

        if (request.operations().size() > MAX_PATCH_OPERATIONS) {
            throw new IllegalArgumentException("Too many patch operations (max " + MAX_PATCH_OPERATIONS + ")");
        }

        List<EditorPatchOperation> sanitizedOps = new ArrayList<>(request.operations().size());
        for (EditorPatchOperation op : request.operations()) {
            if (op == null || isBlank(op.file()) || isBlank(op.op()) || isBlank(op.path())) {
                throw new IllegalArgumentException("Each patch operation must contain file, op, and path");
            }

            String opType = op.op().trim().toLowerCase(Locale.ROOT);
            if (!opType.equals("add") && !opType.equals("replace") && !opType.equals("remove")) {
                throw new IllegalArgumentException("Unsupported patch op: " + op.op());
            }

            sanitizedOps.add(new EditorPatchOperation(op.file().trim(), opType, op.path().trim(), op.value()));
        }

        Instant now = Instant.now(clock);
        Instant expiresAt = now.plus(Duration.ofMinutes(Math.max(1, properties.getPatchTtlMinutes())));
        Cache patchCache = getRequiredCache(CacheConfig.EDITOR_PATCH_CACHE);

        String applyCode = generateUniqueApplyCode(patchCache);
        EditorPatchRecord patchRecord = new EditorPatchRecord(
                applyCode,
                session.sessionId(),
                session.serverUuid(),
                List.copyOf(sanitizedOps),
                new AtomicBoolean(false),
                now,
                expiresAt
        );
        patchCache.put(applyCode, patchRecord);

        log.info("Created editor patch code={} sessionId={} ops={}", applyCode, sessionId, sanitizedOps.size());

        return new EditorPatchCreateResponse(applyCode, "/fp editor apply " + applyCode, expiresAt);
    }

    @Transactional
    public EditorApplyResponse applyPatch(String rawCode, EditorApplyRequest request, String rawToken, String clientIp) {
        if (request == null) {
            throw new IllegalArgumentException("Request body is required");
        }

        String serverUuid = requireServerUuid(request.serverUuid());
        String code = normalizeApplyCode(rawCode);

        Cache patchCache = getRequiredCache(CacheConfig.EDITOR_PATCH_CACHE);
        EditorPatchRecord patch = patchCache.get(code, EditorPatchRecord.class);
        Instant now = Instant.now(clock);

        if (patch == null || !patch.expiresAt().isAfter(now)) {
            throw new EditorApiException(HttpStatus.NOT_FOUND, "APPLY_CODE_NOT_FOUND", "Apply code expired or not found");
        }

        if (!patch.serverUuid().equals(serverUuid)) {
            throw new EditorApiException(HttpStatus.FORBIDDEN, "SERVER_MISMATCH", "Apply code belongs to another server");
        }

        if (patch.consumed().get()) {
            throw new EditorApiException(HttpStatus.CONFLICT, "APPLY_CODE_USED", "Apply code was already used");
        }

        AccessGrant grant = authorizeAccess(serverUuid, rawToken, clientIp, now, false);

        if (!patch.consumed().compareAndSet(false, true)) {
            throw new EditorApiException(HttpStatus.CONFLICT, "APPLY_CODE_USED", "Apply code was already used");
        }

        Integer remaining = grant.trialRemaining();
        Integer limit = grant.trialLimit();

        if (AUTH_MODE_TRIAL.equals(grant.authMode()) && grant.trial() != null) {
            EditorTrial trial = grant.trial();
            trial.setUsedApplies(trial.getUsedApplies() + 1);
            trial.setLastIp(normalizeOptional(clientIp));
            trial.setLastUsedAt(now);

            if (trial.getUsedApplies() >= trial.getMaxApplies()) {
                trial.setValid(false);
            }

            trialRepository.save(trial);
            remaining = trial.getRemainingApplies();
            limit = trial.getMaxApplies();
        }

        log.info("Applied editor patch code={} serverUuid={} authMode={} ops={}", code, serverUuid, grant.authMode(), patch.operations().size());

        return new EditorApplyResponse(code, patch.operations(), grant.authMode(), remaining, limit);
    }

    @Transactional
    public int expireOutdatedTokens() {
        int expiredCount = tokenRepository.expireOutdatedTokens(Instant.now(clock));
        if (expiredCount > 0) {
            log.info("Marked {} expired editor tokens as invalid", expiredCount);
        }

        return expiredCount;
    }

    @Transactional
    public AdminEditorTokenCreateResponse createToken(AdminEditorTokenCreateRequest request) {
        Instant now = Instant.now(clock);
        String plainToken = generatePlainToken();

        EditorToken entity = new EditorToken();
        entity.setTokenHash(sha256Hex(plainToken));
        entity.setTokenPrefix(plainToken.substring(0, Math.min(12, plainToken.length())));
        entity.setLabel(request != null ? normalizeOptional(request.label()) : null);
        entity.setDiscordUserId(request != null ? normalizeOptional(request.discordUserId()) : null);

        int maxServers = request != null && request.maxServers() != null ? request.maxServers() : properties.getDefaultMaxServers();
        entity.setMaxServers(maxServers);

        Instant expiresAt = null;
        if (request != null) {
            if (request.expiresAt() != null) {
                expiresAt = request.expiresAt();
            } else if (request.validDays() != null && request.validDays() > 0) {
                expiresAt = now.plus(Duration.ofDays(request.validDays()));
            }
        }

        entity.setExpiresAt(expiresAt);
        entity.setValid(expiresAt == null || expiresAt.isAfter(now));
        entity.setCreatedAt(now);

        EditorToken saved = tokenRepository.save(entity);
        log.info("Created editor token id={} prefix={} discordUserId={} expiresAt={}", saved.getId(), saved.getTokenPrefix(), saved.getDiscordUserId(), saved.getExpiresAt());

        return new AdminEditorTokenCreateResponse(plainToken, toAdminTokenDto(saved, now));
    }

    @Transactional
    public List<AdminEditorTokenDTO> listTokens(String discordUserId) {
        Instant now = Instant.now(clock);
        tokenRepository.expireOutdatedTokens(now);

        List<EditorToken> tokens = isBlank(discordUserId)
                ? tokenRepository.findAllByOrderByIdDesc()
                : tokenRepository.findAllByDiscordUserIdOrderByIdDesc(discordUserId.trim());

        return tokens.stream().map(token -> toAdminTokenDto(token, now)).toList();
    }

    @Transactional
    public AdminEditorTokenDTO updateToken(Long id, AdminEditorTokenUpdateRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Request body is required");
        }

        EditorToken token = tokenRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Editor token not found: " + id));

        Instant now = Instant.now(clock);

        if (request.label() != null) {
            token.setLabel(normalizeOptional(request.label()));
        }

        if (request.discordUserId() != null) {
            token.setDiscordUserId(normalizeOptional(request.discordUserId()));
        }

        if (request.maxServers() != null) {
            token.setMaxServers(request.maxServers());
        }

        if (Boolean.TRUE.equals(request.clearExpiration())) {
            token.setExpiresAt(null);
        } else if (request.expiresAt() != null) {
            token.setExpiresAt(request.expiresAt());
        }

        if (request.valid() != null) {
            token.setValid(request.valid());
        } else if (token.isExpiredAt(now)) {
            token.setValid(false);
        }

        EditorToken saved = tokenRepository.save(token);
        log.info("Updated editor token id={} valid={} expiresAt={}", saved.getId(), saved.isValid(), saved.getExpiresAt());

        return toAdminTokenDto(saved, now);
    }

    @Transactional
    public AdminEditorTokenDTO setTokenValid(Long id, boolean valid) {
        EditorToken token = tokenRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Editor token not found: " + id));

        token.setValid(valid);
        EditorToken saved = tokenRepository.save(token);
        log.info("Set editor token id={} valid={}", saved.getId(), saved.isValid());

        return toAdminTokenDto(saved, Instant.now(clock));
    }

    @Transactional(readOnly = true)
    public List<AdminEditorTrialDTO> listTrials() {
        return trialRepository.findAllByOrderByIdDesc().stream().map(this::toAdminTrialDto).toList();
    }

    @Transactional
    public AdminEditorTrialDTO updateTrial(Long id, AdminEditorTrialUpdateRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Request body is required");
        }

        EditorTrial trial = trialRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Editor trial not found: " + id));

        if (request.usedApplies() != null) {
            trial.setUsedApplies(Math.max(0, request.usedApplies()));
        }

        if (request.maxApplies() != null) {
            trial.setMaxApplies(Math.max(0, request.maxApplies()));
        }

        if (request.valid() != null) {
            trial.setValid(request.valid());
        } else {
            trial.setValid(trial.getUsedApplies() < trial.getMaxApplies());
        }

        EditorTrial saved = trialRepository.save(trial);
        log.info("Updated editor trial id={} used={}/{} valid={}", saved.getId(), saved.getUsedApplies(), saved.getMaxApplies(), saved.isValid());

        return toAdminTrialDto(saved);
    }

    private AccessGrant authorizeAccess(String serverUuid, String rawToken, String clientIp, Instant now, boolean checkSessionRateLimit) {
        String trimmedToken = normalizeOptional(rawToken);
        if (trimmedToken != null) {
            EditorToken token = tokenRepository.findByTokenHash(sha256Hex(trimmedToken))
                    .orElseThrow(() -> new EditorApiException(HttpStatus.FORBIDDEN, "INVALID_TOKEN", "Invalid editor token"));

            if (token.isExpiredAt(now)) {
                if (token.isValid()) {
                    token.setValid(false);
                    tokenRepository.save(token);
                }

                throw new EditorApiException(HttpStatus.FORBIDDEN, "TOKEN_EXPIRED", "Editor token has expired");
            }

            if (!token.isValid()) {
                throw new EditorApiException(HttpStatus.FORBIDDEN, "INVALID_TOKEN", "Editor token is no longer valid");
            }

            Optional<EditorTokenServer> bindingOpt = tokenServerRepository.findByTokenIdAndServerUuid(token.getId(), serverUuid);
            if (bindingOpt.isPresent()) {
                EditorTokenServer binding = bindingOpt.get();
                binding.setLastSeenAt(now);
                tokenServerRepository.save(binding);
            } else {
                int maxServers = token.getMaxServers();
                if (maxServers > 0) {
                    long boundCount = tokenServerRepository.countByTokenId(token.getId());
                    if (boundCount >= maxServers) {
                        throw new EditorApiException(HttpStatus.FORBIDDEN, "TOKEN_SERVER_LIMIT", "Token reached maximum bound servers limit (" + maxServers + ")");
                    }
                }

                EditorTokenServer binding = new EditorTokenServer();
                binding.setTokenId(token.getId());
                binding.setServerUuid(serverUuid);
                binding.setFirstSeenAt(now);
                binding.setLastSeenAt(now);
                tokenServerRepository.save(binding);
            }

            token.setLastUsedAt(now);
            tokenRepository.save(token);

            return new AccessGrant(AUTH_MODE_TOKEN, null, null, null);
        }

        int defaultMaxApplies = Math.max(0, properties.getTrialMaxApplies());
        String safeIp = normalizeOptional(clientIp);

        Optional<EditorTrial> trialOpt = trialRepository.findByServerUuid(serverUuid);
        EditorTrial trial;

        if (trialOpt.isPresent()) {
            trial = trialOpt.get();
            if (safeIp != null) {
                trial.setLastIp(safeIp);
            }
        } else {
            int maxServersPerIp = properties.getTrialMaxServersPerIp();
            if (safeIp != null && maxServersPerIp > 0 && trialRepository.countByFirstIp(safeIp) >= maxServersPerIp) {
                throw new EditorApiException(HttpStatus.FORBIDDEN, "TRIAL_EXHAUSTED", "Free trial limit reached for this IP address", 0, defaultMaxApplies);
            }

            trial = new EditorTrial();
            trial.setServerUuid(serverUuid);
            trial.setFirstIp(safeIp);
            trial.setLastIp(safeIp);
            trial.setUsedApplies(0);
            trial.setMaxApplies(defaultMaxApplies);
            trial.setValid(defaultMaxApplies > 0);
            trial.setCreatedAt(now);
            trial = trialRepository.save(trial);
        }

        if (!trial.isValid() || trial.getUsedApplies() >= trial.getMaxApplies()) {
            if (trial.isValid()) {
                trial.setValid(false);
                trialRepository.save(trial);
            }

            throw new EditorApiException(HttpStatus.FORBIDDEN, "TRIAL_EXHAUSTED", "Free trial limit reached", 0, trial.getMaxApplies());
        }

        if (checkSessionRateLimit && safeIp != null && properties.getTrialMaxSessionsPerIpPerDay() > 0) {
            Cache rateCache = getRequiredCache(CacheConfig.EDITOR_RATE_LIMIT_CACHE);
            String rateKey = "trial-sessions:" + safeIp;
            AtomicInteger counter = rateCache.get(rateKey, AtomicInteger::new);

            if (counter != null && counter.incrementAndGet() > properties.getTrialMaxSessionsPerIpPerDay()) {
                throw new EditorApiException(HttpStatus.TOO_MANY_REQUESTS, "RATE_LIMITED", "Too many trial editor sessions today", trial.getRemainingApplies(), trial.getMaxApplies());
            }
        }

        return new AccessGrant(AUTH_MODE_TRIAL, trial.getRemainingApplies(), trial.getMaxApplies(), trial);
    }

    private EditorSessionRecord findSessionAndTouch(String sessionId) {
        if (isBlank(sessionId)) {
            throw new EditorApiException(HttpStatus.NOT_FOUND, "SESSION_NOT_FOUND", "Session not found");
        }

        EditorSessionRecord record = getRequiredCache(CacheConfig.EDITOR_SESSION_CACHE).get(sessionId.trim(), EditorSessionRecord.class);
        Instant now = Instant.now(clock);

        if (record == null || !record.expiresAt().get().isAfter(now)) {
            throw new EditorApiException(HttpStatus.NOT_FOUND, "SESSION_NOT_FOUND", "Session expired or not found");
        }

        Instant extended = now.plus(Duration.ofMinutes(Math.max(1, properties.getSessionTtlMinutes())));
        record.expiresAt().set(extended);

        return record;
    }

    private void verifyPatchSecret(EditorSessionRecord session, String patchSecret) {
        if (isBlank(patchSecret) || !MessageDigest.isEqual(patchSecret.trim().getBytes(StandardCharsets.UTF_8), session.patchSecret().getBytes(StandardCharsets.UTF_8))) {
            throw new EditorApiException(HttpStatus.FORBIDDEN, "INVALID_PATCH_SECRET", "Invalid editor session secret");
        }
    }

    private AdminEditorTokenDTO toAdminTokenDto(EditorToken token, Instant now) {
        List<String> boundServers = tokenServerRepository.findAllByTokenIdOrderByLastSeenAtDesc(token.getId()).stream()
                .map(EditorTokenServer::getServerUuid)
                .toList();

        boolean expired = token.isExpiredAt(now);
        boolean effectivelyValid = token.isValid() && !expired;

        return new AdminEditorTokenDTO(
                token.getId(),
                token.getTokenPrefix(),
                token.getLabel(),
                token.getDiscordUserId(),
                token.getMaxServers(),
                boundServers.size(),
                boundServers,
                effectivelyValid,
                expired,
                token.getExpiresAt(),
                token.getCreatedAt(),
                token.getLastUsedAt()
        );
    }

    private AdminEditorTrialDTO toAdminTrialDto(EditorTrial trial) {
        return new AdminEditorTrialDTO(
                trial.getId(),
                trial.getServerUuid(),
                trial.getFirstIp(),
                trial.getLastIp(),
                trial.getUsedApplies(),
                trial.getMaxApplies(),
                trial.getRemainingApplies(),
                trial.isValid(),
                trial.getCreatedAt(),
                trial.getLastUsedAt()
        );
    }

    private String buildEditorUrl(String locale, String sessionId) {
        String base = properties.getWebBaseUrl();
        if (base == null || base.isBlank()) {
            base = "https://flectone.net";
        }

        base = base.endsWith("/") ? base.substring(0, base.length() - 1) : base;
        String langPath = locale.startsWith("ru") ? "ru" : "en";

        return base + "/" + langPath + "/pulse/editor?session=" + sessionId;
    }

    private Cache getRequiredCache(String name) {
        Cache cache = cacheManager.getCache(name);
        if (cache == null) {
            throw new IllegalStateException("Cache not configured: " + name);
        }

        return cache;
    }

    private String generateSessionId() {
        byte[] bytes = new byte[24];
        SECURE_RANDOM.nextBytes(bytes);

        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String generatePlainToken() {
        byte[] bytes = new byte[24];
        SECURE_RANDOM.nextBytes(bytes);

        return TOKEN_PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String generateUniqueApplyCode(Cache patchCache) {
        for (int attempt = 0; attempt < 20; attempt++) {
            StringBuilder sb = new StringBuilder(APPLY_CODE_LENGTH);
            for (int i = 0; i < APPLY_CODE_LENGTH; i++) {
                sb.append(APPLY_CODE_ALPHABET.charAt(SECURE_RANDOM.nextInt(APPLY_CODE_ALPHABET.length())));
            }

            String candidate = sb.toString();
            if (patchCache.get(candidate) == null) {
                return candidate;
            }
        }

        return generateSessionId().substring(0, 10).toLowerCase(Locale.ROOT);
    }

    public static String sha256Hex(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(hash.length * 2);

            for (byte b : hash) {
                hex.append(Character.forDigit((b >> 4) & 0xF, 16));
                hex.append(Character.forDigit(b & 0xF, 16));
            }

            return hex.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }

    private String requireServerUuid(String serverUuid) {
        String normalized = normalizeOptional(serverUuid);
        if (normalized == null || normalized.length() > 64) {
            throw new IllegalArgumentException("Valid 'serverUuid' is required");
        }

        return normalized;
    }

    private String normalizeApplyCode(String code) {
        if (isBlank(code)) {
            throw new IllegalArgumentException("Apply code is required");
        }

        return code.trim().toLowerCase(Locale.ROOT);
    }

    private String normalizeLocale(String locale) {
        if (isBlank(locale)) {
            return "en_us";
        }

        return locale.trim().toLowerCase(Locale.ROOT);
    }

    private String normalizeOptional(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }

        return value.trim();
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private record AccessGrant(String authMode, Integer trialRemaining, Integer trialLimit, EditorTrial trial) {
    }

    record EditorSessionRecord(
            String sessionId,
            String patchSecret,
            String serverUuid,
            String projectVersion,
            String serverCore,
            String serverVersion,
            String platform,
            String defaultLocale,
            List<String> plugins,
            String authMode,
            Integer trialRemaining,
            Integer trialLimit,
            Map<String, Object> bundle,
            Instant createdAt,
            AtomicReference<Instant> expiresAt
    ) {
    }

    record EditorPatchRecord(
            String applyCode,
            String sessionId,
            String serverUuid,
            List<EditorPatchOperation> operations,
            AtomicBoolean consumed,
            Instant createdAt,
            Instant expiresAt
    ) {
    }

}
