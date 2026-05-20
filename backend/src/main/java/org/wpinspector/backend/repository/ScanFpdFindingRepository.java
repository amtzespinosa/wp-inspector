package org.wpinspector.backend.repository;

import org.wpinspector.backend.entity.ScanFpdFinding;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ScanFpdFindingRepository extends JpaRepository<ScanFpdFinding, Long> {
    List<ScanFpdFinding> findByScanId(Long scanId);
}
