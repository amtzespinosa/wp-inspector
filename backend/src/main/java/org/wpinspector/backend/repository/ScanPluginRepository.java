package org.wpinspector.backend.repository;

import org.wpinspector.backend.entity.ScanPlugin;
import org.wpinspector.backend.entity.ScanResult;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ScanPluginRepository extends JpaRepository<ScanPlugin, Long> {
    List<ScanPlugin> findByScan(ScanResult scan);
    long countByScan(ScanResult scan);
}
