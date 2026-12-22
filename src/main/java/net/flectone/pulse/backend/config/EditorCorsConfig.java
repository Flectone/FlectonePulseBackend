package net.flectone.pulse.backend.config;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.List;

@Configuration
@RequiredArgsConstructor
public class EditorCorsConfig implements WebMvcConfigurer {

    private final EditorProperties editorProperties;

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        List<String> origins = editorProperties.getAllowedOrigins();
        if (origins == null || origins.isEmpty()) {
            return;
        }

        registry.addMapping("/api/pulse/editor/**")
                .allowedOrigins(origins.toArray(String[]::new))
                .allowedMethods("GET", "POST", "PATCH", "OPTIONS")
                .allowedHeaders("Content-Type", "Authorization", "X-Admin-Token", "X-Patch-Secret")
                .maxAge(3600);
    }

}
