package net.flectone.pulse.backend.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
public class EditorApiException extends RuntimeException {

    private final HttpStatus status;
    private final String code;
    private final Integer trialRemaining;
    private final Integer trialLimit;

    public EditorApiException(HttpStatus status, String code, String message) {
        this(status, code, message, null, null);
    }

    public EditorApiException(HttpStatus status, String code, String message, Integer trialRemaining, Integer trialLimit) {
        super(message);
        this.status = status;
        this.code = code;
        this.trialRemaining = trialRemaining;
        this.trialLimit = trialLimit;
    }

}
