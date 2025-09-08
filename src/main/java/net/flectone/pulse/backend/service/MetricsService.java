package net.flectone.pulse.backend.service;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import lombok.RequiredArgsConstructor;
import net.flectone.pulse.backend.dto.MetricsDTO;
import net.flectone.pulse.backend.model.ServerMetrics;
import net.flectone.pulse.backend.repository.MetricsRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class MetricsService {

    private final MetricsRepository metricsRepository;
    private final Gson gson;

    @Transactional
    public void saveMetrics(MetricsDTO requestDTO) {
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
        serverMetrics.setModules(gson.toJson(requestDTO.getModules()));
        serverMetrics.setCreatedAt(requestDTO.getCreatedAt());

        metricsRepository.save(serverMetrics);
    }

    public List<MetricsDTO> getMetrics(int amount, ChronoUnit chronoUnit) {
        Instant timestampFrom = Instant.now().minus(amount, chronoUnit);
        return metricsRepository.findByCreatedAtAfter(timestampFrom).stream()
                .map(this::convertToResponse)
                .toList();
    }

    private MetricsDTO convertToResponse(ServerMetrics serverMetrics) {
        return new MetricsDTO(
                "",
                serverMetrics.getServerCore(),
                serverMetrics.getServerVersion(),
                serverMetrics.getOsName(),
                serverMetrics.getOsVersion(),
                serverMetrics.getOsArchitecture(),
                serverMetrics.getJavaVersion(),
                serverMetrics.getCpuCores(),
                serverMetrics.getTotalRAM(),
                serverMetrics.getLocation(),
                serverMetrics.getProjectVersion(),
                serverMetrics.getProjectLanguage(),
                serverMetrics.getOnlineMode(),
                serverMetrics.getProxyMode(),
                serverMetrics.getDatabaseMode(),
                serverMetrics.getPlayerCount(),
                gson.fromJson(serverMetrics.getModules(), new TypeToken<Map<String, String>>() {}.getType()),
                serverMetrics.getCreatedAt()
        );
    }
}