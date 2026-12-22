package net.flectone.pulse.backend.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.Map;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class MetricsDTO {

    private String serverUUID;
    private String serverCore;
    private String serverVersion;
    private String osName;
    private String osVersion;
    private String osArchitecture;
    private String javaVersion;
    private int cpuCores;
    private long totalRAM;
    private String location;
    private String projectVersion;
    private String projectLanguage;
    private String onlineMode;
    private String proxyMode;
    private String databaseMode;
    private int playerCount;
    private Map<String, String> modules;
    private Instant createdAt;
    private Map<String, Object> jitMetrics;

    public MetricsDTO(
            String serverUUID,
            String serverCore,
            String serverVersion,
            String osName,
            String osVersion,
            String osArchitecture,
            String javaVersion,
            int cpuCores,
            long totalRAM,
            String location,
            String projectVersion,
            String projectLanguage,
            String onlineMode,
            String proxyMode,
            String databaseMode,
            int playerCount,
            Map<String, String> modules,
            Instant createdAt
    ) {
        this(
                serverUUID,
                serverCore,
                serverVersion,
                osName,
                osVersion,
                osArchitecture,
                javaVersion,
                cpuCores,
                totalRAM,
                location,
                projectVersion,
                projectLanguage,
                onlineMode,
                proxyMode,
                databaseMode,
                playerCount,
                modules,
                createdAt,
                null
        );
    }

}