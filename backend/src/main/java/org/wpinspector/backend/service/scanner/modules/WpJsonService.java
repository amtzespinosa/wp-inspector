package org.wpinspector.backend.service.scanner.modules;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.wpinspector.backend.entity.ScanResult;
import org.wpinspector.backend.repository.ScanResultRepository;
import org.wpinspector.backend.service.ScanLogService;
import org.wpinspector.backend.utils.HttpRequest;
import org.wpinspector.backend.utils.ScanUrl;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class WpJsonService {

    private final ScanResultRepository resultRepo;
    private final ScanLogService scanLogService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public void check(ScanResult scanResult) {
        String urlStr = ScanUrl.resolve(scanResult);
        String wpJsonPath = "wp-json/";
        String wpJsonUrl = urlStr + wpJsonPath;

        try {
            HttpURLConnection connection = HttpRequest.getRequest(urlStr, wpJsonPath);
            String body = HttpRequest.readBody(connection);

            if (!HttpRequest.requestResponseCodeOk(connection) || body == null || body.isBlank()) {
                scanResult.setWpJsonUrl(null);
                scanResult.setWpJsonOembedUrl(null);
                scanResult.setWpJsonOembedInfo(null);
                resultRepo.save(scanResult);
                connection.disconnect();
                return;
            }

            JsonNode root = objectMapper.readTree(body);
            scanResult.setWpJsonUrl(wpJsonUrl);
            scanResult.setWpJsonOembedInfo(fetchOembed(scanResult, urlStr));
            resultRepo.save(scanResult);
            connection.disconnect();
        } catch (IOException e) {
            scanResult.setWpJsonUrl(null);
            scanResult.setWpJsonOembedUrl(null);
            scanResult.setWpJsonOembedInfo(null);
            resultRepo.save(scanResult);
            scanLogService.error(scanResult, "WP JSON check failed: " + e.getMessage());
        }
    }

    private String fetchOembed(ScanResult scanResult, String urlStr) {
        try {
            String encodedUrl = URLEncoder.encode(urlStr, StandardCharsets.UTF_8);
            String endpoint = "wp-json/oembed/1.0/embed?url=" + encodedUrl;
            HttpURLConnection connection = HttpRequest.getRequest(urlStr, endpoint);
            String body = HttpRequest.readBody(connection);
            if (!HttpRequest.requestResponseCodeOk(connection) || body == null || body.isBlank()) {
                scanResult.setWpJsonOembedUrl(null);
                connection.disconnect();
                return null;
            }

            JsonNode payload = objectMapper.readTree(body);
            scanResult.setWpJsonOembedUrl(urlStr + endpoint);

            String title = payload.path("title").asText("");
            String type = payload.path("type").asText("");
            String provider = payload.path("provider_name").asText("");
            String author = payload.path("author_name").asText("");
            connection.disconnect();

            List<String> parts = new ArrayList<>();
            if (!title.isBlank()) {
                parts.add("title=" + title);
            }
            if (!type.isBlank()) {
                parts.add("type=" + type);
            }
            if (!provider.isBlank()) {
                parts.add("provider=" + provider);
            }
            if (!author.isBlank()) {
                parts.add("author=" + author);
            }
            return parts.isEmpty() ? "OK" : String.join(" | ", parts);
        } catch (IOException e) {
            scanLogService.warn(scanResult, "WP JSON oEmbed fetch failed: " + e.getMessage());
            scanResult.setWpJsonOembedUrl(null);
            return null;
        }
    }
}
