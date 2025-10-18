package net.flectone.pulse.backend.scheduler;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.flectone.pulse.backend.config.CacheConfig;
import net.flectone.pulse.backend.controller.MetricsController;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.concurrent.TimeUnit;

@Slf4j
@Component
@RequiredArgsConstructor
public class SvgScheduler {

    private final MetricsController metricsController;

    @CacheEvict(value = CacheConfig.SVG_CACHE, allEntries = true, beforeInvocation = true)
    @Scheduled(initialDelay = 0, fixedDelay = 30, timeUnit = TimeUnit.MINUTES)
    public void update() {
        metricsController.getMainSvg();
        metricsController.getVersionsDistributionSvg();
        metricsController.getRamUsageSvg();
        metricsController.getModulesStatusSvg();
        metricsController.getServerTypesSvg();
        metricsController.getOnlineModeSvg();
        metricsController.getPluginVersionsSvg();
        metricsController.getPluginLanguagesSvg();
        metricsController.getProxyModesSvg();
        metricsController.getDatabaseModesSvg();
        metricsController.getServerLocationsSvg();
        metricsController.getJavaVersionsSvg();
        metricsController.getCoreCountsSvg();
        metricsController.getSystemArchsSvg();
        metricsController.getOperationSystemsSvg();

        log.info("SvgScheduler executed");
    }

}