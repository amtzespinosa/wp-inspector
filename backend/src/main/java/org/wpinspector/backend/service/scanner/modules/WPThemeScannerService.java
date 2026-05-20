package org.wpinspector.backend.service.scanner.modules;

import lombok.RequiredArgsConstructor;
import org.wpinspector.backend.entity.ScanResult;
import org.wpinspector.backend.entity.ScanTheme;
import org.wpinspector.backend.repository.ScanThemeRepository;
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
public class WPThemeScannerService {

    private static final Pattern THEME_PATTERN =
            Pattern.compile("/wp-content/themes/([^/]+)/");
    private static final Pattern VERSION_FROM_SOURCE =
            Pattern.compile("/wp-content/themes/%s/.*?\\?ver=(\\d+(?:\\.\\d+)*)");
    private static final Pattern VERSION_FROM_STYLE =
            Pattern.compile("(?im)^\\s*Version:\\s*([\\d.]+)");
    private static final Pattern VERSION_FROM_README =
            Pattern.compile("(?im)^\\s*Stable tag:\\s*([\\d.]+)");

    private final ScanThemeRepository scanThemeRepository;

    public List<ScanTheme> scanThemes(ScanResult scanResult) {
        String html = fetchHtml(scanResult.getUrl());
        if (html == null || html.isBlank()) {
            return List.of();
        }

        List<String> slugs = extractThemes(html);
        if (slugs.isEmpty()) {
            return List.of();
        }

        List<ScanTheme> themes = new ArrayList<>();
        for (String slug : slugs) {
            String version = extractVersionFromSource(html, slug);
            if (version == null) {
                version = extractVersionFromStyle(scanResult.getUrl(), slug);
            }
            if (version == null) {
                version = extractVersionFromReadme(scanResult.getUrl(), slug);
            }

            themes.add(
                    ScanTheme.builder()
                            .scan(scanResult)
                            .name(slug)
                            .slug(slug)
                            .version(version)
                            .url(scanResult.getUrl() + "wp-content/themes/" + slug + "/")
                            .build()
            );
        }

        return scanThemeRepository.saveAll(themes);
    }

    private String fetchHtml(String baseUrl) {
        try {
            HttpURLConnection connection = HttpRequest.getRequest(baseUrl);
            return HttpRequest.readBody(connection);
        } catch (IOException ignored) {
            return null;
        }
    }

    private List<String> extractThemes(String html) {
        Matcher matcher = THEME_PATTERN.matcher(html);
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

    private String extractVersionFromStyle(String baseUrl, String slug) {
        String stylePath = "wp-content/themes/" + slug + "/style.css";
        try {
            HttpURLConnection connection = HttpRequest.getRequest(baseUrl, stylePath);
            String body = HttpRequest.readResponse(connection);
            Matcher matcher = VERSION_FROM_STYLE.matcher(body);
            if (matcher.find()) {
                return matcher.group(1);
            }
        } catch (IOException ignored) {
        }
        return null;
    }

    private String extractVersionFromReadme(String baseUrl, String slug) {
        String readmePath = "wp-content/themes/" + slug + "/readme.txt";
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
