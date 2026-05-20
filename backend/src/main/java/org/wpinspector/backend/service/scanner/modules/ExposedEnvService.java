package org.wpinspector.backend.service.scanner.modules;

import lombok.RequiredArgsConstructor;
import org.wpinspector.backend.entity.ScanExposedEnv;
import org.wpinspector.backend.entity.ScanResult;
import org.wpinspector.backend.repository.ScanExposedEnvRepository;
import org.wpinspector.backend.utils.HttpRequest;
import org.wpinspector.backend.utils.ScanUrl;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;

@Service
@RequiredArgsConstructor
public class ExposedEnvService {

    private final ScanExposedEnvRepository envRepo;

    private static final int THREADS = 10;
    private List<String> envCandidates;

    public void check(ScanResult scanResult) {
        loadCandidates();  // Load env file names

        String baseUrl = ScanUrl.resolve(scanResult);
        if (!baseUrl.endsWith("/")) baseUrl += "/";

        ExecutorService executor = Executors.newFixedThreadPool(THREADS);
        List<Future<?>> futures = new ArrayList<>();

        for (String candidate : envCandidates) {
            final String path = candidate;
            final String targetUrl = baseUrl + path;

            futures.add(executor.submit(() -> checkFile(targetUrl, path, scanResult)));
        }

        futures.forEach(f -> {
            try { f.get(); } catch (Exception ignored) {}
        });

        executor.shutdown();
    }

    private void loadCandidates() {
        if (envCandidates != null) return; // already loaded

        try {
            ClassPathResource resource = new ClassPathResource("scanner-data/env.txt");
            BufferedReader br = new BufferedReader(new InputStreamReader(resource.getInputStream()));

            envCandidates = br.lines()
                    .map(String::trim)
                    .filter(s -> !s.isEmpty())
                    .toList();

        } catch (Exception e) {
            envCandidates = List.of(".env"); // fallback
        }
    }

    private void checkFile(String url, String path, ScanResult scanResult) {
        try {
            HttpURLConnection head = HttpRequest.headRequest(url);
            int status = head.getResponseCode();

            if (status == 200 || status == 403) {
                // HEAD indicates something exists — do a GET to confirm content
                HttpURLConnection getReq = HttpRequest.getRequest(url);
                int getStatus = getReq.getResponseCode();

                if (getStatus == 200) {
                    String body = HttpRequest.readBody(getReq);

                    if (looksLikeEnv(body)) {
                        saveFinding(path, url, status, body, scanResult);
                    }
                }
            }

        } catch (Exception ignored) {}
    }

    private boolean looksLikeEnv(String content) {
        String lower = content.toLowerCase();

        return lower.contains("db_") ||
                lower.contains("password") ||
                lower.contains("secret") ||
                lower.contains("apikey") ||
                lower.contains("jwt") ||
                lower.contains("token") ||
                lower.contains("=") && content.lines().count() > 3;
    }

    private void saveFinding(String path, String url, int status, String content, ScanResult scan) {
        String snippet = content.length() > 500 ? content.substring(0, 500) : content;

        ScanExposedEnv env = ScanExposedEnv.builder()
                .scan(scan)
                .path(path)
                .url(url)
                .httpStatus(status)
                .snippet(snippet)
                .build();

        envRepo.save(env);
    }
}

