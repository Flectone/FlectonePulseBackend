package net.flectone.pulse.backend.scheduler;

import lombok.RequiredArgsConstructor;
import net.flectone.pulse.backend.service.EditorService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class EditorTokenExpirationScheduler {

    private final EditorService editorService;

    @Scheduled(fixedRate = 900_000)
    public void markExpiredTokensInvalid() {
        editorService.expireOutdatedTokens();
    }

}
