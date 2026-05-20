package org.wpinspector.backend.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "scan_results")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ScanResult {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "url", nullable = false)
    private String url;

    @Column(name = "php_version", length = 50)
    private String phpVersion;

    @Column(name = "wp_config")
    private String wpConfig;

    @Column(name = "wp_version", length = 50)
    private String wpVersion;

    @Column(name = "wp_version_status", length = 50)
    private String wpVersionStatus;

    @Column(name = "readme")
    private String readme;

    @Column(name = "sitemap")
    private String sitemap;

    @Column(name = "php_info")
    private String phpInfo;

    @Column(name = "wp_json_url")
    private String wpJsonUrl;

    @Column(name = "wp_json_oembed_url")
    private String wpJsonOembedUrl;

    @Column(name = "wp_json_oembed_info", columnDefinition = "TEXT")
    private String wpJsonOembedInfo;

    @Column(name = "user_registration_enabled")
    @Builder.Default
    private Boolean userRegistrationEnabled = false;

    @Column(name = "user_registration")
    private String userRegistration;

    @Column(name = "wp_cron")
    private String wpCron;

    @Column(name = "wp_cron_enabled")
    private Boolean wpCronEnabled;

    @Column(name = "wp_cron_vulnerable", columnDefinition = "TEXT")
    private String wpCronVulnerable;

    @Column(name = "xmlrpc_enabled")
    @Builder.Default
    private Boolean xmlrpcEnabled = false;

    @Column(name = "xmlrpc_multicall_enabled")
    @Builder.Default
    private Boolean xmlrpcMulticallEnabled = false;

    @Column(name = "xmlrpc_url")
    private String xmlrpcUrl;

    @Column(name = "mu_plugins_enabled")
    @Builder.Default
    private Boolean muPluginsEnabled = false;

    @Column(name = "mu_plugins_path")
    private String muPluginsPath;

    @Column(name = "directory_listing")
    @Builder.Default
    private Boolean directoryListing = false;

    @Column(name = "directory_listing_paths", columnDefinition = "TEXT")
    private String directoryListingPaths;

    @Column(name = "full_path_disclosure")
    @Builder.Default
    private Boolean fullPathDisclosure = false;

    @Column(name = "exposed_logs")
    @Builder.Default
    private Boolean exposedLogs = false;

    @Column(name = "exposed_logs_paths", columnDefinition = "TEXT")
    private String exposedLogsPaths;

    @Column(name = "robots_txt")
    private String robotsTxt;

    @Column(name = "ip_address", length = 50)
    private String ipAddress;

    @Column(name = "server")
    private String server;

    @Column(name = "waf_detected")
    private String wafDetected; // comma-separated WAF names

    @Column(name = "cookies", columnDefinition = "TEXT")
    private String cookies;

    @Column(name = "cookie_findings", columnDefinition = "TEXT")
    private String cookieFindings;

    @Column(name = "started_at")
    private LocalDateTime startedAt;

    @Column(name = "finished_at")
    private LocalDateTime finishedAt;

    @Column(name = "duration_seconds")
    private Long durationSeconds;

    @Column(name = "total_requests")
    private Integer totalRequests;

    @Column(name = "requests_per_second")
    private Integer requestsPerSecond;

    @Column(name = "security_score")
    private Integer securityScore;

    @Column(name = "status", length = 32)
    private String status;

    @Column(name = "created_at", insertable = false, updatable = false)
    private LocalDateTime createdAt;
}
