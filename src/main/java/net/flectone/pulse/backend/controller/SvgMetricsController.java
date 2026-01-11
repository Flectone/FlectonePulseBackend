package net.flectone.pulse.backend.controller;

import lombok.RequiredArgsConstructor;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import net.flectone.pulse.backend.aspect.SpamProtect;
import net.flectone.pulse.backend.config.CacheConfig;
import net.flectone.pulse.backend.dto.MetricsDTO;
import net.flectone.pulse.backend.dto.TimeCount;
import net.flectone.pulse.backend.generator.SvgGenerator;
import net.flectone.pulse.backend.generator.TimeSeriesSvg;
import net.flectone.pulse.backend.service.MetricsService;
import net.flectone.pulse.backend.util.HttpUtils;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

@Slf4j
@RestController
@RequestMapping("/api/pulse/metrics")
@RequiredArgsConstructor
public class SvgMetricsController {

    private final MetricsService metricsService;
    private final HttpUtils httpRequestUtils;

    @SpamProtect
    @PostMapping
    public ResponseEntity<String> saveMetrics(@RequestBody MetricsDTO metricsDTO) {
        metricsDTO.setLocation(httpRequestUtils.getClientLocationFromIp());

        String serverUUID = metricsDTO.getServerUUID() == null ? "" : metricsDTO.getServerUUID();
        metricsDTO.setServerUUID(serverUUID);

        metricsService.saveMetrics(metricsDTO);

        return ResponseEntity.ok("Saved");
    }

    @Cacheable(value = CacheConfig.SVG_CACHE, key = "'mainSvg'", sync = true)
    @GetMapping("/svg")
    public ResponseEntity<String> getMainSvg() {
        return svgResponse(generateMainSvg());
    }

    @SneakyThrows
    public SvgGenerator generateMainSvg() {
        Instant endTime = Instant.now();
        Instant startTime = endTime.minus(6 * 24 + endTime.atZone(ZoneOffset.UTC).getHour() - 1L, ChronoUnit.HOURS);

        Map<Instant, Long> serversByHour = metricsService.getServerCount(startTime, endTime).stream()
                .collect(Collectors.toMap(
                        TimeCount::value,
                        TimeCount::count
                ));

        Map<Instant, Long> playersByHour = metricsService.getPlayerCount(startTime, endTime).stream()
                .collect(Collectors.toMap(
                        TimeCount::value,
                        TimeCount::count
                ));

        Map<Instant, Map<Integer, Long>> serversDayHour = new TreeMap<>();
        serversByHour.forEach((hour, count) -> {
            Instant day = hour.truncatedTo(ChronoUnit.DAYS);
            int hourOfDay = hour.atZone(ZoneOffset.UTC).getHour();
            serversDayHour.computeIfAbsent(day, k -> new HashMap<>())
                    .put(hourOfDay, count);
        });

        Map<Instant, Map<Integer, Long>> playersDayHour = new TreeMap<>();
        playersByHour.forEach((hour, count) -> {
            Instant day = hour.truncatedTo(ChronoUnit.DAYS);
            int hourOfDay = hour.atZone(ZoneOffset.UTC).getHour();
            playersDayHour.computeIfAbsent(day, k -> new HashMap<>())
                    .put(hourOfDay, count);
        });

        return new TimeSeriesSvg(
                playersDayHour,
                serversDayHour,
                new ArrayList<>(serversDayHour.keySet()),
                endTime.atZone(ZoneOffset.UTC).getHour(),
                " players",
                " servers"
        );
    }

    @SneakyThrows
    private ResponseEntity<String> svgResponse(SvgGenerator svg) {
        return ResponseEntity.ok()
                .contentType(MediaType.valueOf("image/svg+xml"))
                .body(svg.generate());
    }
}