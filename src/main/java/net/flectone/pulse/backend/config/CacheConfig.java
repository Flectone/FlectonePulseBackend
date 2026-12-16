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

    @Bean
    public CacheManager cacheManager() {
        CaffeineCacheManager cacheManager = new CaffeineCacheManager();
        cacheManager.registerCustomCache(SVG_CACHE, caffeineConfig().build());
        cacheManager.registerCustomCache(SPAM_CACHE, spamCacheConfig().build());
        cacheManager.registerCustomCache(ADDONS_CACHE, addonsCacheConfig().build());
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
