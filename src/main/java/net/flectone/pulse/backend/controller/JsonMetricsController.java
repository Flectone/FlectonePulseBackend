package net.flectone.pulse.backend.controller;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.flectone.pulse.backend.config.CacheConfig;
import net.flectone.pulse.backend.dto.FieldCount;
import net.flectone.pulse.backend.dto.JsonFieldResponse;
import net.flectone.pulse.backend.dto.TimeCount;
import net.flectone.pulse.backend.service.MetricsService;
import net.flectone.pulse.backend.util.constant.MetricField;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/pulse/metrics/json")
@RequiredArgsConstructor
public class JsonMetricsController {

    private final MetricsService metricsService;

    @Cacheable(value = CacheConfig.SVG_CACHE)
    @ResponseStatus(HttpStatus.OK)
    @GetMapping("/field")
    public JsonFieldResponse getFieldJson(@RequestParam String name) {
        MetricField metricField = MetricField.fromString(name);

        List<? extends FieldCount<?>> fields = metricsService.getMetricsField(metricField, 1, ChronoUnit.HOURS);

        return new JsonFieldResponse(fields.size(), fields);
    }

    @Cacheable(value = CacheConfig.SVG_CACHE, key = "'serverCount'")
    @ResponseStatus(HttpStatus.OK)
    @GetMapping("/serverCount")
    public JsonFieldResponse getServerCountJson() {
        Instant endTime = Instant.now();
        Instant startTime = endTime.minus(7, ChronoUnit.DAYS);

        List<TimeCount> fields = metricsService.getServerCount(startTime, endTime);

        return new JsonFieldResponse(fields.size(), fields);
    }

    @Cacheable(value = CacheConfig.SVG_CACHE, key = "'playerCount'")
    @ResponseStatus(HttpStatus.OK)
    @GetMapping("/playerCount")
    public JsonFieldResponse getPlayerCountJson() {
        Instant endTime = Instant.now();
        Instant startTime = endTime.minus(7, ChronoUnit.DAYS);

        List<TimeCount> fields = metricsService.getPlayerCount(startTime, endTime);

        return new JsonFieldResponse(fields.size(), fields);
    }

}
