package org.wpinspector.backend.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "scan_robots_entries")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ScanRobotsEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "scan_result_id", nullable = false)
    private ScanResult scanResult;

    @Column(name = "directive", length = 20)
    private String directive;

    @Column(name = "value", length = 255)
    private String value;

    @Builder.Default
    @Column(name = "critical", nullable = false)
    private Boolean critical = false;
}
