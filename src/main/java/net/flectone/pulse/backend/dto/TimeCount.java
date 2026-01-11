package net.flectone.pulse.backend.dto;

import java.time.Instant;

public record TimeCount(
        Instant value,
        Long count
) implements FieldCount<Instant> {

    public TimeCount(String value, Long count) {
        this(Instant.parse(value), count);
    }

}
