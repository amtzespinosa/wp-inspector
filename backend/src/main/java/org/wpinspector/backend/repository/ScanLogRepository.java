package org.wpinspector.backend.repository;

import org.wpinspector.backend.entity.ScanLog;
import org.wpinspector.backend.entity.ScanResult;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ScanLogRepository extends JpaRepository<ScanLog, Long> {
    List<ScanLog> findByScanOrderByCreatedAtAsc(ScanResult scan);
}
