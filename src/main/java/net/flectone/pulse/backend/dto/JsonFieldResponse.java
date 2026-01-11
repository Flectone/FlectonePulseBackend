package net.flectone.pulse.backend.dto;

import java.util.List;

public record JsonFieldResponse(Integer count, List<? extends FieldCount<?>> values) {
}
