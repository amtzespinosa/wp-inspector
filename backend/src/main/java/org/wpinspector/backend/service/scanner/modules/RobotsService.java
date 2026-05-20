package org.wpinspector.backend.service.scanner.modules;

import lombok.RequiredArgsConstructor;
import org.wpinspector.backend.entity.ScanRobotsEntry;
import org.wpinspector.backend.entity.ScanResult;
import org.wpinspector.backend.repository.ScanRobotsEntryRepository;
import org.wpinspector.backend.repository.ScanResultRepository;
import org.wpinspector.backend.utils.HttpRequest;
import org.wpinspector.backend.utils.ScanUrl;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.nio.charset.StandardCharsets;

@Service
@RequiredArgsConstructor
public class RobotsService {

    private final ScanResultRepository resultRepo;
    private final ScanRobotsEntryRepository robotsEntryRepo;

    public void check(ScanResult scanResult) {
        String urlStr = ScanUrl.resolve(scanResult);
        String robotsPath = "robots.txt";

        try {
            HttpURLConnection connection = HttpRequest.getRequest(urlStr, robotsPath);

            if (HttpRequest.requestResponseCodeOk(connection)) {

                scanResult.setRobotsTxt(urlStr + robotsPath);
                resultRepo.save(scanResult);

                try (BufferedReader reader = new BufferedReader(
                        new InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8))) {

                    String line;
                    while ((line = reader.readLine()) != null) {
                        line = line.trim();

                        // Skip empty lines or comments
                        if (line.isEmpty() || line.startsWith("#")) continue;

                        String[] parts = line.split(":", 2);
                        if (parts.length != 2) continue;

                        String directive = parts[0].trim();
                        String value = parts[1].trim();

                        // Store in DB
                        ScanRobotsEntry entry = ScanRobotsEntry.builder()
                                .scanResult(scanResult)
                                .directive(directive)
                                .value(value)
                                .critical(false)
                                .build();

                        // --- Juicy paths check ---
                        String[] juicyPaths = {".env", "wp-admin/", "wp-admin/admin-ajax.php", "wp-config.php", "backup/", "uploads/"};

                        for (String path : juicyPaths) {
                            if (value.equalsIgnoreCase(path)) {
                                entry.setCritical(true); // mark as critical
                                break;
                            }
                        }
                        robotsEntryRepo.save(entry);

                    }
                }

            } else {
                scanResult.setRobotsTxt("Not found.");
                resultRepo.save(scanResult);
            }

            connection.disconnect();
        } catch (IOException e) {
            scanResult.setRobotsTxt("Error fetching robots.txt: " + e.getMessage());
            resultRepo.save(scanResult);
        }
    }
}

