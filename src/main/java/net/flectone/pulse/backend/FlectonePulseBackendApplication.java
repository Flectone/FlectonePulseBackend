package net.flectone.pulse.backend;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@EnableScheduling
@SpringBootApplication
public class FlectonePulseBackendApplication {

    public static void main(String[] args) {
        SpringApplication.run(FlectonePulseBackendApplication.class, args);
    }

}
