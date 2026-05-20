package org.wpinspector.backend.service.scanner.modules;

import lombok.RequiredArgsConstructor;
import org.wpinspector.backend.entity.ScanPlugin;
import org.wpinspector.backend.entity.ScanResult;
import org.wpinspector.backend.repository.ScanPluginRepository;
import org.wpinspector.backend.utils.HttpRequest;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.net.HttpURLConnection;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
public class WPPluginScannerService {

    private static final Pattern PLUGIN_PATTERN =
            Pattern.compile("/wp-content/plugins/([^/]+)/");
    private static final Pattern VERSION_FROM_SOURCE =
            Pattern.compile("/wp-content/plugins/%s/.*?\\?ver=(\\d+(?:\\.\\d+)*)");
    private static final Pattern VERSION_FROM_README =
            Pattern.compile("(?im)^\\s*Stable tag:\\s*([\\d.]+)");

    private final ScanPluginRepository scanPluginRepository;

    public List<ScanPlugin> scanPlugins(ScanResult scanResult) {
        String html = fetchHtml(scanResult.getUrl());
        if (html == null || html.isBlank()) {
            return List.of();
        }

        List<String> slugs = extractPlugins(html);
        if (slugs.isEmpty()) {
            return List.of();
        }

        List<ScanPlugin> plugins = new ArrayList<>();
        for (String slug : slugs) {
            String version = extractVersionFromReadme(scanResult.getUrl(), slug);
            if (version == null) {
                version = extractVersionFromSource(html, slug);
            }

            plugins.add(
                    ScanPlugin.builder()
                            .scan(scanResult)
                            .name(slug)
                            .slug(slug)
                            .version(version)
                            .url(scanResult.getUrl() + "wp-content/plugins/" + slug + "/")
                            .repoUrl("https://wordpress.org/plugins/" + slug + "/")
                            .readmeUrl("https://plugins.trac.wordpress.org/browser/" + slug + "/trunk/readme.txt")
                            .build()
            );
        }

        return scanPluginRepository.saveAll(plugins);
    }

    private String fetchHtml(String baseUrl) {
        try {
            HttpURLConnection connection = HttpRequest.getRequest(baseUrl);
            return HttpRequest.readBody(connection);
        } catch (IOException ignored) {
            return null;
        }
    }

    private List<String> extractPlugins(String html) {
        Matcher matcher = PLUGIN_PATTERN.matcher(html);
        Set<String> unique = new HashSet<>();
        List<String> results = new ArrayList<>();
        while (matcher.find()) {
            String slug = matcher.group(1);
            if (slug != null && unique.add(slug)) {
                results.add(slug);
            }
        }
        return results;
    }

    private String extractVersionFromSource(String html, String slug) {
        Pattern pattern = Pattern.compile(String.format(VERSION_FROM_SOURCE.pattern(), Pattern.quote(slug)));
        Matcher matcher = pattern.matcher(html);
        if (matcher.find()) {
            return matcher.group(1);
        }
        return null;
    }

    private String extractVersionFromReadme(String baseUrl, String slug) {
        String readmePath = "wp-content/plugins/" + slug + "/readme.txt";
        try {
            HttpURLConnection connection = HttpRequest.getRequest(baseUrl, readmePath);
            String body = HttpRequest.readResponse(connection);
            Matcher matcher = VERSION_FROM_README.matcher(body);
            if (matcher.find()) {
                return matcher.group(1);
            }
        } catch (IOException ignored) {
        }
        return null;
    }
}
