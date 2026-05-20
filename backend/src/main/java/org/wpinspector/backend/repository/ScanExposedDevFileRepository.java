package org.wpinspector.backend.repository;

import org.wpinspector.backend.entity.ScanExposedDevFile;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ScanExposedDevFileRepository extends JpaRepository<ScanExposedDevFile, Long> {
}
