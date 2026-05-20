package org.wpinspector.backend.service.scanner.modules;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.wpinspector.backend.entity.ScanExposedDevFile;
import org.wpinspector.backend.entity.ScanResult;
import org.wpinspector.backend.repository.ScanExposedDevFileRepository;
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
@Slf4j
public class GitExposureService {

    private final ScanExposedDevFileRepository devRepo;

    private static final String PATHS_FILE = "scanner-data/git_exposed_paths.txt";

    /**
     * Loads dictionary from /resources/scanner-data/git_exposed_paths.txt
     */
    private List<String> loadPaths() {
        List<String> paths = new ArrayList<>();

        try {
            ClassPathResource dict = new ClassPathResource(PATHS_FILE);

            try (BufferedReader br = new BufferedReader(
                    new InputStreamReader(dict.getInputStream(), StandardCharsets.UTF_8))) {

                String line;
                while ((line = br.readLine()) != null) {
                    line = line.trim();
                    if (!line.isEmpty() && !line.startsWith("#")) {
                        paths.add(line);
                    }
                }
            }

        } catch (Exception e) {
            log.error("ERROR loading Git exposure dictionary '{}': {}", PATHS_FILE, e.getMessage());
        }

        return paths;
    }

    /**
     * Performs Git/dev-file exposure scan and stores findings in scan_exposed_dev_files table.
     */
    public void check(ScanResult scanResult) {

        String baseUrl = ScanUrl.resolve(scanResult);
        Long scanId = scanResult.getId();

        List<String> dictionary = loadPaths();

        for (String path : dictionary) {
            try {
                HttpURLConnection head = HttpRequest.headRequest(baseUrl, path);
                int code = head.getResponseCode();

                // Suspicious: 200 / 206 / 403 / 401 / 405
                if (code == 200 || code == 206 || code == 403 || code == 401 || code == 405) {

                    String preview = "";
                    try {
                        HttpURLConnection getConn = HttpRequest.getRequest(baseUrl, path);
                        preview = HttpRequest.readPartial(getConn, 500);
                    } catch (Exception ignored) {}

                    boolean isLeak = looksLikeGitLeak(path, preview);

                    // Store result in DB
                    ScanExposedDevFile devFinding = ScanExposedDevFile.builder()
                            .scanId(scanId)
                            .path(path)
                            .url(baseUrl + path)
                            .httpStatus(code)
                            .snippet(preview)
                            .build();

                    devRepo.save(devFinding);
                }

            } catch (Exception ignored) {}
        }
    }

    /**
     * Heuristic detection for real leak
     */
    private boolean looksLikeGitLeak(String path, String body) {

        path = path.toLowerCase();
        String content = body == null ? "" : body.toLowerCase();

        // Direct .git folder = instant leak
        if (path.startsWith(".git/") || path.contains("/.git/"))
            return true;

        // HEAD
        if (path.endsWith("HEAD") && content.contains("refs/heads/"))
            return true;

        // config
        if (path.endsWith("config") && content.contains("[core]"))
            return true;

        // .gitignore
        if (path.endsWith(".gitignore") &&
                (content.contains("node_modules") || content.contains("vendor/")))
            return true;

        // Docker
        if (path.endsWith("docker-compose.yml") && content.contains("services:"))
            return true;

        // Composer
        if (path.endsWith("composer.json") && content.contains("{"))
            return true;

        // NodeJS
        if (path.endsWith("package.json") && content.contains("{"))
            return true;

        // CI/CD
        if (path.endsWith(".gitlab-ci.yml") && content.contains("stages:"))
            return true;

        return false;
    }
}

