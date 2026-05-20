package org.wpinspector.backend.controller;

import lombok.RequiredArgsConstructor;
import org.wpinspector.backend.entity.ScanLog;
import org.wpinspector.backend.entity.ScanResult;
import org.wpinspector.backend.repository.*;
import org.wpinspector.backend.service.scanner.wordfence.WordfenceCacheService;
import org.wpinspector.backend.utils.NormalizeURL;
import org.wpinspector.backend.service.ScanRunnerService;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.List;

@RestController
@RequestMapping("/api/scans")
@RequiredArgsConstructor
public class ScanController {

    private final ScanRunnerService scanRunnerService;
    private final ScanResultRepository scanResultRepository;
    private final ScanLogRepository scanLogRepository;
    private final ScanPluginRepository scanPluginRepository;
    private final ScanThemeRepository scanThemeRepository;
    private final ScanVulnerabilityRepository scanVulnerabilityRepository;
    private final ScanHeaderRepository scanHeaderRepository;
    private final ScanUserRepository scanUserRepository;
    private final ScanVulnerabilityReferenceRepository scanVulnerabilityReferenceRepository;
    private final ScanExposedEnvRepository scanExposedEnvRepository;
    private final ScanExposedLogRepository scanExposedLogRepository;
    private final DatabaseDumpFindingRepository databaseDumpFindingRepository;
    private final ScanFpdFindingRepository scanFpdFindingRepository;
    private final ScanRobotsEntryRepository scanRobotsEntryRepository;
    private final WordfenceCacheService wordfenceCacheService;

    @PostMapping
    public ResponseEntity<?> createScan(@RequestBody CreateScanRequest request) {
        String normalizedUrl = NormalizeURL.normalize(request.url());
        if (normalizedUrl == null || normalizedUrl.isBlank()) {
            throw new IllegalArgumentException("A valid URL is required.");
        }
        ScanResult scanResult = ScanResult.builder()
                .url(normalizedUrl)
                .status("RUNNING")
                .startedAt(java.time.LocalDateTime.now())
                .build();
        scanResult = scanResultRepository.save(scanResult);

        // Start the scanner
        scanRunnerService.startScan(scanResult.getId());

        return ResponseEntity.ok(
                Map.of("scanId", scanResult.getId(), "status", "running", "url", normalizedUrl)
        );
    }

    @GetMapping
    public ResponseEntity<List<RecentScanItem>> getScans(@RequestParam(name = "limit", required = false) Integer limit) {
        int requested = limit == null ? 10 : limit;
        int safeLimit = Math.min(50, Math.max(1, requested));

        var items = scanResultRepository
                .findAllByOrderByCreatedAtDesc(PageRequest.of(0, safeLimit))
                .stream()
                .map(result -> new RecentScanItem(
                        result.getId(),
                        result.getStatus(),
                        result.getUrl(),
                        result.getCreatedAt(),
                        result.getStartedAt(),
                        result.getFinishedAt(),
                        result.getSecurityScore(),
                        result.getWpVersion(),
                        scanVulnerabilityRepository.countByScan(result),
                        result.getDurationSeconds()
                ))
                .toList();

        return ResponseEntity.ok(items);
    }

