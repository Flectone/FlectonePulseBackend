package net.flectone.pulse.backend.handler;

import net.flectone.pulse.backend.exception.EditorApiException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.LinkedHashMap;
import java.util.Map;

@RestControllerAdvice
public class GlobalExceptionController {

    @ResponseStatus(HttpStatus.BAD_REQUEST)
    @ExceptionHandler(IllegalArgumentException.class)
    public Map<String, String> handleException(IllegalArgumentException exception) {
        String message = exception.getMessage() != null ? exception.getMessage() : "Bad request";
        return Map.of("error", message);
    }

    @ExceptionHandler(EditorApiException.class)
    public ResponseEntity<Map<String, Object>> handleEditorException(EditorApiException exception) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("code", exception.getCode());
        body.put("error", exception.getMessage() != null ? exception.getMessage() : "Editor request failed");

        if (exception.getTrialRemaining() != null) {
            body.put("trialRemaining", exception.getTrialRemaining());
        }

        if (exception.getTrialLimit() != null) {
            body.put("trialLimit", exception.getTrialLimit());
        }

        return ResponseEntity.status(exception.getStatus()).body(body);
    }

}
