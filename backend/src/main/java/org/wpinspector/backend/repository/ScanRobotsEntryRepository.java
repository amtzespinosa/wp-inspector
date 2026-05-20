package org.wpinspector.backend.repository;

import org.wpinspector.backend.entity.ScanRobotsEntry;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ScanRobotsEntryRepository extends JpaRepository<ScanRobotsEntry, Long> {
    List<ScanRobotsEntry> findByScanResultId(Long scanResultId);
}
