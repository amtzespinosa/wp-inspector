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
public class ReadmeService {

    private final ScanResultRepository resultRepo;

    /**
     * Checks if readme.html exists for the project and updates the ScanResult.
     */
    public void check(ScanResult scanResult) {
        String urlStr = ScanUrl.resolve(scanResult);
        String readmePath = "readme.html";

        try {
            HttpURLConnection connection = HttpRequest.getRequest(urlStr, readmePath);

            if (HttpRequest.requestResponseCodeOk(connection)) {
                scanResult.setReadme(urlStr + readmePath);
            } else {
                scanResult.setReadme("Not found.");
            }

            resultRepo.save(scanResult);
            connection.disconnect();
        } catch (IOException e) {
            scanResult.setReadme("Error fetching readme.html: " + e.getMessage());
            resultRepo.save(scanResult);
        }
    }
}

