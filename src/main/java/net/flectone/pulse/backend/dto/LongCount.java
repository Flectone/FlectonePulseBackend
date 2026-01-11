package net.flectone.pulse.backend.dto;

public record LongCount(
        Long value,
        Long count
) implements FieldCount<Long> {
}
