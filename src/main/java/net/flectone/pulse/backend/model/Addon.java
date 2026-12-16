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

    @Column(columnDefinition = "TEXT", nullable = false)
    private String descriptionRu;

    @Column(columnDefinition = "TEXT", nullable = false)
    private String descriptionEn;

    @Column(nullable = false)
    private String githubUrl;

    private String modrinthUrl;

}
