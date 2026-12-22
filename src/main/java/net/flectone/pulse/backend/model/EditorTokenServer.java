package net.flectone.pulse.backend.model;

import jakarta.persistence.*;
import lombok.Data;

import java.time.Instant;

@Entity
@Table(
        name = "editor_token_server",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_editor_token_server", columnNames = {"token_id", "server_uuid"})
        }
)
@Data
public class EditorTokenServer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "token_id", nullable = false)
    private Long tokenId;

    @Column(name = "server_uuid", nullable = false, length = 64)
    private String serverUuid;

    @Column(name = "first_seen_at", nullable = false)
    private Instant firstSeenAt;

    @Column(name = "last_seen_at", nullable = false)
    private Instant lastSeenAt;

}
