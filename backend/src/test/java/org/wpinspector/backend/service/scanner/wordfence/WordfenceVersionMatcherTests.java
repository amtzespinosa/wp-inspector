package org.wpinspector.backend.service.scanner.wordfence;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WordfenceVersionMatcherTests {

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    @Test
    void matchesPatchedVersionsCutoff() throws Exception {
        JsonNode software = OBJECT_MAPPER.readTree("""
                {
                  "patched_versions": ["6.1.1"]
                }
                """);

        assertTrue(WordfenceVersionMatcher.isVersionVulnerable("6.1", software));
        assertFalse(WordfenceVersionMatcher.isVersionVulnerable("6.1.1", software));
    }

    @Test
    void matchesStringAffectedRanges() throws Exception {
        JsonNode software = OBJECT_MAPPER.readTree("""
                {
                  "affected_versions": {
                    ">= 1.0, < 2.0": {}
                  }
                }
                """);

        assertTrue(WordfenceVersionMatcher.isVersionVulnerable("1.5", software));
        assertFalse(WordfenceVersionMatcher.isVersionVulnerable("2.0", software));
    }

    @Test
    void matchesObjectAffectedRanges() throws Exception {
        JsonNode software = OBJECT_MAPPER.readTree("""
                {
                  "affected_versions": {
                    "range_1": {
                      "from_version": "5.0.0",
                      "from_inclusive": true,
                      "to_version": "5.7.14",
                      "to_inclusive": true
                    }
                  }
                }
                """);

        assertTrue(WordfenceVersionMatcher.isVersionVulnerable("5.7.14", software));
        assertFalse(WordfenceVersionMatcher.isVersionVulnerable("5.7.15", software));
    }

    @Test
    void handlesWildcardAffectedVersions() throws Exception {
        JsonNode software = OBJECT_MAPPER.readTree("""
                {
                  "affected_versions": {
                    "*": {}
                  }
                }
                """);

        assertTrue(WordfenceVersionMatcher.isVersionVulnerable("3.2.1", software));
    }
}
