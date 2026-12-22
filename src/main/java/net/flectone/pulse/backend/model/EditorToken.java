package net.flectone.pulse.backend.model;

import jakarta.persistence.*;
import lombok.Data;

import java.time.Instant;

@Entity
@Table(name = "editor_token", indexes = {
        @Index(name = "idx_editor_token_discord_user", columnList = "discord_user_id"),
        @Index(name = "idx_editor_token_valid_expires", columnList = "valid, expires_at")
})
@Data
public class EditorToken {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "token_hash", nullable = false, unique = true, length = 64)
    private String tokenHash;

    @Column(name = "token_prefix", nullable = false, length = 16)
    private String tokenPrefix;

    @Column(length = 128)
    private String label;

    @Column(name = "discord_user_id", length = 64)
    private String discordUserId;

    @Column(name = "max_servers", nullable = false)
    private int maxServers = 3;

    @Column(name = "expires_at")
    private Instant expiresAt;

    @Column(nullable = false, columnDefinition = "TINYINT(1) NOT NULL DEFAULT 1")
    private boolean valid = true;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "last_used_at")
    private Instant lastUsedAt;

    public boolean isExpiredAt(Instant now) {
        return expiresAt != null && !expiresAt.isAfter(now);
    }

}
