package net.flectone.pulse.backend.model;

import jakarta.persistence.*;
import lombok.Data;

import java.time.Instant;

@Entity
@Table(name = "editor_trial", indexes = {
        @Index(name = "idx_editor_trial_first_ip", columnList = "first_ip")
})
@Data
public class EditorTrial {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "server_uuid", nullable = false, unique = true, length = 64)
    private String serverUuid;

    @Column(name = "first_ip", length = 64)
    private String firstIp;

    @Column(name = "last_ip", length = 64)
    private String lastIp;

    @Column(name = "used_applies", nullable = false)
    private int usedApplies = 0;

    @Column(name = "max_applies", nullable = false)
    private int maxApplies = 3;

    @Column(nullable = false, columnDefinition = "TINYINT(1) NOT NULL DEFAULT 1")
    private boolean valid = true;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "last_used_at")
    private Instant lastUsedAt;

    public int getRemainingApplies() {
        if (!valid) {
            return 0;
        }
        return Math.max(0, maxApplies - usedApplies);
    }

}
