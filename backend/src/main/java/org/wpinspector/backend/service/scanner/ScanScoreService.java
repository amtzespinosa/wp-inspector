package org.wpinspector.backend.service.scanner;

import org.wpinspector.backend.entity.ScanHeader;
import org.wpinspector.backend.entity.ScanResult;
import org.wpinspector.backend.entity.ScanVulnerability;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class ScanScoreService {

    public int calculateScore(
            ScanResult scanResult,
            List<ScanVulnerability> vulnerabilities,
            List<ScanHeader> headers,
            boolean hasUserEnumeration
    ) {
        double score = 100.0;

        boolean hasCritical = false;
        boolean hasHigh = false;
        boolean hasMedium = false;
        boolean hasLow = false;

        double criticalPenalty = 0;
        double highPenalty = 0;
        double mediumPenalty = 0;
        double lowPenalty = 0;

        double criticalPenaltyFactor = 0.5;
        double highPenaltyFactor = 0.4;
        double mediumPenaltyFactor = 0.3;
        double lowPenaltyFactor = 0.2;

        for (ScanVulnerability vulnerability : vulnerabilities) {
            String rating = normalizeRating(vulnerability.getRating());
            double cvss = vulnerability.getScore() != null
                    ? vulnerability.getScore().doubleValue()
                    : 0.0;
            switch (rating) {
                case "critical" -> {
                    hasCritical = true;
                    criticalPenalty += cvss;
                }
                case "high" -> {
                    hasHigh = true;
                    highPenalty += cvss;
                }
                case "medium" -> {
                    hasMedium = true;
                    mediumPenalty += cvss;
                }
                case "low" -> {
                    hasLow = true;
                    lowPenalty += cvss;
                }
            }
        }

        score -= criticalPenalty * criticalPenaltyFactor;
        score -= highPenalty * highPenaltyFactor;
        score -= mediumPenalty * mediumPenaltyFactor;
        score -= lowPenalty * lowPenaltyFactor;

        if (hasCritical) {
            score -= 20;
        } else if (hasHigh) {
            score -= 15;
        } else if (hasMedium) {
            score -= 10;
        } else if (hasLow) {
            score -= 5;
        }

        Map<String, Integer> headerPenalties = new HashMap<>();
        headerPenalties.put("content-security-policy", 5);
        headerPenalties.put("x-frame-options", 3);
        headerPenalties.put("strict-transport-security", 5);
        headerPenalties.put("x-content-type-options", 3);
        headerPenalties.put("referrer-policy", 2);
        headerPenalties.put("permissions-policy", 2);

        Set<String> presentHeaders = headers.stream()
                .filter(header -> header.getHeaderValue() != null && !header.getHeaderValue().isBlank())
                .map(header -> header.getHeaderName().toLowerCase(Locale.ROOT))
                .collect(Collectors.toSet());

        for (Map.Entry<String, Integer> entry : headerPenalties.entrySet()) {
            if (!presentHeaders.contains(entry.getKey())) {
                score -= entry.getValue();
            }
        }

        if (presentHeaders.contains("x-powered-by")) {
            score -= 3;
        }
        if (presentHeaders.contains("server")) {
            score -= 3;
        }

        if (hasUserEnumeration) {
            score -= 5;
        }

        String versionStatus = scanResult.getWpVersionStatus();
        if (versionStatus != null) {
            switch (versionStatus.trim().toLowerCase(Locale.ROOT)) {
                case "outdated" -> score -= 5;
                case "insecure" -> score -= 15;
                default -> {
                }
            }
        }

        if (Boolean.TRUE.equals(scanResult.getXmlrpcMulticallEnabled())) {
            score -= 5;
        }

        String cookieFindings = scanResult.getCookieFindings();
        if (cookieFindings != null && !cookieFindings.isBlank()) {
            score -= 3;
        }

        if (score < 0) {
            score = 0;
        }
        if (score > 100) {
            score = 100;
        }
        return (int) Math.round(score);
    }

    private String normalizeRating(String rating) {
        if (rating == null) {
            return "";
        }
        return rating.trim().toLowerCase(Locale.ROOT);
    }
}
