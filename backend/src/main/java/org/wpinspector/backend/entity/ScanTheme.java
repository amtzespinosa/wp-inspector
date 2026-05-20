package org.wpinspector.backend.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

@Entity
@Table(name = "scan_themes")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ScanTheme {

    //id BIGSERIAL PRIMARY KEY,
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    //scan_id BIGINT NOT NULL REFERENCES scan_results(id) ON DELETE CASCADE,
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "scan_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private ScanResult scan;

    //name VARCHAR(255) NOT NULL,
    @Column(name = "name", length = 255, nullable = false)
    private String name;

    //slug VARCHAR(255),
    @Column(name = "slug", length = 255)
    private String slug;

    //version VARCHAR(50),
    @Column(name = "version", length = 50)
    private String version;

    //active BOOLEAN DEFAULT FALSE,
    @Builder.Default
    @Column(name = "active")
    private boolean active = false;

    //url TEXT,
    @Column(name = "url")
    private String url;


}
