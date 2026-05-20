package org.wpinspector.backend.service.scanner.modules;

import lombok.RequiredArgsConstructor;
import org.wpinspector.backend.entity.DatabaseDumpFinding;
import org.wpinspector.backend.entity.ScanResult;
import org.wpinspector.backend.repository.DatabaseDumpFindingRepository;
import org.wpinspector.backend.utils.HttpRequest;
import org.springframework.stereotype.Service;

import java.net.HttpURLConnection;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;

@Service
@RequiredArgsConstructor
public class DatabaseDumpService {

    private final DatabaseDumpFindingRepository dumpRepo;

    private static final int THREADS = 10;
    private final ExecutorService executor = Executors.newFixedThreadPool(THREADS);

    // Path to TXT file inside resources
    private static final String PATTERN_FILE = "scanner-data/db_dump_patterns.txt";

    /**
     * Main scanner entry point
     */
    public void check(ScanResult scanResult) {
        String baseUrl = scanResult.getUrl();

        List<String> patterns = loadPatternsFromResource();
        if (patterns.isEmpty()) return;

        List<Future<?>> futures = new ArrayList<>();
        for (String fileName : patterns) {
            futures.add(executor.submit(() -> checkDumpFile(baseUrl, fileName, scanResult.getId())));
        }

        // Wait for all tasks
        futures.forEach(f -> {
            try { f.get(); } catch (Exception ignored) {}
        });
    }

    /**
     * Loads all patterns from resources/db_dump_patterns.txt
     */
    private List<String> loadPatternsFromResource() {
        try {
            var resource = getClass().getClassLoader().getResourceAsStream(PATTERN_FILE);
            if (resource == null) return List.of();
            List<String> lines = new ArrayList<>();
            try (var reader = new java.io.BufferedReader(new java.io.InputStreamReader(resource))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    line = line.trim();
                    if (!line.isEmpty() && !line.startsWith("#")) {
                        lines.add(line);
                    }
                }
            }
            return lines;
        } catch (Exception e) {
            return List.of(); // fallback empty
        }
    }

    /**
     * Checks one candidate dump file
     */
    private void checkDumpFile(String baseUrl, String fileName, Long scanId) {
        try {
            HttpURLConnection conn = HttpRequest.headRequest(baseUrl, fileName);
            int code = conn.getResponseCode();

            if (code != 200) return;

            long size = conn.getContentLengthLong();
            boolean isDump = heuristicDumpCheck(conn, size);
            String fullUrl = conn.getURL().toString();

            dumpRepo.save(DatabaseDumpFinding.builder()
                    .scanId(scanId)
                    .url(fullUrl)
                    .httpStatus(code)
                    .contentLength(size)
                    .looksLikeDatabaseDump(isDump)
                    .detectionReason(getReason(isDump, size))
                    .build());

        } catch (Exception ignored) {}
    }

    /**
     * Heuristic determination of SQL dump
     */
    private boolean heuristicDumpCheck(HttpURLConnection conn, long size) {
        if (size > 5_000_000) return true;
        if (size > 1_000_000) return true;

        String type = conn.getContentType();
        if (type != null && (type.contains("sql") || type.contains("gzip") || type.contains("octet-stream")))
            return true;

        try {
            HttpURLConnection getConn = HttpRequest.getRequest(conn.getURL().toString());
            String sample = HttpRequest.readPartial(getConn, 2000);

            return sample.contains("INSERT INTO") ||
                    sample.contains("CREATE TABLE") ||
                    sample.contains("DROP TABLE") ||
                    sample.contains("MySQL dump");

        } catch (Exception ignored) {}
        return false;
    }

    private String getReason(boolean isDump, long size) {
        if (!isDump) return "Low confidence";
        if (size > 5_000_000) return "Large file typical of SQL dump";
        if (size > 1_000_000) return "File size resembles DB backup";
        return "Matched SQL dump signature";
    }
}
