package net.flectone.pulse.backend.dto.editor;

import java.util.List;
import java.util.Map;

public record EditorSessionCreateRequest(
        String serverUuid,
        String projectVersion,
        String serverCore,
        String serverVersion,
        String platform,
        String locale,
        List<String> plugins,
        Map<String, Object> bundle
) {
}
