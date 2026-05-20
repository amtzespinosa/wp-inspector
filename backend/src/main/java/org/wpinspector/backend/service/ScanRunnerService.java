package org.wpinspector.backend.service;

import lombok.RequiredArgsConstructor;
import org.wpinspector.backend.entity.ScanResult;
import org.wpinspector.backend.repository.ScanResultRepository;
import org.wpinspector.backend.service.scanner.WPScanEngine;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.LocalDateTime;
import java.time.Duration;

@Service
@RequiredArgsConstructor
public class ScanRunnerService {

    private static final Logger log = LoggerFactory.getLogger(ScanRunnerService.class);

    private final ScanResultRepository scanResultRepository;
    private final WPScanEngine wpScanEngine;
    private final ScanLogService scanLogService;

    @Async
    public void startScan(Long scanResultId) {
        ScanResult scanResult = scanResultRepository.findById(scanResultId)
                .orElseThrow(() -> new RuntimeException("Scan not found"));

        scanResult.setStatus("RUNNING");
        if (scanResult.getStartedAt() == null) {
            scanResult.setStartedAt(LocalDateTime.now());
        }
        scanResultRepository.save(scanResult);

        scanLogService.info(scanResult, "Scan started.");

        try {
            wpScanEngine.scan(scanResult);
            scanResult.setStatus("FINISHED");
            scanLogService.info(scanResult, "Scan finished.");
        } catch (Exception e) {
            log.error("Scan {} failed", scanResultId, e);
            scanResult.setStatus("FAILED");
            scanLogService.error(scanResult, "Scan failed: " + e.getMessage());
        } finally {
            scanResult.setFinishedAt(LocalDateTime.now());
            if (scanResult.getStartedAt() != null) {
                long seconds = Duration.between(
                        scanResult.getStartedAt(),
                        scanResult.getFinishedAt()
                ).getSeconds();
                if (seconds < 1) {
                    seconds = 1;
                }
                if (scanResult.getDurationSeconds() == null || scanResult.getDurationSeconds() == 0) {
                    scanResult.setDurationSeconds(seconds);
                }
            }
            scanResultRepository.save(scanResult);
        }
    }
}
