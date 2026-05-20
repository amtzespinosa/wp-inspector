package org.wpinspector.backend.service.scanner.wordfence;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.wpinspector.backend.utils.UserAgentRotation;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Instant;

@Service
public class WordfenceCacheService {

    private static final Logger log = LoggerFactory.getLogger(WordfenceCacheService.class);

    private static final String DEFAULT_API_URL =
            "https://www.wordfence.com/api/intelligence/v3/vulnerabilities/production";

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final String apiUrl;
    private final String apiKey;
    private final long cacheTtlSeconds;
    private final Path cachePath;

    private JsonNode cached;
    private Instant cachedAt;
    private String lastStatus = "UNINITIALIZED";
    private String lastMessage = "Wordfence cache not used yet.";
    private Instant lastUpdatedAt = Instant.now();

    public WordfenceCacheService(
            @Value("${wpinspector.wordfence.api-url:" + DEFAULT_API_URL + "}") String apiUrl,
            @Value("${wpinspector.wordfence.api-key:}") String apiKey,
            @Value("${wpinspector.wordfence.cache-ttl-seconds:86400}") long cacheTtlSeconds,
            @Value("${wpinspector.wordfence.cache-path:}") String cachePath
    ) {
        this.apiUrl = apiUrl;
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.cacheTtlSeconds = cacheTtlSeconds;
        if (cachePath == null || cachePath.isBlank()) {
            this.cachePath = Paths.get(System.getProperty("java.io.tmpdir"), "wordfence_cache.json");
        } else {
            this.cachePath = Paths.get(cachePath);
        }
    }

    public synchronized JsonNode getVulnerabilities() {
        Instant now = Instant.now();
        if (cached != null && cachedAt != null && isFresh(cachedAt, now)) {
            updateStatus("CACHE_HIT_MEMORY", "Using in-memory Wordfence cache.");
            return cached;
        }

        JsonNode fileCache = loadFromDisk(now);
        if (fileCache != null) {
            cached = fileCache;
            cachedAt = now;
            updateStatus("CACHE_HIT_DISK", "Using fresh disk cache for Wordfence vulnerabilities.");
            return cached;
        }

        if (apiKey.isBlank()) {
            log.warn("Wordfence API key is not configured. Set WORDFENCE_API_KEY.");
            updateStatus("API_KEY_MISSING", "Wordfence API key missing. Set WORDFENCE_API_KEY.");
        } else {
            try {
                JsonNode downloaded = fetchFromApi();
                if (downloaded != null) {
                    cached = downloaded;
                    cachedAt = now;
                    persistToDisk(downloaded);
                    updateStatus("FETCH_OK", "Wordfence vulnerability feed downloaded successfully.");
                    return cached;
                }
            } catch (IOException e) {
                log.warn("Wordfence request failed due to network/IO error: {}", e.getMessage());
                updateStatus("NETWORK_ERROR", "Wordfence request failed: " + e.getMessage());
            }
        }

        if (cached != null) {
            updateStatus("CACHE_HIT_MEMORY", "Using in-memory Wordfence cache.");
            return cached;
        }

        JsonNode stale = loadStaleFromDisk();
        if (stale != null) {
            updateStatus("CACHE_HIT_STALE", "Using stale disk cache for Wordfence vulnerabilities.");
            return stale;
        }
        updateStatus("CACHE_MISS", "No Wordfence data available from API or cache.");
        return null;
    }

    private boolean isFresh(Instant timestamp, Instant now) {
        return now.minusSeconds(cacheTtlSeconds).isBefore(timestamp);
    }

    private JsonNode loadFromDisk(Instant now) {
        if (!Files.exists(cachePath)) {
            return null;
        }
        try {
            Instant lastModified = Files.getLastModifiedTime(cachePath).toInstant();
            if (!isFresh(lastModified, now)) {
                return null;
            }
            return objectMapper.readTree(cachePath.toFile());
        } catch (IOException ignored) {
            return null;
        }
    }

    private JsonNode loadStaleFromDisk() {
        if (!Files.exists(cachePath)) {
            return null;
        }
        try {
            return objectMapper.readTree(cachePath.toFile());
        } catch (IOException ignored) {
            return null;
        }
    }

    private JsonNode fetchFromApi() throws IOException {
        HttpURLConnection connection = (HttpURLConnection) new URL(apiUrl).openConnection();
        connection.setRequestMethod("GET");
        connection.setConnectTimeout(10000);
        connection.setReadTimeout(20000);
        connection.setRequestProperty("User-Agent", UserAgentRotation.getNextUserAgent());
        connection.setRequestProperty("Authorization", "Bearer " + apiKey);

        int code = connection.getResponseCode();
        if (code == HttpURLConnection.HTTP_UNAUTHORIZED || code == HttpURLConnection.HTTP_FORBIDDEN) {
            log.warn("Wordfence API authentication failed (HTTP {}). Check WORDFENCE_API_KEY.", code);
            updateStatus("AUTH_ERROR", "Wordfence authentication failed (HTTP " + code + ").");
            return null;
        }
        if (code == 429) {
            log.warn("Wordfence API rate limit reached (HTTP 429). Keeping cached data if available.");
            updateStatus("RATE_LIMITED", "Wordfence rate limit reached (HTTP 429).");
            return null;
        }
        if (code != HttpURLConnection.HTTP_OK) {
            log.warn("Wordfence API returned HTTP {}.", code);
            updateStatus("HTTP_ERROR", "Wordfence API returned HTTP " + code + ".");
            return null;
        }
        try (var stream = connection.getInputStream()) {
            return objectMapper.readTree(stream);
        }
    }

    private void persistToDisk(JsonNode data) {
        try {
            Path parent = cachePath.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            objectMapper.writeValue(cachePath.toFile(), data);
        } catch (IOException ignored) {
        }
    }

    public synchronized String getLastStatus() {
        return lastStatus;
    }

    public synchronized String getLastMessage() {
        return lastMessage;
    }

    public synchronized Instant getLastUpdatedAt() {
        return lastUpdatedAt;
    }

    private synchronized void updateStatus(String status, String message) {
        this.lastStatus = status;
        this.lastMessage = message;
        this.lastUpdatedAt = Instant.now();
    }
}
