package net.flectone.pulse.backend.controller;

import lombok.RequiredArgsConstructor;
import lombok.SneakyThrows;
import net.flectone.pulse.backend.aspect.SpamProtect;
import net.flectone.pulse.backend.config.CacheConfig;
import net.flectone.pulse.backend.dto.MetricsDTO;
import net.flectone.pulse.backend.generator.*;
import net.flectone.pulse.backend.service.MetricsService;
import net.flectone.pulse.backend.util.HttpUtils;
import org.apache.maven.artifact.versioning.ComparableVersion;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.util.Pair;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/pulse/metrics")
@RequiredArgsConstructor
public class MetricsController {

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

    @Cacheable(value = CacheConfig.SVG_CACHE, key = "'mainSvg'")
    @GetMapping("/svg")
    public ResponseEntity<String> getMainSvg() {
        return svgResponse(generateMainSvg());
    }

    @SneakyThrows
    public SvgGenerator generateMainSvg() {
        Instant now = Instant.now();
        Instant currentHour = now.truncatedTo(ChronoUnit.HOURS);
        int hoursToFetch = 6 * 24 + currentHour.atZone(ZoneOffset.UTC).getHour() + 1;

        List<MetricsDTO> metrics = metricsService.getMetrics(hoursToFetch, ChronoUnit.HOURS);

        Map<Instant, Long> serverCounts = metrics.stream()
                .collect(Collectors.groupingBy(
                        m -> m.getCreatedAt().truncatedTo(ChronoUnit.HOURS),
                        Collectors.counting()
                ));

        Map<Instant, Long> playerCounts = metrics.stream()
                .collect(Collectors.groupingBy(
                        m -> m.getCreatedAt().truncatedTo(ChronoUnit.HOURS),
                        Collectors.summingLong(MetricsDTO::getPlayerCount)
                ));

        List<Instant> allHours = new ArrayList<>();
        for (int i = 0; i < hoursToFetch; i++) {
            allHours.add(currentHour.minus(hoursToFetch - 1 - i, ChronoUnit.HOURS));
        }

        Map<Instant, Long> serversByHour = new LinkedHashMap<>();
        Map<Instant, Long> playersByHour = new LinkedHashMap<>();

        allHours.forEach(hour -> {
            serversByHour.put(hour, serverCounts.getOrDefault(hour, 0L));
            playersByHour.put(hour, playerCounts.getOrDefault(hour, 0L));
        });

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
                currentHour.atZone(ZoneOffset.UTC).getHour(),
                " players",
                " servers"
        );
    }

    @Cacheable(value = CacheConfig.SVG_CACHE, key = "'serverVersionsSvg'")
    @GetMapping("/svg/server-versions")
    public ResponseEntity<String> getVersionsDistributionSvg() {
        return svgResponse(generateVersionsDistributionSvg());
    }

    @SneakyThrows
    public SvgGenerator generateVersionsDistributionSvg() {
        Map<String, Long> data = getGroupedAndSortedData(
                MetricsDTO::getServerVersion,
                Map.Entry.comparingByKey(Comparator.comparing(ComparableVersion::new).reversed())
        );

        return new BarDistributionSvg(data, "");
    }

    @Cacheable(value = CacheConfig.SVG_CACHE, key = "'ramUsageSvg'")
    @GetMapping("/svg/ram-usage")
    public ResponseEntity<String> getRamUsageSvg() {
        return svgResponse(generateRamUsageSvg());
    }

    @SneakyThrows
    public SvgGenerator generateRamUsageSvg() {
        Map<String, Long> data = getGroupedAndSortedData(
                m -> String.valueOf((int) Math.ceil(m.getTotalRAM() / (1024.0 * 1024.0 * 1024.0))),
                Comparator.<Map.Entry<String, Long>>comparingInt(e -> Integer.parseInt(e.getKey())).reversed()
        );

        return new BarDistributionSvg(data, " GB");
    }

    @Cacheable(value = CacheConfig.SVG_CACHE, key = "'modulesStatusSvg'")
    @GetMapping("/svg/modules-status")
    public ResponseEntity<String> getModulesStatusSvg() {
        return svgResponse(generateModulesStatusSvg());
    }

    @SneakyThrows
    public SvgGenerator generateModulesStatusSvg() {
        List<MetricsDTO> metricsDTOS = metricsService.getMetrics(1, ChronoUnit.HOURS);

        Map<String, Long> modulesStats = metricsDTOS.stream()
                .flatMap(m -> m.getModules().entrySet().stream())
                .collect(Collectors.groupingBy(
                        Map.Entry::getKey,
                        Collectors.summingLong(e -> "true".equals(e.getValue()) ? 1 : 0)
                ));

        long total = metricsDTOS.size();
        return new StatusItemsSvg(modulesStats, total, "Enabled", "Disabled");
    }

    @Cacheable(value = CacheConfig.SVG_CACHE, key = "'serverTypes'")
    @GetMapping("/svg/server-types")
    public ResponseEntity<String> getServerTypesSvg() {
        return svgResponse(generateServerTypesSvg());
    }

    @SneakyThrows
    public SvgGenerator generateServerTypesSvg() {
        List<MetricsDTO> metrics = metricsService.getMetrics(1, ChronoUnit.HOURS);

        Map<String, Pair<Long, Long>> data = metrics.stream()
                .collect(Collectors.groupingBy(
                        MetricsDTO::getServerCore,
                        Collectors.teeing(
                                Collectors.counting(),
                                Collectors.summingLong(MetricsDTO::getPlayerCount),
                                (servers, players) -> Pair.of(players, servers)
                        )
                ));

        return new ComparisonSvg(data, "Players", "Servers");
    }

    @Cacheable(value = CacheConfig.SVG_CACHE, key = "'onlineModeSvg'")
    @GetMapping("/svg/online-mode")
    public ResponseEntity<String> getOnlineModeSvg() {
        return svgResponse(generateOnlineModeSvg());
    }

    @SneakyThrows
    public SvgGenerator generateOnlineModeSvg() {
        Map<String, Long> data = getGroupedAndSortedData(
                MetricsDTO::getOnlineMode,
                Map.Entry.<String, Long>comparingByValue().reversed()
        );

        return new BarDistributionSvg(data, "");
    }

    @Cacheable(value = CacheConfig.SVG_CACHE, key = "'pluginVersionsSvg'")
    @GetMapping("/svg/project-versions")
    public ResponseEntity<String> getPluginVersionsSvg() {
        return svgResponse(generatePluginVersionsSvg());
    }

    @SneakyThrows
    public SvgGenerator generatePluginVersionsSvg() {
        Map<String, Long> data = getGroupedAndSortedData(
                MetricsDTO::getProjectVersion,
                Map.Entry.comparingByKey(Comparator.comparing(ComparableVersion::new).reversed())
        );

        return new BarDistributionSvg(data, "", "-");
    }

    @Cacheable(value = CacheConfig.SVG_CACHE, key = "'pluginLanguagesSvg'")
    @GetMapping("/svg/project-languages")
    public ResponseEntity<String> getPluginLanguagesSvg() {
        return svgResponse(generatePluginLanguagesSvg());
    }

    @SneakyThrows
    public SvgGenerator generatePluginLanguagesSvg() {
        Map<String, Long> data = getGroupedAndSortedData(
                MetricsDTO::getProjectLanguage,
                Map.Entry.<String, Long>comparingByValue().reversed()
        );

        return new BarDistributionSvg(data, "");
    }

    @Cacheable(value = CacheConfig.SVG_CACHE, key = "'proxyModesSvg'")
    @GetMapping("/svg/proxy-modes")
    public ResponseEntity<String> getProxyModesSvg() {
        return svgResponse(generateProxyModesSvg());
    }

    @SneakyThrows
    public SvgGenerator generateProxyModesSvg() {
        Map<String, Long> data = getGroupedAndSortedData(
                MetricsDTO::getProxyMode,
                Map.Entry.<String, Long>comparingByValue().reversed()
        );

        return new BarDistributionSvg(data, "");
    }

    @Cacheable(value = CacheConfig.SVG_CACHE, key = "'databaseModesSvg'")
    @GetMapping("/svg/database-modes")
    public ResponseEntity<String> getDatabaseModesSvg() {
        return svgResponse(generateDatabaseModesSvg());
    }

    @SneakyThrows
    public SvgGenerator generateDatabaseModesSvg() {
        Map<String, Long> data = getGroupedAndSortedData(
                MetricsDTO::getDatabaseMode,
                Map.Entry.<String, Long>comparingByValue().reversed()
        );

        return new BarDistributionSvg(data, "");
    }

    @Cacheable(value = CacheConfig.SVG_CACHE, key = "'serverLocationsSvg'")
    @GetMapping("/svg/server-locations")
    public ResponseEntity<String> getServerLocationsSvg() {
        return svgResponse(generateServerLocationsSvg());
    }

    @SneakyThrows
    public SvgGenerator generateServerLocationsSvg() {
        Map<String, Long> data = getGroupedAndSortedData(
                MetricsDTO::getLocation,
                Map.Entry.<String, Long>comparingByValue().reversed()
        );

        return new CircleDistributionSvg(data, "", true);
    }

    @Cacheable(value = CacheConfig.SVG_CACHE, key = "'javaVersionsSvg'")
    @GetMapping("/svg/java-versions")
    public ResponseEntity<String> getJavaVersionsSvg() {
        return svgResponse(generateJavaVersionsSvg());
    }

    @SneakyThrows
    public SvgGenerator generateJavaVersionsSvg() {
        Map<String, Long> data = getGroupedAndSortedData(
                MetricsDTO::getJavaVersion,
                Map.Entry.comparingByKey(Comparator.comparing(ComparableVersion::new).reversed())
        );

        return new BarDistributionSvg(data, "");
    }

    @Cacheable(value = CacheConfig.SVG_CACHE, key = "'coreCountsSvg'")
    @GetMapping("/svg/core-counts")
    public ResponseEntity<String> getCoreCountsSvg() {
        return svgResponse(generateCoreCountsSvg());
    }

    @SneakyThrows
    public SvgGenerator generateCoreCountsSvg() {
        Map<String, Long> data = getGroupedAndSortedData(
                metricsDTO -> String.valueOf(metricsDTO.getCpuCores()),
                Comparator.<Map.Entry<String, Long>>comparingInt(e -> Integer.parseInt(e.getKey())).reversed()
        );

        return new BarDistributionSvg(data, " cores");
    }

    @Cacheable(value = CacheConfig.SVG_CACHE, key = "'systemArchsSvg'")
    @GetMapping("/svg/system-archs")
    public ResponseEntity<String> getSystemArchsSvg() {
        return svgResponse(generateSystemArchsSvg());
    }

    @SneakyThrows
    public SvgGenerator generateSystemArchsSvg() {
        Map<String, Long> data = getGroupedAndSortedData(
                MetricsDTO::getOsArchitecture,
                Map.Entry.<String, Long>comparingByValue().reversed()
        );

        return new BarDistributionSvg(data, "");
    }

    @Cacheable(value = CacheConfig.SVG_CACHE, key = "'operationSystemsSvg'")
    @GetMapping("/svg/operation-systems")
    public ResponseEntity<String> getOperationSystemsSvg() {
        return svgResponse(generateOperationSystemsSvg());
    }

    @SneakyThrows
    public SvgGenerator generateOperationSystemsSvg() {
        Map<String, Long> data = getGroupedAndSortedData(
                MetricsDTO::getOsName,
                Map.Entry.<String, Long>comparingByValue().reversed()
        );

        return new CircleDistributionSvg(data, "", true);
    }

    private <T> Map<String, Long> getGroupedAndSortedData(Function<MetricsDTO, T> classifier,
                                                          Comparator<Map.Entry<String, Long>> sorter) {
        return metricsService.getMetrics(1, ChronoUnit.HOURS).stream()
                .collect(Collectors.groupingBy(
                        m -> String.valueOf(classifier.apply(m)),
                        Collectors.counting()
                ))
                .entrySet().stream()
                .sorted(sorter)
                .collect(Collectors.toMap(
                        Map.Entry::getKey,
                        Map.Entry::getValue,
                        (a, b) -> a,
                        LinkedHashMap::new
                ));
    }

    @SneakyThrows
    private ResponseEntity<String> svgResponse(SvgGenerator svg) {
        return ResponseEntity.ok()
                .contentType(MediaType.valueOf("image/svg+xml"))
                .body(svg.generate());
    }
}