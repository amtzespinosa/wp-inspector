package org.wpinspector.backend.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

@Entity
@Table(name = "scan_plugins")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ScanPlugin {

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

    //url TEXT,
    @Column(name = "url")
    private String url;

    //repo_url TEXT
    @Column(name = "repo_url")
    private String repoUrl;

    @Column(name = "readme_url")
    private String readmeUrl;


}
