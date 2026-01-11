package net.flectone.pulse.backend.dto;

public record IntegerCount(
        Integer value,
        Long count
) implements FieldCount<Integer> {
}
