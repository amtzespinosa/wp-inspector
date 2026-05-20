package org.wpinspector.backend.service;

import lombok.RequiredArgsConstructor;
import org.wpinspector.backend.entity.ScanLog;
import org.wpinspector.backend.entity.ScanResult;
import org.wpinspector.backend.repository.ScanLogRepository;
import org.springframework.stereotype.Service;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Service
@RequiredArgsConstructor
public class ScanLogService {

    private static final Logger log = LoggerFactory.getLogger(ScanLogService.class);

    private final ScanLogRepository scanLogRepository;

    public void info(ScanResult scan, String message) {
        log(scan, "INFO", message);
    }

    public void warn(ScanResult scan, String message) {
        log(scan, "WARN", message);
    }

    public void error(ScanResult scan, String message) {
        log(scan, "ERROR", message);
    }

    private void log(ScanResult scan, String level, String message) {
        if (scan == null || message == null || message.isBlank()) {
            return;
        }
        switch (level) {
            case "ERROR" -> log.error("[scan:{}] {}", scan.getId(), message);
            case "WARN" -> log.warn("[scan:{}] {}", scan.getId(), message);
            default -> log.info("[scan:{}] {}", scan.getId(), message);
        }
        ScanLog entry = ScanLog.builder()
                .scan(scan)
                .level(level)
                .message(message)
                .build();
        scanLogRepository.save(entry);
    }
}
