package org.wpinspector.backend.service.scanner.modules;

import lombok.RequiredArgsConstructor;
import org.wpinspector.backend.entity.ScanResult;
import org.wpinspector.backend.repository.ScanResultRepository;
import org.wpinspector.backend.service.ScanLogService;
import org.wpinspector.backend.utils.HttpRequest;
import org.wpinspector.backend.utils.ScanUrl;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.net.HttpURLConnection;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class WpConfigService {

    private final ScanResultRepository resultRepo;
    private final ScanLogService scanLogService;

    private static final List<String> WP_CONFIGS = List.of(
            "wp-config.php",
            "wp-config.php~",
            "wp-config.php.bak",
            "wp-config.php.back",
            "wp-config.php.docker",
            "wp-config.php.sample",
            "wp-config.php.sample",
            "wp-config-docker.php",
            "wp-config-sample.php"
    );


    public void check(ScanResult scanResult) {

        String urlStr = ScanUrl.resolve(scanResult);
        List<String> exposedWpConfigs = new ArrayList<>();

        for (String dir : WP_CONFIGS) {
            try {
                HttpURLConnection connection = HttpRequest.getRequest(urlStr, dir);

                if (HttpRequest.requestResponseCodeOk(connection)) {
                    String response = "";
                    try {
                        response = HttpRequest.readResponse(connection);
                    } catch (IOException ignored) {
                    }

                    if (isWpConfig(response)) {
                        exposedWpConfigs.add(dir);
                    }
                }

            } catch (IOException ignored) {
            }
        }

        if (!exposedWpConfigs.isEmpty()) {
            scanResult.setWpConfig(String.join(",", exposedWpConfigs));
            scanLogService.warn(scanResult, "Exposed wp-config files: " + String.join(", ", exposedWpConfigs));
        } else {
            scanResult.setWpConfig("No exposed wp-config found.");
            scanLogService.info(scanResult, "No exposed wp-config files detected.");
        }

        resultRepo.save(scanResult);
    }

    private boolean isWpConfig(String html) {
        if (html == null) return false;

        return html.contains("<?php") ||
                html.contains("ABSPATH") ||
                html.contains("env_FILE") ||
                html.contains("MySQL") ||
                html.contains("define");
    }
}

