package org.wpinspector.backend.repository;

import org.wpinspector.backend.entity.ScanExposedEnv;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ScanExposedEnvRepository extends JpaRepository<ScanExposedEnv, Long> {
    List<ScanExposedEnv> findByScanId(Long scanId);
}
