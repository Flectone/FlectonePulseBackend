package net.flectone.pulse.backend.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import net.flectone.pulse.backend.dto.MetricsDTO;
import net.flectone.pulse.backend.model.ServerMetrics;
import net.flectone.pulse.backend.repository.MetricsRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class MetricsServiceTest {

    private MetricsRepository metricsRepository;
    private ObjectMapper objectMapper;
    private MetricsService metricsService;

    @BeforeEach
    void setUp() {
        this.metricsRepository = mock(MetricsRepository.class);
        this.objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());
        this.metricsService = new MetricsService(metricsRepository, objectMapper);
    }

    @Test
    void saveMetricsAcceptsLegacyPayloadWithoutJitMetrics() throws Exception {
        String legacyJson = """
                {
                  "serverUUID": "srv-1",
                  "serverCore": "Paper",
                  "serverVersion": "1.21.4",
                  "osName": "Linux",
                  "osVersion": "6.8",
                  "osArchitecture": "amd64",
                  "javaVersion": "21",
                  "cpuCores": 8,
                  "totalRAM": 8589934592,
                  "projectVersion": "1.15.2",
                  "projectLanguage": "en_us",
                  "onlineMode": "True",
                  "proxyMode": "None",
                  "databaseMode": "H2",
                  "playerCount": 12,
                  "modules": {"chat": "true"},
                  "createdAt": "2026-12-22T20:00:00Z"
                }
                """;

        MetricsDTO dto = objectMapper.readValue(legacyJson, MetricsDTO.class);
        assertNull(dto.getJitMetrics());

        metricsService.saveMetrics(dto);

        ArgumentCaptor<ServerMetrics> captor = ArgumentCaptor.forClass(ServerMetrics.class);
        verify(metricsRepository).save(captor.capture());

        ServerMetrics saved = captor.getValue();
        assertEquals("Paper", saved.getServerCore());
        assertEquals("{\"chat\":\"true\"}", saved.getModules());
        assertNull(saved.getJitMetrics());
    }

    @Test
    void saveMetricsPersistsOptionalJitMetricsJson() throws Exception {
        String payloadWithJit = """
                {
                  "serverUUID": "srv-2",
                  "serverCore": "Paper",
                  "serverVersion": "26.4.1",
                  "osName": "Linux",
                  "osVersion": "6.8",
                  "osArchitecture": "amd64",
                  "javaVersion": "25",
                  "cpuCores": 16,
                  "totalRAM": 17179869184,
                  "projectVersion": "1.15.3",
                  "projectLanguage": "ru_ru",
                  "onlineMode": "True",
                  "proxyMode": "Velocity",
                  "databaseMode": "MYSQL",
                  "playerCount": 42,
                  "modules": {"chat": "true"},
                  "createdAt": "2026-12-22T20:00:00Z",
                  "jitMetrics": {
                    "schemaVersion": 1,
                    "intervalMs": 3600000,
                    "emptyDefaultTagsEngine": true,
                    "renders": {"plain": 10, "tier2Dynamic": 500, "adventureFallback": 2},
                    "jit": {"activeClasses": 14, "rejects": {"POLY_SITE": 1}},
                    "deopt": {"tier2ToTier1": 1, "toPermanent": 0},
                    "fallbacks": {"MODIFYING_TAG": 2}
                  }
                }
                """;

        MetricsDTO dto = objectMapper.readValue(payloadWithJit, MetricsDTO.class);
        assertNotNull(dto.getJitMetrics());

        metricsService.saveMetrics(dto);

        ArgumentCaptor<ServerMetrics> captor = ArgumentCaptor.forClass(ServerMetrics.class);
        verify(metricsRepository).save(captor.capture());

        ServerMetrics saved = captor.getValue();
        assertNotNull(saved.getJitMetrics());

        @SuppressWarnings("unchecked")
        Map<String, Object> parsed = objectMapper.readValue(saved.getJitMetrics(), Map.class);
        assertEquals(1, parsed.get("schemaVersion"));
        assertEquals(true, parsed.get("emptyDefaultTagsEngine"));
    }

}
