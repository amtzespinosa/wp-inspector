package org.wpinspector.backend.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "db_dump_findings")
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor @Builder
public class DatabaseDumpFinding {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long scanId;

    private String url;

    private Integer httpStatus;

    private Long contentLength;

    private Boolean looksLikeDatabaseDump;

    @Column(length = 500)
    private String detectionReason;
}
