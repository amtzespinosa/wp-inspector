package org.wpinspector.backend.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

@Entity
@Table(name = "scan_headers")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ScanHeader {

    //id BIGSERIAL PRIMARY KEY,
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    //scan_id BIGINT NOT NULL REFERENCES scan_results(id) ON DELETE CASCADE,
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "scan_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private ScanResult scan;

    //header_name VARCHAR(255) NOT NULL,
    @Column(name = "header_name", length = 255, nullable = false)
    private String headerName;

    //header_value TEXT,
    @Column(name = "header_value")
    private String headerValue;


}
