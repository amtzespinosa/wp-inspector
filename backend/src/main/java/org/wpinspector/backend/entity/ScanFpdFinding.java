package org.wpinspector.backend.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import java.time.LocalDateTime;

@Entity
@Table(name = "scan_fpd_findings")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ScanFpdFinding {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "scan_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private ScanResult scan;

    @Column(name = "path", nullable = false)
    private String path;

    @Column(name = "pattern_matched")
    private String patternMatched;

    @Column(name = "snippet", columnDefinition = "TEXT")
    private String snippet;

    @Column(name = "created_at", insertable = false, updatable = false)
    private LocalDateTime createdAt;
}
