package org.wpinspector.backend.service.scanner.wordfence;

import com.fasterxml.jackson.databind.JsonNode;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;

public final class WordfenceVersionMatcher {

    private WordfenceVersionMatcher() {}

    public static boolean isVersionVulnerable(String installedVersion, JsonNode software) {
        if (installedVersion == null || installedVersion.isBlank()) {
            return false;
        }

        String normalized = installedVersion.trim();
        if ("Version not found".equalsIgnoreCase(normalized)) {
            return false;
        }

        JsonNode patched = software.path("patched_versions");
        if (patched.isArray() && patched.size() > 0) {
            String lowestPatched = findLowestVersion(patched);
            return lowestPatched != null && compareVersions(normalized, lowestPatched) < 0;
        }

        JsonNode affected = software.path("affected_versions");
        if (affected.isObject() && affected.fieldNames().hasNext()) {
            Iterator<String> fields = affected.fieldNames();
            while (fields.hasNext()) {
                String range = fields.next();
                JsonNode rangeNode = affected.path(range);
                if (isVersionAffected(normalized, range, rangeNode)) {
                    return true;
                }
            }
        }

        return false;
    }

    private static boolean isVersionAffected(String version, String range, JsonNode rangeNode) {
        if (rangeNode != null && rangeNode.isObject() && matchesObjectRange(version, rangeNode)) {
            return true;
        }

        String trimmed = range == null ? "" : range.trim();
        if (trimmed.isEmpty()) {
            return false;
        }

        if ("*".equals(trimmed)) {
            return true;
        }

        if (trimmed.contains(" - ")) {
            String[] parts = trimmed.split(" - ");
            return compareVersions(version, parts[0].trim()) >= 0
                    && compareVersions(version, parts[1].trim()) <= 0;
        }

        java.util.regex.Matcher matcher = java.util.regex.Pattern
                .compile("([<>]=?)\\s*([0-9A-Za-z.+\\-]+)")
                .matcher(trimmed);
        boolean found = false;
        while (matcher.find()) {
            found = true;
            String op = matcher.group(1);
            String value = matcher.group(2);
            if (!compareWithOperator(version, op, value)) {
                return false;
            }
        }
        if (found) {
            return true;
        }

        if (trimmed.contains(",")) {
            String[] parts = trimmed.split(",");
            for (String part : parts) {
                if (!isVersionAffected(version, part.trim(), null)) {
                    return false;
                }
            }
            return true;
        }

        return compareVersions(version, trimmed) == 0;
    }

    private static boolean matchesObjectRange(String version, JsonNode rangeNode) {
        String fromVersion = readVersion(rangeNode, "from_version", "fromVersion");
        String toVersion = readVersion(rangeNode, "to_version", "toVersion");
        boolean fromInclusive = readInclusive(rangeNode, "from_inclusive", "fromInclusive", true);
        boolean toInclusive = readInclusive(rangeNode, "to_inclusive", "toInclusive", true);

        if (fromVersion == null && toVersion == null) {
            return false;
        }

        if (fromVersion != null) {
            int fromComparison = compareVersions(version, fromVersion);
            if (fromInclusive) {
                if (fromComparison < 0) {
                    return false;
                }
            } else if (fromComparison <= 0) {
                return false;
            }
        }

        if (toVersion != null) {
            int toComparison = compareVersions(version, toVersion);
            if (toInclusive) {
                if (toComparison > 0) {
                    return false;
                }
            } else if (toComparison >= 0) {
                return false;
            }
        }

        return true;
    }

    private static boolean compareWithOperator(String version, String op, String value) {
        int comparison = compareVersions(version, value);
        return switch (op) {
            case "<" -> comparison < 0;
            case "<=" -> comparison <= 0;
            case ">" -> comparison > 0;
            case ">=" -> comparison >= 0;
            default -> false;
        };
    }

    private static int compareVersions(String left, String right) {
        List<String> leftParts = tokenizeVersion(left);
        List<String> rightParts = tokenizeVersion(right);

        int max = Math.max(leftParts.size(), rightParts.size());
        for (int i = 0; i < max; i++) {
            int l = i < leftParts.size() ? parseVersionPart(leftParts.get(i)) : 0;
            int r = i < rightParts.size() ? parseVersionPart(rightParts.get(i)) : 0;
            if (l != r) {
                return Integer.compare(l, r);
            }
        }
        return 0;
    }

    private static List<String> tokenizeVersion(String version) {
        if (version == null) {
            return List.of();
        }

        String cleaned = version.trim().toLowerCase(Locale.ROOT);
        if (cleaned.isBlank()) {
            return List.of();
        }

        cleaned = cleaned.replaceAll("^[^0-9]+", "");
        cleaned = cleaned.replaceAll("[+_~-]", ".");
        cleaned = cleaned.replaceAll("[^0-9a-z.]", ".");

        String[] rawParts = cleaned.split("\\.");
        List<String> tokens = new ArrayList<>();
        for (String rawPart : rawParts) {
            if (rawPart == null || rawPart.isBlank()) {
                continue;
            }

            java.util.regex.Matcher matcher = java.util.regex.Pattern
                    .compile("(\\d+|[a-z]+)")
                    .matcher(rawPart);

            while (matcher.find()) {
                tokens.add(matcher.group(1));
            }
        }
        return tokens;
    }

    private static int parseVersionPart(String part) {
        if (part == null || part.isBlank()) {
            return 0;
        }

        if (part.chars().allMatch(Character::isDigit)) {
            try {
                return Integer.parseInt(part);
            } catch (NumberFormatException e) {
                return 0;
            }
        }

        return switch (part.toLowerCase(Locale.ROOT)) {
            case "dev", "alpha", "a" -> -5;
            case "beta", "b" -> -4;
            case "rc" -> -3;
            case "pre", "preview" -> -2;
            case "pl", "p", "patch" -> 1;
            default -> 0;
        };
    }

    private static String readVersion(JsonNode node, String primaryField, String secondaryField) {
        String primary = normalizeVersion(node.path(primaryField).asText(null));
        if (primary != null) {
            return primary;
        }
        return normalizeVersion(node.path(secondaryField).asText(null));
    }

    private static boolean readInclusive(
            JsonNode node,
            String primaryField,
            String secondaryField,
            boolean defaultValue
    ) {
        JsonNode primary = node.get(primaryField);
        if (primary != null && !primary.isNull()) {
            return primary.asBoolean(defaultValue);
        }

        JsonNode secondary = node.get(secondaryField);
        if (secondary != null && !secondary.isNull()) {
            return secondary.asBoolean(defaultValue);
        }

        return defaultValue;
    }

    private static String normalizeVersion(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isBlank() ? null : trimmed;
    }

    private static String findLowestVersion(JsonNode versions) {
        String lowest = null;
        for (JsonNode node : versions) {
            String value = node.asText();
            if (value == null || value.isBlank()) {
                continue;
            }
            if (lowest == null || compareVersions(value, lowest) < 0) {
                lowest = value;
            }
        }
        return lowest;
    }
}
