package org.wpinspector.backend.service.scanner.modules;

import lombok.RequiredArgsConstructor;
import org.wpinspector.backend.entity.ScanResult;
import org.wpinspector.backend.repository.ScanResultRepository;
import org.wpinspector.backend.service.ScanLogService;
import org.wpinspector.backend.utils.HttpRequest;
import org.wpinspector.backend.utils.ScanUrl;
import org.springframework.stereotype.Service;

import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.URL;
import java.util.*;

@Service
@RequiredArgsConstructor
public class ServerFingerprintService {

    private final ScanResultRepository resultRepo;
    private final ScanLogService scanLogService;

    public void fingerprint(ScanResult scanResult) {
        String urlStr = ScanUrl.resolve(scanResult);

        try {
            HttpURLConnection connection = HttpRequest.headRequest(urlStr);
            Map<String, List<String>> headers = connection.getHeaderFields();

            // --- Server header ---
            String server = connection.getHeaderField("Server");
            scanResult.setServer(server);

            // --- IP address ---
            String host = new URL(urlStr).getHost();
            String ip = InetAddress.getByName(host).getHostAddress();
            scanResult.setIpAddress(ip);

            // --- WAF detection ---
            List<String> wafDetected = detectWaf(headers);
            if (wafDetected.isEmpty()) {
                scanResult.setWafDetected("No WAF detected.");
            } else {
                scanResult.setWafDetected(String.join(",", wafDetected));
            }

            // --- Cookies ---
            List<String> cookies = headers.get("Set-Cookie");
            if (cookies != null && !cookies.isEmpty()) {
                scanResult.setCookies(String.join("\n", cookies));
                String findings = analyzeCookieFlags(cookies);
                if (findings != null && !findings.isBlank()) {
                    scanResult.setCookieFindings(findings);
                    scanLogService.warn(scanResult, "Cookie flag issues detected.");
                }
            }

            resultRepo.save(scanResult);
            scanLogService.info(scanResult, "Server fingerprinted: " +
                    (server == null ? "unknown server" : server) +
                    ", IP " + ip);

        } catch (Exception e) {
            scanResult.setReadme("Fingerprinting failed: " + e.getMessage());
            resultRepo.save(scanResult);
            scanLogService.error(scanResult, "Server fingerprinting failed: " + e.getMessage());
        }
    }

    private String analyzeCookieFlags(List<String> cookies) {
        if (cookies == null || cookies.isEmpty()) {
            return null;
        }
        List<String> issues = new ArrayList<>();
        for (String cookie : cookies) {
            if (cookie == null || cookie.isBlank()) {
                continue;
            }
            String lower = cookie.toLowerCase();
            String name = cookie.split("=", 2)[0].trim();
            List<String> missing = new ArrayList<>();
            if (!lower.contains("httponly")) {
                missing.add("HttpOnly");
            }
            if (!lower.contains("secure")) {
                missing.add("Secure");
            }
            if (!lower.contains("samesite")) {
                missing.add("SameSite");
            }
            if (!missing.isEmpty()) {
                issues.add(name + ": missing " + String.join(", ", missing));
            }
        }
        if (issues.isEmpty()) {
            return null;
        }
        return String.join("\n", issues);
    }

    private List<String> detectWaf(Map<String, List<String>> headers) {
        Set<String> detected = new HashSet<>();

        headers.forEach((key, values) -> {
            String k = key == null ? "" : key.toLowerCase();
            String v = String.join(" ", values).toLowerCase();

            if (k.startsWith("cf-") || v.contains("cloudflare")) detected.add("Cloudflare");
            if (v.contains("sucuri") || k.contains("x-sucuri")) detected.add("Sucuri");
            if (v.contains("wordfence")) detected.add("Wordfence");
            if (v.contains("mod_security")) detected.add("ModSecurity");
            if (v.contains("akamai")) detected.add("Akamai");
        });

        return new ArrayList<>(detected);
    }
}

