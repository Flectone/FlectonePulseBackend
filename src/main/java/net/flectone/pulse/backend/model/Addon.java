package net.flectone.pulse.backend.model;

import jakarta.persistence.*;
import lombok.Data;

@Entity
@Data
public class Addon {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    private String author;

    private String avatarUrl;

    @Column(columnDefinition = "TEXT", nullable = false)
    private String descriptionRu;

    @Column(columnDefinition = "TEXT", nullable = false)
    private String descriptionEn;

    private String projectUrl;

    @Column(nullable = false, columnDefinition = "TINYINT(1) NOT NULL DEFAULT 1")
    private boolean valid = true;

}
