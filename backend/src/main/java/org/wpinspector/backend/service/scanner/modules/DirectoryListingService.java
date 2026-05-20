package org.wpinspector.backend.service.scanner.modules;

import lombok.RequiredArgsConstructor;
import org.wpinspector.backend.entity.ScanResult;
import org.wpinspector.backend.repository.ScanResultRepository;
import org.wpinspector.backend.service.ScanLogService;
import org.wpinspector.backend.utils.HttpRequest;
import org.wpinspector.backend.utils.ScanUrl;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class DirectoryListingService {

    private final ScanResultRepository resultRepo;
    private final ScanLogService scanLogService;

    private List<String> wpDirectories = new ArrayList<>();

    // Load directories from TXT file in resources
    private void loadDirectories() {
        if (!wpDirectories.isEmpty()) return; // already loaded

        try {
            ClassPathResource resource = new ClassPathResource("scanner-data/wp_dirs.txt");
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(resource.getInputStream(), StandardCharsets.UTF_8))) {

                String line;
                while ((line = reader.readLine()) != null) {
                    line = line.trim();
                    if (!line.isEmpty() && !line.startsWith("#")) {
                        if (!line.endsWith("/")) line += "/";
                        wpDirectories.add(line);
                    }
                }
            }
        } catch (IOException e) {
            // log this
        }
    }

    public void check(ScanResult scanResult) {
        loadDirectories();

        String urlStr = ScanUrl.resolve(scanResult);
        if (!urlStr.endsWith("/")) urlStr += "/";

        List<String> exposedDirs = new ArrayList<>();

        for (String dir : wpDirectories) {
            try {
                HttpURLConnection connection = HttpRequest.getRequest(urlStr, dir);

                if (HttpRequest.requestResponseCodeOk(connection)) {
                    String response = "";
                    try {
                        response = HttpRequest.readResponse(connection);
                    } catch (IOException ignored) {}

                    if (isDirectoryListing(response)) {
                        exposedDirs.add(dir);
                    }
                }

            } catch (IOException ignored) {}
        }

        if (!exposedDirs.isEmpty()) {
            scanResult.setDirectoryListing(true);
            scanResult.setDirectoryListingPaths(String.join(",", exposedDirs));
            scanLogService.info(scanResult, "Directory listing exposed: " + String.join(", ", exposedDirs));
        } else {
            scanResult.setDirectoryListing(false);
            scanResult.setDirectoryListingPaths("No listable directories found.");
            scanLogService.info(scanResult, "No directory listings detected.");
        }

        resultRepo.save(scanResult);
    }

    private boolean isDirectoryListing(String html) {
        if (html == null) return false;

        String lower = html.toLowerCase();

        return lower.contains("index of /") ||
                lower.contains("<title>index of") ||
                lower.contains("parent directory") ||
                lower.contains("last modified") ||
                lower.contains("directory listing");
    }
}

