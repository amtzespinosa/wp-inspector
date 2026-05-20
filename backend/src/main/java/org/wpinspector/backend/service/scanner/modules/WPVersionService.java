package org.wpinspector.backend.service.scanner.modules;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.wpinspector.backend.entity.ScanResult;
import org.wpinspector.backend.repository.ScanResultRepository;
import org.wpinspector.backend.utils.HttpRequest;
import org.wpinspector.backend.utils.ScanUrl;
import org.wpinspector.backend.service.ScanLogService;
import org.springframework.stereotype.Service;

import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
@Slf4j
public class WPVersionService {

    private final ScanResultRepository resultRepo;
    private final ScanLogService scanLogService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    private static final Map<String, CachedStatus> STATUS_CACHE = new ConcurrentHashMap<>();
    private static final Duration STATUS_TTL = Duration.ofHours(12);
    private static final String STABLE_CHECK_URL = "https://api.wordpress.org/core/stable-check/1.0/";

    /**
     * Main entry point called by scanner
     */
    public void extract(ScanResult scanResult) {

        String baseUrl = ScanUrl.resolve(scanResult);
        String wpVersion = null;

        try {
            wpVersion = extractFromSource(baseUrl);
            if (wpVersion == null) {
                wpVersion = extractFromRSS(baseUrl);
            }
            if (wpVersion == null) {
                wpVersion = extractFromReadme(baseUrl);
            }
        } catch (Exception e) {
            log.error("Error extracting WordPress version: {}", e.getMessage());
            scanLogService.error(scanResult, "WordPress version error: " + e.getMessage());
        }

        if (wpVersion != null && !wpVersion.isBlank()) {
            scanResult.setWpVersion(wpVersion);
            log.info("WordPress version detected: {}", wpVersion);
            scanLogService.info(scanResult, "WordPress version detected: " + wpVersion);

            String status = fetchVersionStatus(wpVersion);
            if (status != null && !status.isBlank()) {
                scanResult.setWpVersionStatus(status);
                scanLogService.info(scanResult, "WordPress version status: " + status);
            }
        } else {
            log.info("No WordPress version detected.");
            scanLogService.warn(scanResult, "WordPress version not detected.");
        }

        resultRepo.save(scanResult);
    }

    // ------------------------------------------------------------
    // DETECTION METHODS
    // ------------------------------------------------------------

    private String extractFromSource(String baseUrl) {
        try {
            HttpURLConnection connection = HttpRequest.getRequest(baseUrl);
            String html = HttpRequest.readBody(connection);

            Pattern pattern = Pattern.compile(
                    "<meta name=\"generator\" content=\"WordPress (\\d+\\.\\d+(?:\\.\\d+)?)",
                    Pattern.CASE_INSENSITIVE
            );

            Matcher matcher = pattern.matcher(html);

            if (matcher.find()) {
                return matcher.group(1);
            }

        } catch (Exception ignored) {}

        return null;
    }

    private String extractFromRSS(String baseUrl) {
        try {
            HttpURLConnection connection = HttpRequest.getRequest(baseUrl, "/feed/");
            String html = HttpRequest.readBody(connection);

            Pattern pattern = Pattern.compile(
                    "<generator>https?://wordpress\\.org/?\\?v=(\\d+\\.\\d+(?:\\.\\d+)?)",
                    Pattern.CASE_INSENSITIVE
            );

            Matcher matcher = pattern.matcher(html);

            if (matcher.find()) {
                return matcher.group(1);
            }

        } catch (Exception ignored) {}

        return null;
    }

    private String extractFromReadme(String baseUrl) {
        try {
            HttpURLConnection connection = HttpRequest.getRequest(baseUrl, "readme.html");
            String html = HttpRequest.readBody(connection);

            Pattern pattern = Pattern.compile(
                    "Version\\s+(\\d+\\.\\d+(?:\\.\\d+)?)",
                    Pattern.CASE_INSENSITIVE
            );
            Matcher matcher = pattern.matcher(html);
            if (matcher.find()) {
                return matcher.group(1);
            }
        } catch (Exception ignored) {}
        return null;
    }

    private String fetchVersionStatus(String version) {
        CachedStatus cached = STATUS_CACHE.get(version);
        if (cached != null && !cached.isExpired()) {
            return cached.status;
        }
        try {
            HttpURLConnection connection = (HttpURLConnection) new URL(STABLE_CHECK_URL).openConnection();
            connection.setRequestMethod("GET");
            connection.setConnectTimeout(5000);
            connection.setReadTimeout(5000);

            if (connection.getResponseCode() == HttpURLConnection.HTTP_OK) {
                String body = new String(connection.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
                JsonNode root = objectMapper.readTree(body);
                JsonNode node = root.get(version);
                if (node != null && !node.isNull()) {
                    String status = node.asText();
                    STATUS_CACHE.put(version, new CachedStatus(status));
                    return status;
                }
            }
        } catch (Exception e) {
            log.warn("WordPress version status lookup failed: {}", e.getMessage());
        }
        return null;
    }

    private static class CachedStatus {
        private final String status;
        private final Instant createdAt = Instant.now();

        private CachedStatus(String status) {
            this.status = status;
        }

        private boolean isExpired() {
            return createdAt.plus(STATUS_TTL).isBefore(Instant.now());
        }
    }

}


