package org.wpinspector.backend.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

@Entity
@Table(name = "scan_users")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ScanUser {

    //id BIGSERIAL PRIMARY KEY,
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    //scan_id BIGINT NOT NULL REFERENCES scan_results(id) ON DELETE CASCADE,
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "scan_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private ScanResult scan;

    //username VARCHAR(255) NOT NULL,
    @Column(name = "username", length = 255, nullable = false)
    private String username;

    //display_name VARCHAR(255),
    @Column(name = "display_name", length = 255)
    private String displayName;
}
