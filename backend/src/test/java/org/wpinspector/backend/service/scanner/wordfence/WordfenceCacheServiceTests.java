package org.wpinspector.backend.service.scanner.wordfence;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

class WordfenceCacheServiceTests {

    @TempDir
    Path tempDir;

    @Test
    void returnsNullWhenApiKeyMissingAndNoCache() {
        Path cachePath = tempDir.resolve("wf_cache.json");
        WordfenceCacheService service = new WordfenceCacheService(
                "https://127.0.0.1/invalid",
                "",
                86400,
                cachePath.toString()
        );

        JsonNode result = service.getVulnerabilities();
        assertNull(result);
    }

    @Test
    void usesFreshDiskCacheWhenPresent() throws Exception {
        Path cachePath = tempDir.resolve("wf_cache.json");
        Files.writeString(cachePath, "{\"id-1\":{\"title\":\"Example\"}}");

        WordfenceCacheService service = new WordfenceCacheService(
                "https://127.0.0.1/invalid",
                "",
                86400,
                cachePath.toString()
        );

        JsonNode result = service.getVulnerabilities();
        assertNotNull(result);
        assertEquals("Example", result.path("id-1").path("title").asText());
    }

    @Test
    void fallsBackToStaleDiskCacheWhenTtlExpiredAndApiUnavailable() throws Exception {
        Path cachePath = tempDir.resolve("wf_cache.json");
        Files.writeString(cachePath, "{\"id-2\":{\"title\":\"StaleExample\"}}");

        WordfenceCacheService service = new WordfenceCacheService(
                "https://127.0.0.1/invalid",
                "",
                0,
                cachePath.toString()
        );

        JsonNode result = service.getVulnerabilities();
        assertNotNull(result);
        assertEquals("StaleExample", result.path("id-2").path("title").asText());
    }
}
