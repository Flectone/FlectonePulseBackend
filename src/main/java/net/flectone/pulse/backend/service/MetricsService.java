package net.flectone.pulse.backend.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.flectone.pulse.backend.dto.FieldCount;
import net.flectone.pulse.backend.dto.MetricsDTO;
import net.flectone.pulse.backend.dto.StringCount;
import net.flectone.pulse.backend.dto.TimeCount;
import net.flectone.pulse.backend.model.ServerMetrics;
import net.flectone.pulse.backend.repository.MetricsRepository;
import net.flectone.pulse.backend.util.constant.MetricField;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class MetricsService {

    private final MetricsRepository metricsRepository;
    private final ObjectMapper objectMapper;

    public void saveMetrics(MetricsDTO requestDTO) {
        String modules;
        String jitMetrics = null;

        try {
            modules = objectMapper.writeValueAsString(requestDTO.getModules());
            if (requestDTO.getJitMetrics() != null && !requestDTO.getJitMetrics().isEmpty()) {
                jitMetrics = objectMapper.writeValueAsString(requestDTO.getJitMetrics());
            }
        } catch (JsonProcessingException e) {
            throw new RuntimeException(e);
        }

        ServerMetrics serverMetrics = new ServerMetrics();
        serverMetrics.setServerCore(requestDTO.getServerCore());
        serverMetrics.setServerVersion(requestDTO.getServerVersion());
        serverMetrics.setOsName(requestDTO.getOsName());
        serverMetrics.setOsVersion(requestDTO.getOsVersion());
        serverMetrics.setOsArchitecture(requestDTO.getOsArchitecture());
        serverMetrics.setJavaVersion(requestDTO.getJavaVersion());
        serverMetrics.setCpuCores(requestDTO.getCpuCores());
        serverMetrics.setTotalRAM(requestDTO.getTotalRAM());
        serverMetrics.setLocation(requestDTO.getLocation());
        serverMetrics.setProjectVersion(requestDTO.getProjectVersion());
        serverMetrics.setProjectLanguage(requestDTO.getProjectLanguage());
        serverMetrics.setOnlineMode(requestDTO.getOnlineMode());
        serverMetrics.setProxyMode(requestDTO.getProxyMode());
        serverMetrics.setDatabaseMode(requestDTO.getDatabaseMode());
        serverMetrics.setPlayerCount(requestDTO.getPlayerCount());
        serverMetrics.setModules(modules);
        serverMetrics.setJitMetrics(jitMetrics);
        serverMetrics.setCreatedAt(requestDTO.getCreatedAt());

        metricsRepository.save(serverMetrics);
    }

    public List<? extends FieldCount<?>> getMetricsField(MetricField metricField, int amount, ChronoUnit chronoUnit) {
        Instant timestampAfter = Instant.now().minus(amount, chronoUnit);

        return switch (metricField) {
            case SERVER_CORE -> metricsRepository.countServerCoresAfter(timestampAfter);
            case SERVER_VERSION -> metricsRepository.countServerVersionsAfter(timestampAfter);
            case OS_NAME -> metricsRepository.countOsNamesAfter(timestampAfter);
            case OS_VERSION -> metricsRepository.countOsVersionsAfter(timestampAfter);
            case OS_ARCHITECTURE -> metricsRepository.countOsArchitecturesAfter(timestampAfter);
            case JAVA_VERSION -> metricsRepository.countJavaVersionsAfter(timestampAfter);
            case CPU_CORES -> metricsRepository.countCpuCoresAfter(timestampAfter);
            case TOTAL_RAM -> metricsRepository.countTotalRamAfter(timestampAfter);
            case LOCATION -> metricsRepository.countLocationsAfter(timestampAfter);
            case PROJECT_VERSION -> metricsRepository.countProjectVersionsAfter(timestampAfter);
            case PROJECT_LANGUAGE -> metricsRepository.countProjectLanguagesAfter(timestampAfter);
            case ONLINE_MODE -> metricsRepository.countOnlineModesAfter(timestampAfter);
            case PROXY_MODE -> metricsRepository.countProxyModesAfter(timestampAfter);
            case DATABASE_MODE -> metricsRepository.countDatabaseModesAfter(timestampAfter);
            case PLAYER_COUNT -> metricsRepository.countPlayerAfter(timestampAfter);
            case PLAYER_COUNT_BY_SERVER_CORE -> metricsRepository.sumPlayersByServerCore(timestampAfter);
            case MODULES -> metricsRepository.countModulesAfter(timestampAfter).stream()
                    .map(this::parseModules)
                    .flatMap(m -> m.entrySet().stream())
                    .collect(Collectors.groupingBy(
                            Map.Entry::getKey,
                            Collectors.summingLong(e -> "true".equals(e.getValue()) ? 1 : 0)
                    ))
                    .entrySet().stream()
                    .map(entry -> new StringCount(entry.getKey(), entry.getValue()))
                    .toList();
        };
    }

    public List<TimeCount> getServerCount(Instant startTime, Instant endTime) {
        return metricsRepository.countServersInRange(startTime, endTime).stream()
                .map(row -> new TimeCount(
                        (String) row[0],
                        ((Number) row[1]).longValue()
                ))
                .toList();
    }

    public List<TimeCount> getPlayerCount(Instant startTime, Instant endTime) {
        return metricsRepository.countPlayersInRange(startTime, endTime).stream()
                .map(row -> new TimeCount(
                        (String) row[0],
                        ((Number) row[1]).longValue()
                ))
                .toList();
    }

    private Map<String, String> parseModules(String json) {
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (JsonProcessingException e) {
            throw new RuntimeException(e);
        }
    }
}