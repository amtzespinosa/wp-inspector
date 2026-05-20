package org.wpinspector.backend.repository;

import org.wpinspector.backend.entity.ScanResult;
import org.wpinspector.backend.entity.ScanUser;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ScanUserRepository extends JpaRepository<ScanUser, Long> {
    List<ScanUser> findByScan(ScanResult scan);
}
