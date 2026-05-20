package org.wpinspector.backend.service.scanner.modules;

import lombok.RequiredArgsConstructor;
import org.wpinspector.backend.entity.ScanResult;
import org.wpinspector.backend.repository.ScanResultRepository;
import org.wpinspector.backend.service.ScanLogService;
import org.wpinspector.backend.utils.HttpRequest;
import org.wpinspector.backend.utils.ScanUrl;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
public class PhpVersionService {

    private static final Pattern PHP_VERSION_REGEX = Pattern.compile("PHP/(\\d+\\.\\d+\\.\\d+)");
    private final ScanResultRepository resultRepo;
    private final ScanLogService scanLogService;

    /**
     * Extracts the PHP version and stores it in the scan result.
     */
    public void extract(ScanResult scanResult) {
        String phpVersion = null;

        try {
            String baseUrl = ScanUrl.resolve(scanResult);

            // Check headers: Server and X-Powered-By
            var conn = HttpRequest.headRequest(baseUrl);
            String serverHeader = conn.getHeaderField("Server");
            String xPoweredBy = conn.getHeaderField("X-Powered-By");

            phpVersion = extractFromHeader(serverHeader);
            if (phpVersion == null) {
                phpVersion = extractFromHeader(xPoweredBy);
            }

            // Try phpinfo.php if headers failed
            if (phpVersion == null) {
                phpVersion = extractFromPhpInfo(baseUrl);
            }

            // Optionally, try readme.html or other WP files
            if (phpVersion == null) {
                phpVersion = extractFromReadme(baseUrl);
            }

            if (phpVersion == null) {
                phpVersion = "PHP version unknown.";
            }

            scanResult.setPhpVersion(phpVersion);
            resultRepo.save(scanResult);
            scanLogService.info(scanResult, "PHP version: " + phpVersion);

        } catch (Exception e) {
            scanLogService.error(scanResult, "PHP version check failed: " + e.getMessage());
        }
    }

    /** Extract PHP version from a string using regex */
    private String extractFromHeader(String header) {
        if (header == null) return null;
        Matcher matcher = PHP_VERSION_REGEX.matcher(header);
        if (matcher.find()) return matcher.group(1);
        return null;
    }

    /** Try accessing phpinfo.php if it exists */
    private String extractFromPhpInfo(String baseUrl) {
        try {
            var conn = HttpRequest.getRequest(baseUrl, "phpinfo.php");
            if (conn.getResponseCode() != 200) return null;

            String body = HttpRequest.readResponse(conn);
            Matcher matcher = Pattern.compile("PHP Version\\s*</td>\\s*<td.*?>(\\d+\\.\\d+\\.\\d+)</td>", Pattern.CASE_INSENSITIVE)
                    .matcher(body);
            if (matcher.find()) return matcher.group(1);
        } catch (Exception ignored) {}
        return null;
    }

    /** Optional: extract from readme.html if it mentions PHP requirements */
    private String extractFromReadme(String baseUrl) {
        try {
            var conn = HttpRequest.getRequest(baseUrl, "readme.html");
            if (conn.getResponseCode() != 200) return null;

            String body = HttpRequest.readResponse(conn);
            Matcher matcher = Pattern.compile("Requires PHP:\\s*(\\d+\\.\\d+\\.\\d+)", Pattern.CASE_INSENSITIVE)
                    .matcher(body);
            if (matcher.find()) return matcher.group(1);
        } catch (Exception ignored) {}
        return null;
    }
}
