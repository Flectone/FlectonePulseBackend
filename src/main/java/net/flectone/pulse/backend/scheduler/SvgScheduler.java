package net.flectone.pulse.backend.scheduler;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.flectone.pulse.backend.config.CacheConfig;
import net.flectone.pulse.backend.controller.SvgMetricsController;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.concurrent.TimeUnit;

@Slf4j
@Component
@RequiredArgsConstructor
public class SvgScheduler {

    private final SvgMetricsController svgMetricsController;

    @CacheEvict(value = CacheConfig.SVG_CACHE, allEntries = true, beforeInvocation = true)
    @Scheduled(initialDelay = 0, fixedDelay = 30, timeUnit = TimeUnit.MINUTES)
    public void update() {
        svgMetricsController.getMainSvg();
    }

}