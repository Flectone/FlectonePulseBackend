package net.flectone.pulse.backend.config;

import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.caffeine.CaffeineCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.TimeUnit;

@EnableCaching
@Configuration
public class CacheConfig {

    public static final String SVG_CACHE = "svgCache";
    public static final String SPAM_CACHE = "spamCache";
    public static final String ADDONS_CACHE = "addonsCache";
    public static final String EDITOR_SESSION_CACHE = "editorSessionCache";
    public static final String EDITOR_PATCH_CACHE = "editorPatchCache";
    public static final String EDITOR_RATE_LIMIT_CACHE = "editorRateLimitCache";

    @Bean
    public CacheManager cacheManager(EditorProperties editorProperties) {
        CaffeineCacheManager cacheManager = new CaffeineCacheManager();
        cacheManager.registerCustomCache(SVG_CACHE, caffeineConfig().build());
        cacheManager.registerCustomCache(SPAM_CACHE, spamCacheConfig().build());
        cacheManager.registerCustomCache(ADDONS_CACHE, addonsCacheConfig().build());

        long sessionTtl = Math.max(1, editorProperties.getSessionTtlMinutes());
        cacheManager.registerCustomCache(EDITOR_SESSION_CACHE, Caffeine.newBuilder().expireAfterAccess(sessionTtl, TimeUnit.MINUTES).maximumSize(5_000).build());

        long patchTtl = Math.max(1, editorProperties.getPatchTtlMinutes());
        cacheManager.registerCustomCache(EDITOR_PATCH_CACHE, Caffeine.newBuilder().expireAfterWrite(patchTtl, TimeUnit.MINUTES).maximumSize(5_000).build());

        cacheManager.registerCustomCache(EDITOR_RATE_LIMIT_CACHE, Caffeine.newBuilder().expireAfterWrite(24, TimeUnit.HOURS).maximumSize(10_000).build());

        return cacheManager;
    }

    @Bean
    public Caffeine<Object, Object> caffeineConfig() {
        return Caffeine.newBuilder().expireAfterWrite(60, TimeUnit.MINUTES);
    }

    @Bean
    public Caffeine<Object, Object> spamCacheConfig() {
        return Caffeine.newBuilder().expireAfterWrite(30, TimeUnit.MINUTES);
    }

    @Bean
    public Caffeine<Object, Object> addonsCacheConfig() {
        return Caffeine.newBuilder().expireAfterWrite(5, TimeUnit.MINUTES);
    }

}
