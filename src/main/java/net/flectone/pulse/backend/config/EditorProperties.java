package net.flectone.pulse.backend.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Data
@Component
@ConfigurationProperties(prefix = "editor")
public class EditorProperties {

    private String adminToken = "";
    private String webBaseUrl = "https://flectone.net";
    private int trialMaxApplies = 3;
    private int trialMaxServersPerIp = 5;
    private int trialMaxSessionsPerIpPerDay = 10;
    private int sessionTtlMinutes = 30;
    private int patchTtlMinutes = 30;
    private int defaultMaxServers = 3;
    private List<String> allowedOrigins = new ArrayList<>(List.of("https://flectone.net"));

}
