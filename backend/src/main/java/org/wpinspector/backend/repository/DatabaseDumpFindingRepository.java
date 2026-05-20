package org.wpinspector.backend.repository;

import org.wpinspector.backend.entity.DatabaseDumpFinding;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface DatabaseDumpFindingRepository extends JpaRepository<DatabaseDumpFinding, Long> {
    List<DatabaseDumpFinding> findByScanId(Long scanId);
}
