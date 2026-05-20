package org.wpinspector.backend.service.scanner.modules;

import org.wpinspector.backend.entity.ScanResult;
import org.wpinspector.backend.utils.HttpRequest;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.net.HttpURLConnection;

@Service
public class MustUsePluginsService {

    public void check(ScanResult scanResult) {
        try {
            HttpURLConnection connection = HttpRequest.headRequest(
                    scanResult.getUrl(),
                    "wp-content/mu-plugins/"
            );
            int code = connection.getResponseCode();
            boolean enabled = code == HttpURLConnection.HTTP_OK
                    || code == HttpURLConnection.HTTP_FORBIDDEN;
            scanResult.setMuPluginsEnabled(enabled);
            if (enabled) {
                scanResult.setMuPluginsPath(scanResult.getUrl() + "wp-content/mu-plugins/");
            }
        } catch (IOException ignored) {
        }
    }
}
