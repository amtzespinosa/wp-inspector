package org.wpinspector.backend.repository;

import org.wpinspector.backend.entity.ScanHeader;
import org.wpinspector.backend.entity.ScanResult;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ScanHeaderRepository extends JpaRepository<ScanHeader, Long> {
    List<ScanHeader> findByScan(ScanResult scan);
}
