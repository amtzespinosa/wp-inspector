package org.wpinspector.backend.service.scanner.modules;

import lombok.RequiredArgsConstructor;
import org.wpinspector.backend.entity.ScanResult;
import org.wpinspector.backend.repository.ScanResultRepository;
import org.wpinspector.backend.utils.HttpRequest;
import org.wpinspector.backend.utils.ScanUrl;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.net.HttpURLConnection;

@Service
@RequiredArgsConstructor
public class SitemapService {

    private final ScanResultRepository resultRepo;

    // TODO: Save the sitemap to spider it?

    /**
     * Checks if sitemap.xml exists for the project and updates the ScanResult.
     */
    public void check(ScanResult scanResult) {
        String urlStr = ScanUrl.resolve(scanResult);
        String sitemapPath = "sitemap.xml";

        try {
            HttpURLConnection connection = HttpRequest.getRequest(urlStr, sitemapPath);

            if (HttpRequest.requestResponseCodeOk(connection)) {
                scanResult.setSitemap(urlStr + sitemapPath);
            } else {
                scanResult.setSitemap(null);
            }

            resultRepo.save(scanResult);
            connection.disconnect();
        } catch (IOException e) {
            scanResult.setSitemap(null);
            resultRepo.save(scanResult);
        }
    }
}