    @GetMapping("/{scanId}")
    public ResponseEntity<?> getScanDetail(@PathVariable Long scanId) {
        ScanResult result = scanResultRepository.findById(scanId)
                .orElseThrow(() -> new RuntimeException("Scan not found"));
        var logs = scanLogRepository.findByScanOrderByCreatedAtAsc(result)
                .stream()
                .map(ScanLogDto::from)
                .toList();

        var headers = scanHeaderRepository.findByScan(result)
                .stream()
                .map(ScanHeaderDto::from)
                .toList();
        var users = scanUserRepository.findByScan(result)
                .stream()
                .map(ScanUserDto::from)
                .toList();
        var plugins = scanPluginRepository.findByScan(result)
                .stream()
                .map(ScanPluginDto::from)
                .toList();
        var themes = scanThemeRepository.findByScan(result)
                .stream()
                .map(ScanThemeDto::from)
                .toList();
        var vulnerabilityEntities = scanVulnerabilityRepository.findByScan(result);
        var vulnerabilities = vulnerabilityEntities
                .stream()
                .map(ScanVulnerabilityDto::from)
                .toList();
        java.util.List<ScanVulnerabilityReferenceDto> vulnerabilityRefs =
                vulnerabilityEntities.isEmpty()
                        ? java.util.List.of()
                        : scanVulnerabilityReferenceRepository
                        .findByVulnerabilityIn(vulnerabilityEntities)
                        .stream()
                        .map(ScanVulnerabilityReferenceDto::from)
                        .toList();
        var exposedEnvFindings = scanExposedEnvRepository.findByScanId(result.getId())
                .stream()
                .map(ScanExposedEnvDto::from)
                .toList();
        var exposedLogFindings = scanExposedLogRepository.findByScanId(result.getId())
                .stream()
                .map(ScanExposedLogDto::from)
                .toList();
        var databaseDumpFindings = databaseDumpFindingRepository.findByScanId(result.getId())
                .stream()
                .map(DatabaseDumpFindingDto::from)
                .toList();
        var fpdFindings = scanFpdFindingRepository.findByScanId(result.getId())
                .stream()
                .map(ScanFpdFindingDto::from)
                .toList();
        var robotsFindings = scanRobotsEntryRepository.findByScanResultId(result.getId())
                .stream()
                .map(ScanRobotsEntryDto::from)
                .toList();
        return ResponseEntity.ok(new ScanDetailResponse(
                ScanSummary.from(
                        result,
                        scanPluginRepository.countByScan(result),
                        scanThemeRepository.countByScan(result),
                        scanVulnerabilityRepository.countByScan(result)
                ),
                logs,
                headers,
                users,
                plugins,
                themes,
                vulnerabilities,
                vulnerabilityRefs,
                exposedEnvFindings,
                exposedLogFindings,
                databaseDumpFindings,
                fpdFindings,
                robotsFindings,
                new WordfenceStatusDto(
                        wordfenceCacheService.getLastStatus(),
                        wordfenceCacheService.getLastMessage(),
                        wordfenceCacheService.getLastUpdatedAt()
                )
        ));
    }

    @GetMapping("/wordfence-status")
    public ResponseEntity<WordfenceStatusDto> getWordfenceStatus() {
        return ResponseEntity.ok(new WordfenceStatusDto(
                wordfenceCacheService.getLastStatus(),
                wordfenceCacheService.getLastMessage(),
                wordfenceCacheService.getLastUpdatedAt()
        ));
    }

    @DeleteMapping("/{scanId}")
    public ResponseEntity<?> deleteScan(@PathVariable Long scanId) {
        ScanResult result = scanResultRepository.findById(scanId)
                .orElseThrow(() -> new RuntimeException("Scan not found"));
        scanResultRepository.delete(result);
        return ResponseEntity.noContent().build();
    }

    public record RecentScanItem(
            Long scanId,
            String status,
            String url,
            java.time.LocalDateTime createdAt,
            java.time.LocalDateTime startedAt,
            java.time.LocalDateTime finishedAt,
            Integer securityScore,
            String wpVersion,
            long vulnerabilitiesCount,
            Long durationSeconds
    ) { }

    public record CreateScanRequest(String url) { }

