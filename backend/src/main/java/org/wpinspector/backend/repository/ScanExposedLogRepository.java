package org.wpinspector.backend.repository;

import org.wpinspector.backend.entity.ScanExposedLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ScanExposedLogRepository extends JpaRepository<ScanExposedLog, Long> {
    List<ScanExposedLog> findByScanId(Long scanId);
}
