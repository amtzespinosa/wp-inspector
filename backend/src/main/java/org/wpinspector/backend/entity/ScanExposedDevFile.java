package org.wpinspector.backend.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "scan_exposed_dev_files")
@Getter @Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ScanExposedDevFile {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "scan_id", nullable = false)
    private Long scanId;

    private String path;

    private String url;

    private Integer httpStatus;

    @Column(columnDefinition = "TEXT")
    private String snippet;

    private LocalDateTime createdAt;
}