package org.wpinspector.backend.repository;

import org.wpinspector.backend.entity.ScanResult;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ScanResultRepository extends JpaRepository<ScanResult, Long> {
    List<ScanResult> findAllByOrderByCreatedAtDesc(org.springframework.data.domain.Pageable pageable);
}
