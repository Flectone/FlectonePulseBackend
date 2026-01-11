package net.flectone.pulse.backend.util.constant;

import java.util.Arrays;
import java.util.Map;
import java.util.stream.Collectors;

public enum MetricField {

    SERVER_CORE,
    SERVER_VERSION,
    OS_NAME,
    OS_VERSION,
    OS_ARCHITECTURE,
    JAVA_VERSION,
    CPU_CORES,
    TOTAL_RAM,
    LOCATION,
    PROJECT_VERSION,
    PROJECT_LANGUAGE,
    ONLINE_MODE,
    PROXY_MODE,
    DATABASE_MODE,
    PLAYER_COUNT,
    PLAYER_COUNT_BY_SERVER_CORE,
    MODULES;

    private static final Map<String, MetricField> camelNameMetrics = Arrays.stream(MetricField.values())
            .collect(Collectors.toUnmodifiableMap(
                    metricField -> metricField.name().replace("_", "").toLowerCase(),
                    metricField -> metricField
            ));

    public static MetricField fromString(String string) {
        MetricField metricField = camelNameMetrics.get(string.toLowerCase());
        if (metricField != null) return metricField;

        return MetricField.valueOf(string.toUpperCase());
    }


}
