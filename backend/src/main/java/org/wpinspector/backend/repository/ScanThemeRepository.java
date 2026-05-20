package org.wpinspector.backend.repository;

import org.wpinspector.backend.entity.ScanResult;
import org.wpinspector.backend.entity.ScanTheme;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ScanThemeRepository extends JpaRepository<ScanTheme, Long> {
    List<ScanTheme> findByScan(ScanResult scan);
    long countByScan(ScanResult scan);
}
