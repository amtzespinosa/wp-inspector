package org.wpinspector.backend.service.scanner.modules;

import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.wpinspector.backend.entity.ScanFpdFinding;
import org.wpinspector.backend.entity.ScanResult;
import org.wpinspector.backend.repository.ScanFpdFindingRepository;
import org.wpinspector.backend.repository.ScanResultRepository;
import org.wpinspector.backend.service.ScanLogService;
import org.wpinspector.backend.utils.HttpRequest;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
public class FullPathDisclosureService {

    private final ScanFpdFindingRepository findingRepo;
    private final ScanResultRepository scanResultRepository;
    private final ScanLogService scanLogService;

    // loaded from resources/fpd_paths.txt (one path per line)
    private List<String> testPaths = new ArrayList<>();

    // textual signatures (expanded)
    private static final List<String> FPD_PATTERNS = List.of(
            "Fatal error",
            "Warning:",
            "Warning -",
            "Uncaught Exception",
            "failed to open stream",
            "include_path",
            "Stack trace",
            "on line",
            "/home/",
            "/var/www/",
            "/srv/www/",
            "/usr/share/",
            "/opt/",
            "C:\\\\",
            "in "
    );

    // regexes to detect absolute paths and full-path disclosures in different formats
    private static final List<Pattern> FPD_REGEXES = List.of(
            Pattern.compile("(/(?:home|var|srv|opt|usr)[^\\s'\"<>]+)"), // Linux absolute paths
            Pattern.compile("(/[^\\s'\"<>]+)\\s+on\\s+line\\s+\\d+"),   // PHP file on line
            Pattern.compile("([A-Za-z]:\\\\(?:[^\\s\"'<>]+\\\\)*[^\\s\"'<>]+)"), // Windows paths
            Pattern.compile("Fatal\\s+error:\\s+[^\\n]+"),
            Pattern.compile("Warning:\\s+[^\\n]+"),
            Pattern.compile("#\\d+\\s+[^\\n]+\\((?:[^\\n]+)\\)") // stack trace frames
    );

    @PostConstruct
    private void loadPathsFromResource() {
        try {
            ClassPathResource resource = new ClassPathResource("scanner-data/fpd_paths.txt");
            try (BufferedReader r = new BufferedReader(new InputStreamReader(resource.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = r.readLine()) != null) {
                    line = line.trim();
                    if (!line.isEmpty() && !line.startsWith("#")) testPaths.add(line);
                }
            }
        } catch (Exception ex) {
            // log this
        }
    }

    /**
     * Synchronous FPD check: iterates over all paths, saves findings to DB
     */
    public List<ScanFpdFinding> check(ScanResult scanResult) {
        if (scanResult == null || scanResult.getUrl() == null) return Collections.emptyList();

        String baseUrl = scanResult.getUrl();
        if (!baseUrl.endsWith("/")) baseUrl += "/";

        List<ScanFpdFinding> savedFindings = new ArrayList<>();

        for (String path : testPaths) {
            checkSinglePath(baseUrl, path, scanResult).ifPresent(savedFindings::add);
        }

        // mark scanResult if any FPD found
        if (!savedFindings.isEmpty()) {
            scanResult.setFullPathDisclosure(true);
            scanLogService.warn(scanResult, "Full path disclosure detected.");
        } else {
            scanResult.setFullPathDisclosure(false);
        }

        scanResultRepository.save(scanResult);

        return savedFindings;
    }

    /**
     * Check a single path for FPD patterns (regex and textual)
     */
    private Optional<ScanFpdFinding> checkSinglePath(String baseUrl, String path, ScanResult scanResult) {
        String fullUrl = baseUrl + path;

        try {
            // use HttpRequest to count requests
            var conn = HttpRequest.getRequest(fullUrl);

            int code = conn.getResponseCode();
            if (code != 200 && code != 500 && code != 403) return Optional.empty();

            String html = HttpRequest.readResponse(conn);

            // 1) regex detection
            for (Pattern pattern : FPD_REGEXES) {
                Matcher matcher = pattern.matcher(html);
                if (matcher.find()) {
                    String snippet = html.substring(Math.max(0, matcher.start() - 80), Math.min(html.length(), matcher.end() + 80));
                    ScanFpdFinding finding = ScanFpdFinding.builder()
                            .scan(scanResult)
                            .createdAt(LocalDateTime.now())
                            .path(path)
                            .patternMatched(pattern.pattern())
                            .snippet(snippet)
                            .build();
                    return Optional.of(findingRepo.save(finding));
                }
            }

            // 2) textual signature detection
            for (String sig : FPD_PATTERNS) {
                if (html.contains(sig)) {
                    int idx = html.indexOf(sig);
                    int s = Math.max(0, idx - 80);
                    int e = Math.min(html.length(), idx + sig.length() + 80);
                    String snippet = html.substring(s, e);
                    ScanFpdFinding finding = ScanFpdFinding.builder()
                            .scan(scanResult)
                            .createdAt(LocalDateTime.now())
                            .path(path)
                            .patternMatched(sig)
                            .snippet(snippet)
                            .build();
                    return Optional.of(findingRepo.save(finding));
                }
            }

        } catch (Exception ignored) {
        }

        return Optional.empty();
    }
}
