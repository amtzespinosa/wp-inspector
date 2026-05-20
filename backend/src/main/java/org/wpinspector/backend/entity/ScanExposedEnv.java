package org.wpinspector.backend.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "scan_exposed_env")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ScanExposedEnv {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "scan_id", nullable = false)
    private ScanResult scan;

    @Column(nullable = false)
    private String path;

    @Column(nullable = false)
    private String url;

    private Integer httpStatus;

    @Column(columnDefinition = "TEXT")
    private String snippet;

    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();
}
