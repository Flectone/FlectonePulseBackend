package net.flectone.pulse.backend.aspect;

import lombok.RequiredArgsConstructor;
import lombok.SneakyThrows;
import net.flectone.pulse.backend.config.CacheConfig;
import net.flectone.pulse.backend.dto.MetricsDTO;
import net.flectone.pulse.backend.util.HttpUtils;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.stereotype.Component;

@Aspect
@Component
@RequiredArgsConstructor
public class SpamProtectionAspect {

    private final CacheManager cacheManager;
    private final HttpUtils httpUtils;

    @SneakyThrows
    @Around("@annotation(SpamProtect)")
    public Object around(ProceedingJoinPoint joinPoint) {
        String ip = httpUtils.getClientIpAddressIfServletRequestExist();

        MetricsDTO metricsDTO = getMetricsDTOFromArgs(joinPoint.getArgs());
        String serverUUID = metricsDTO != null ? metricsDTO.getServerUUID() : "unknown";

        String cacheKey = ip + ":" + serverUUID;

        Cache cache = cacheManager.getCache(CacheConfig.SPAM_CACHE);

        assert cache != null;
        Long lastRequestTime = cache.get(cacheKey, Long.class);
        if (lastRequestTime != null && System.currentTimeMillis() - lastRequestTime < 3000 * 1000) {
            return null;
        }

        Object object = joinPoint.proceed();
        cache.put(cacheKey, System.currentTimeMillis());

        return object;
    }

    private MetricsDTO getMetricsDTOFromArgs(Object[] args) {
        for (Object arg : args) {
            if (arg instanceof MetricsDTO metricsDTO) {
                return metricsDTO;
            }
        }

        return null;
    }
}
