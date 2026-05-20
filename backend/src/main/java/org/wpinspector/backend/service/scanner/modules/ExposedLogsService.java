package org.wpinspector.backend.service.scanner.modules;

import lombok.RequiredArgsConstructor;
import org.wpinspector.backend.entity.ScanExposedLog;
import org.wpinspector.backend.entity.ScanResult;
import org.wpinspector.backend.repository.ScanExposedLogRepository;
import org.wpinspector.backend.repository.ScanResultRepository;
import org.wpinspector.backend.service.ScanLogService;
import org.wpinspector.backend.utils.HttpRequest;
import org.wpinspector.backend.utils.ScanUrl;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ExposedLogsService {

    private final ScanExposedLogRepository exposedLogRepo;
    private final ScanResultRepository resultRepo;
    private final ScanLogService scanLogService;

    private static final String LOG_PATHS_FILE = "scanner-data/log_paths.txt";

    private List<String> loadLogDictionary() {
        List<String> logs = new ArrayList<>();
        try {
            ClassPathResource resource = new ClassPathResource(LOG_PATHS_FILE);
            try (BufferedReader br = new BufferedReader(
                    new InputStreamReader(resource.getInputStream(), StandardCharsets.UTF_8))) {

                String line;
                while ((line = br.readLine()) != null) {
                    line = line.trim();
                    if (!line.isEmpty() && !line.startsWith("#")) {
                        logs.add(line);
                    }
                }
            }
        } catch (Exception e) {
            System.err.println("ERROR: Cannot load log dictionary: " + e.getMessage());
        }
        return logs;
    }

    public void check(ScanResult scanResult) {
        String baseUrl = ScanUrl.resolve(scanResult);
        if (!baseUrl.endsWith("/")) baseUrl += "/";

        List<String> dictionary = loadLogDictionary();
        List<ScanExposedLog> foundLogs = new ArrayList<>();

        for (String logPath : dictionary) {
            try {
                HttpURLConnection conn = HttpRequest.getRequest(baseUrl, logPath);
                int code = conn.getResponseCode();

                if (code == 200 || code == 206) {
                    String preview = "";
                    try {
                        preview = HttpRequest.readPartial(conn, 800);
                    } catch (Exception ignored) {}

                    if (looksLikeLog(preview)) {
                        ScanExposedLog log = ScanExposedLog.builder()
                                .scan(scanResult)
                                .path(logPath)
                                .url(baseUrl + logPath)
                                .httpStatus(code)
                                .snippet(preview)
                                .build();
                        exposedLogRepo.save(log);
                        foundLogs.add(log);
                    }
                }

            } catch (Exception ignored) {}
        }

        // update ScanResult summary
        if (!foundLogs.isEmpty()) {
            scanResult.setExposedLogs(true);
            scanResult.setExposedLogsPaths(
                    String.join(",", foundLogs.stream().map(ScanExposedLog::getPath).toList())
            );
            scanLogService.warn(scanResult, "Exposed logs detected: " +
                    String.join(", ", foundLogs.stream().map(ScanExposedLog::getPath).toList()));
        } else {
            scanResult.setExposedLogs(false);
            scanResult.setExposedLogsPaths("No exposed logs found.");
            scanLogService.info(scanResult, "No exposed logs detected.");
        }

        resultRepo.save(scanResult);
    }

    private boolean looksLikeLog(String content) {
        if (content == null) return false;

        String lower = content.toLowerCase();

        return lower.contains("error") ||
                lower.contains("warning") ||
                lower.contains("exception") ||
                lower.contains("stack trace") ||
                lower.contains("notice") ||
                lower.contains("fatal") ||
                lower.matches(".*\\d{4}-\\d{2}-\\d{2}.*") ||   // Date-based logs
                lower.matches(".*\\d{2}:\\d{2}:\\d{2}.*") ||   // Time stamps
                lower.contains("php") ||
                lower.contains("nginx") ||
                lower.contains("apache") ||
                lower.contains("log");
    }
}

