package org.wpinspector.backend.service.scanner.modules;

import lombok.RequiredArgsConstructor;
import org.wpinspector.backend.entity.ScanHeader;
import org.wpinspector.backend.entity.ScanResult;
import org.wpinspector.backend.repository.ScanHeaderRepository;
import org.wpinspector.backend.utils.HttpRequest;
import org.wpinspector.backend.utils.ScanUrl;
import org.springframework.stereotype.Service;

import java.net.HttpURLConnection;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class HeadersService {

    private final ScanHeaderRepository headerRepo;

    public void extract(ScanResult scanResult) {
        String urlStr = ScanUrl.resolve(scanResult);

        try {
            HttpURLConnection connection = HttpRequest.headRequest(urlStr);
            Map<String, List<String>> headers = connection.getHeaderFields();

            if (headers != null) {
                for (Map.Entry<String, List<String>> entry : headers.entrySet()) {
                    String headerName = entry.getKey();
                    List<String> values = entry.getValue();

                    if (values != null) {
                        for (String headerValue : values) {
                            ScanHeader header = ScanHeader.builder()
                                    .scan(scanResult)
                                    .headerName(headerName != null ? headerName : "")
                                    .headerValue(headerValue)
                                    .build();
                            headerRepo.save(header);

                            if ("x-powered-by".equalsIgnoreCase(headerName) && headerValue != null) {
                                scanResult.setPhpVersion(headerValue); // optional: store PHP version
                            }
                        }
                    }
                }
            }

            connection.disconnect();

        } catch (Exception e) {
            System.err.println("Error extracting headers for " + urlStr + ": " + e.getMessage());
        }
    }

}