    public record ScanSummary(
            Long id,
            String url,
            String status,
            String wpVersion,
            String wpVersionStatus,
            String phpVersion,
            String server,
            String ipAddress,
            String wafDetected,
            String cookies,
            String cookieFindings,
            String readme,
            String sitemap,
            String phpInfo,
            String wpJsonUrl,
            String wpJsonOembedUrl,
            String wpJsonOembedInfo,
            String robotsTxt,
            String wpConfig,
            Boolean xmlrpcEnabled,
            Boolean xmlrpcMulticallEnabled,
            String xmlrpcUrl,
            String wpCron,
            Boolean wpCronEnabled,
            String wpCronVulnerable,
            String userRegistration,
            Boolean userRegistrationEnabled,
            Boolean muPluginsEnabled,
            String muPluginsPath,
            Boolean directoryListing,
            String directoryListingPaths,
            Boolean fullPathDisclosure,
            Boolean exposedLogs,
            String exposedLogsPaths,
            Integer totalRequests,
            Integer requestsPerSecond,
            Long durationSeconds,
            java.time.LocalDateTime startedAt,
            java.time.LocalDateTime finishedAt,
            long pluginsCount,
            long themesCount,
            long vulnerabilitiesCount,
            Integer securityScore
    ) {
        public static ScanSummary from(
                ScanResult result,
                long plugins,
                long themes,
                long vulns
        ) {
            Long durationSeconds = result.getDurationSeconds();
            return new ScanSummary(
                    result.getId(),
                    result.getUrl(),
                    result.getStatus(),
                    result.getWpVersion(),
                    result.getWpVersionStatus(),
                    result.getPhpVersion(),
                    result.getServer(),
                    result.getIpAddress(),
                    result.getWafDetected(),
                    result.getCookies(),
                    result.getCookieFindings(),
                    result.getReadme(),
                    result.getSitemap(),
                    result.getPhpInfo(),
                    result.getWpJsonUrl(),
                    result.getWpJsonOembedUrl(),
                    result.getWpJsonOembedInfo(),
                    result.getRobotsTxt(),
                    result.getWpConfig(),
                    result.getXmlrpcEnabled(),
                    result.getXmlrpcMulticallEnabled(),
                    result.getXmlrpcUrl(),
                    result.getWpCron(),
                    result.getWpCronEnabled(),
                    result.getWpCronVulnerable(),
                    result.getUserRegistration(),
                    result.getUserRegistrationEnabled(),
                    result.getMuPluginsEnabled(),
                    result.getMuPluginsPath(),
                    result.getDirectoryListing(),
                    result.getDirectoryListingPaths(),
                    result.getFullPathDisclosure(),
                    result.getExposedLogs(),
                    result.getExposedLogsPaths(),
                    result.getTotalRequests(),
                    result.getRequestsPerSecond(),
                    durationSeconds,
                    result.getStartedAt(),
                    result.getFinishedAt(),
                    plugins,
                    themes,
                    vulns,
                    result.getSecurityScore()
            );
        }
    }

    public record ScanDetailResponse(
            ScanSummary summary,
            java.util.List<ScanLogDto> logs,
            java.util.List<ScanHeaderDto> headers,
            java.util.List<ScanUserDto> users,
            java.util.List<ScanPluginDto> plugins,
            java.util.List<ScanThemeDto> themes,
            java.util.List<ScanVulnerabilityDto> vulnerabilities,
            java.util.List<ScanVulnerabilityReferenceDto> references,
            java.util.List<ScanExposedEnvDto> exposedEnvFindings,
            java.util.List<ScanExposedLogDto> exposedLogFindings,
            java.util.List<DatabaseDumpFindingDto> databaseDumpFindings,
            java.util.List<ScanFpdFindingDto> fpdFindings,
            java.util.List<ScanRobotsEntryDto> robotsFindings,
            WordfenceStatusDto wordfenceStatus
    ) { }

    public record ScanLogDto(Long id, String level, String message, java.time.LocalDateTime createdAt) {
        public static ScanLogDto from(ScanLog log) {
            return new ScanLogDto(log.getId(), log.getLevel(), log.getMessage(), log.getCreatedAt());
        }
    }

    public record ScanHeaderDto(Long id, String headerName, String headerValue) {
        public static ScanHeaderDto from(org.wpinspector.backend.entity.ScanHeader header) {
            return new ScanHeaderDto(header.getId(), header.getHeaderName(), header.getHeaderValue());
        }
    }

    public record ScanUserDto(Long id, String username, String displayName) {
        public static ScanUserDto from(org.wpinspector.backend.entity.ScanUser user) {
            return new ScanUserDto(user.getId(), user.getUsername(), user.getDisplayName());
        }
    }

    public record ScanPluginDto(
            Long id,
            String name,
            String slug,
            String version,
            String url,
            String repoUrl,
            String readmeUrl
    ) {
        public static ScanPluginDto from(org.wpinspector.backend.entity.ScanPlugin plugin) {
            return new ScanPluginDto(
                    plugin.getId(),
                    plugin.getName(),
                    plugin.getSlug(),
                    plugin.getVersion(),
                    plugin.getUrl(),
                    plugin.getRepoUrl(),
                    plugin.getReadmeUrl()
            );
        }
    }

