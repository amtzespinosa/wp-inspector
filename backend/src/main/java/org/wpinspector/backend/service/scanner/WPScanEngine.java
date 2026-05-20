package org.wpinspector.backend.service.scanner;

import lombok.RequiredArgsConstructor;
import org.wpinspector.backend.entity.ScanResult;
import org.wpinspector.backend.repository.ScanResultRepository;
import org.wpinspector.backend.repository.ScanHeaderRepository;
import org.wpinspector.backend.repository.ScanUserRepository;
import org.wpinspector.backend.repository.ScanVulnerabilityRepository;
import org.wpinspector.backend.service.ScanLogService;
import org.wpinspector.backend.service.scanner.modules.*;
import org.wpinspector.backend.utils.ScanUrl;
import org.wpinspector.backend.utils.RequestsCounter;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class WPScanEngine {

    private final ScanResultRepository scanResultRepo;
    private final ScanHeaderRepository scanHeaderRepository;
    private final ScanUserRepository scanUserRepository;

    // 16/11/2025
    private final ServerFingerprintService serverFingerprintService;
    private final HeadersService headerService;

    // 23/11/2025
    private final RobotsService robotsService;
    private final ReadmeService readmeService;
    private final SitemapService sitemapService;
    private final WpJsonService wpJsonService;

    // 28/11/2025
    private final XmlRpcService xmlrpcService;
    private final DirectoryListingService directoryListingService;

    // 29/11/2025
    private final WpCronService wpCronService;
    private final UserRegistrationService userRegistrationService;

    // 06/12/2025
    private final UserEnumerationService userEnumerationService;
    private final FullPathDisclosureService fullPathDisclosureService;
    private final WpConfigService wpConfigService;
    private final PhpVersionService phpVersionService;
    private final DatabaseDumpService databaseDumpService;
    private final ExposedLogsService exposedLogsService;

    // 07/12/2025
    private final PhpInfoService phpInfoService;
    private final ExposedEnvService exposedEnvService;
    private final GitExposureService gitExposureService;
    private final WPVersionService wpVersionService;
    private final WordfenceVulnerabilityService wordfenceVulnerabilityService;
    private final WPThemeScannerService wpThemeScannerService;
    private final MustUsePluginsService mustUsePluginsService;
    private final WPPluginScannerService wpPluginScannerService;
    private final ScanScoreService scanScoreService;
    private final ScanVulnerabilityRepository scanVulnerabilityRepository;
    private final ScanLogService scanLogService;


    public void scan(ScanResult scanResult) {
        RequestsCounter.resetRequestCount();
        final ScanResult scan = scanResult;
        String url = ScanUrl.resolve(scan);

        scan.setUrl(url);
        if (scan.getStartedAt() == null) {
            scan.setStartedAt(java.time.LocalDateTime.now());
        }
        scanResultRepo.save(scan);

        long startTime = System.currentTimeMillis();

        runModule(scan, "Server fingerprint", () ->
                serverFingerprintService.fingerprint(scan));

        runModule(scan, "Headers", () -> headerService.extract(scan));

        runModule(scan, "PHP version", () -> phpVersionService.extract(scan));

        runModule(scan, "Robots", () -> robotsService.check(scan));

        runModule(scan, "Readme", () -> readmeService.check(scan));

        runModule(scan, "Sitemap", () -> sitemapService.check(scan));

        runModule(scan, "WP JSON", () -> wpJsonService.check(scan));

        runModule(scan, "XML-RPC", () -> xmlrpcService.check(scan));

        runModule(scan, "Directory listing", () ->
                directoryListingService.check(scan));

        runModule(scan, "WP-Cron", () -> wpCronService.check(scan));

        runModule(scan, "User registration", () ->
                userRegistrationService.check(scan));

        runModule(scan, "User enumeration", () ->
                userEnumerationService.enumerateUsers(scan));

        runModule(scan, "PHP info exposure", () ->
                phpInfoService.check(scan));

        runModule(scan, "Full path disclosure", () ->
                fullPathDisclosureService.check(scan));

        runModule(scan, "WP-Config exposure", () ->
                wpConfigService.check(scan));

        runModule(scan, "Database dumps", () ->
                databaseDumpService.check(scan));

        runModule(scan, "Exposed logs", () ->
                exposedLogsService.check(scan));

        runModule(scan, "Exposed env", () ->
                exposedEnvService.check(scan));

        runModule(scan, "Git exposure", () ->
                gitExposureService.check(scan));

        runModule(scan, "WordPress version", () ->
                wpVersionService.extract(scan));

        runModule(scan, "Core vulnerabilities", () ->
                wordfenceVulnerabilityService.checkCoreVulnerabilities(scan));

        // Extract site themes
        var themes = runModule(scan, "Themes discovery", () ->
                wpThemeScannerService.scanThemes(scan));
        if (themes == null) {
            themes = java.util.List.of();
        }

        runModule(scan, "Theme vulnerabilities", () ->
                wordfenceVulnerabilityService.checkThemeVulnerabilities(scan));

        runModule(scan, "MU plugins", () ->
                mustUsePluginsService.check(scan));

        // Extract site plugins
        var plugins = runModule(scan, "Plugins discovery", () ->
                wpPluginScannerService.scanPlugins(scan));
        if (plugins == null) {
            plugins = java.util.List.of();
        }

        runModule(scan, "Plugin vulnerabilities", () ->
                wordfenceVulnerabilityService.checkPluginVulnerabilities(scan));

        var vulnerabilities = scanVulnerabilityRepository.findByScan(scan);
        var headers = scanHeaderRepository.findByScan(scan);
        boolean hasUsers = !scanUserRepository.findByScan(scan).isEmpty();
        scan.setSecurityScore(scanScoreService.calculateScore(
                scan,
                vulnerabilities,
                headers,
                hasUsers
        ));

        long endTime = System.currentTimeMillis();
        scan.setFinishedAt(java.time.LocalDateTime.now());

        // Calculate duration
        long durationMs = endTime - startTime;
        long seconds = durationMs <= 0 ? 0 : (long) Math.ceil(durationMs / 1000.0);
        if (seconds == 0) {
            seconds = 1;
        }
        scan.setDurationSeconds(seconds);

        // Store request counts
        int totalRequests = RequestsCounter.getRequestsCount();
        scan.setTotalRequests(totalRequests);
        scan.setRequestsPerSecond(durationMs > 0
                ? (int) Math.ceil((double) totalRequests * 1000 / durationMs)
                : 0);

        scanResultRepo.save(scan);

        // Reset counter for next scan
        RequestsCounter.resetRequestCount();
    }

    private void runModule(ScanResult scanResult, String label, Runnable runnable) {
        scanLogService.info(scanResult, "Running " + label + "...");
        try {
            runnable.run();
            scanLogService.info(scanResult, label + " completed.");
        } catch (Exception e) {
            scanLogService.error(scanResult, label + " failed: " + e.getMessage());
        }
    }

    private <T> T runModule(ScanResult scanResult, String label, java.util.concurrent.Callable<T> callable) {
        scanLogService.info(scanResult, "Running " + label + "...");
        try {
            T result = callable.call();
            scanLogService.info(scanResult, label + " completed.");
            return result;
        } catch (Exception e) {
            scanLogService.error(scanResult, label + " failed: " + e.getMessage());
            return null;
        }
    }

}
