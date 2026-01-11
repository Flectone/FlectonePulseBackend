package net.flectone.pulse.backend.dto;

public record StringCount(
        String value,
        Long count
) implements FieldCount<String> {

    public StringCount(Object value, Long count) {
        this(String.valueOf(value), count);
    }

}