    public record ScanThemeDto(Long id, String name, String slug, String version) {
        public static ScanThemeDto from(org.wpinspector.backend.entity.ScanTheme theme) {
            return new ScanThemeDto(theme.getId(), theme.getName(), theme.getSlug(), theme.getVersion());
        }
    }

    public record ScanVulnerabilityDto(
            Long id,
            String title,
            String cveId,
            String rating,
            java.math.BigDecimal score,
            java.time.LocalDateTime publishedAt,
            Boolean core,
            Long pluginId,
            Long themeId
    ) {
        public static ScanVulnerabilityDto from(org.wpinspector.backend.entity.ScanVulnerability vuln) {
            return new ScanVulnerabilityDto(
                    vuln.getId(),
                    vuln.getTitle(),
                    vuln.getCveId(),
                    vuln.getRating(),
                    vuln.getScore(),
                    vuln.getPublishedAt(),
                    vuln.getCore(),
                    vuln.getPlugin() != null ? vuln.getPlugin().getId() : null,
                    vuln.getTheme() != null ? vuln.getTheme().getId() : null
            );
        }
    }

    public record ScanVulnerabilityReferenceDto(Long id, String url, Long vulnerabilityId) {
        public static ScanVulnerabilityReferenceDto from(
                org.wpinspector.backend.entity.ScanVulnerabilityReference ref
        ) {
            return new ScanVulnerabilityReferenceDto(
                    ref.getId(),
                    ref.getUrl(),
                    ref.getVulnerability() != null ? ref.getVulnerability().getId() : null
            );
        }
    }

    public record ScanExposedEnvDto(
            Long id,
            String path,
            String url,
            Integer httpStatus,
            String snippet,
            java.time.LocalDateTime createdAt
    ) {
        public static ScanExposedEnvDto from(org.wpinspector.backend.entity.ScanExposedEnv finding) {
            return new ScanExposedEnvDto(
                    finding.getId(),
                    finding.getPath(),
                    finding.getUrl(),
                    finding.getHttpStatus(),
                    finding.getSnippet(),
                    finding.getCreatedAt()
            );
        }
    }

    public record ScanExposedLogDto(
            Long id,
            String path,
            String url,
            Integer httpStatus,
            String snippet,
            java.time.LocalDateTime createdAt
    ) {
        public static ScanExposedLogDto from(org.wpinspector.backend.entity.ScanExposedLog finding) {
            return new ScanExposedLogDto(
                    finding.getId(),
                    finding.getPath(),
                    finding.getUrl(),
                    finding.getHttpStatus(),
                    finding.getSnippet(),
                    finding.getCreatedAt()
            );
        }
    }

    public record DatabaseDumpFindingDto(
            Long id,
            String url,
            Integer httpStatus,
            Long contentLength,
            Boolean looksLikeDatabaseDump,
            String detectionReason
    ) {
        public static DatabaseDumpFindingDto from(org.wpinspector.backend.entity.DatabaseDumpFinding finding) {
            return new DatabaseDumpFindingDto(
                    finding.getId(),
                    finding.getUrl(),
                    finding.getHttpStatus(),
                    finding.getContentLength(),
                    finding.getLooksLikeDatabaseDump(),
                    finding.getDetectionReason()
            );
        }
    }

    public record ScanFpdFindingDto(
            Long id,
            String path,
            String patternMatched,
            String snippet,
            java.time.LocalDateTime createdAt
    ) {
        public static ScanFpdFindingDto from(org.wpinspector.backend.entity.ScanFpdFinding finding) {
            return new ScanFpdFindingDto(
                    finding.getId(),
                    finding.getPath(),
                    finding.getPatternMatched(),
                    finding.getSnippet(),
                    finding.getCreatedAt()
            );
        }
    }

    public record ScanRobotsEntryDto(
            Long id,
            String directive,
            String value,
            Boolean critical
    ) {
        public static ScanRobotsEntryDto from(org.wpinspector.backend.entity.ScanRobotsEntry finding) {
            return new ScanRobotsEntryDto(
                    finding.getId(),
                    finding.getDirective(),
                    finding.getValue(),
                    finding.getCritical()
            );
        }
    }

    public record WordfenceStatusDto(
            String status,
            String message,
            java.time.Instant updatedAt
    ) { }
}

