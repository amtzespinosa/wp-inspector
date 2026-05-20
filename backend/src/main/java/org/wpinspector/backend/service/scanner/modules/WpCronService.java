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
public class WpCronService {

    private final ScanResultRepository resultRepo;

    public void check(ScanResult scanResult) {

        String urlStr = ScanUrl.resolve(scanResult);
        String wpCronUrl = urlStr + "wp-cron.php";

        try {
            HttpURLConnection connection = HttpRequest.getRequest(wpCronUrl);
            int status = connection.getResponseCode();

            String body = HttpRequest.readResponse(connection);

            boolean enabled = status == 200;
            scanResult.setWpCronEnabled(enabled);
            scanResult.setWpCron(wpCronUrl);

            // Vulnerability detection
            StringBuilder vulnInfo = new StringBuilder();

            if (enabled) {

                int length = body != null ? body.length() : 0;

                // Body should normally be empty or very small
                if (length > 2000) {
                    vulnInfo.append("Large response size suggests cron exposure. ");
                }

                if (body.contains("Action Scheduler") ||
                        body.contains("Scheduled") ||
                        body.contains("wp_cron") ||
                        body.contains("do_action") ||
                        body.contains("Cron"))
                {
                    vulnInfo.append("Cron internals exposed: ");
                }

                if (body.toLowerCase().contains("warning") ||
                        body.toLowerCase().contains("error") ||
                        body.toLowerCase().contains("notice"))
                {
                    vulnInfo.append("PHP errors leaked in response. ");
                }
            }

            if (vulnInfo.length() > 0) {
                scanResult.setWpCronVulnerable(vulnInfo.toString().trim());
            } else {
                scanResult.setWpCronVulnerable("No");
            }

            resultRepo.save(scanResult);
            connection.disconnect();

        } catch (IOException e) {
            scanResult.setWpCronEnabled(false);
            scanResult.setWpCronVulnerable("No");
            resultRepo.save(scanResult);
        }
    }
}

