package org.wpinspector.backend.service.scanner.modules;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.wpinspector.backend.entity.ScanResult;
import org.wpinspector.backend.entity.ScanUser;
import org.wpinspector.backend.repository.ScanUserRepository;
import org.wpinspector.backend.utils.HttpRequest;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;

@Service
@RequiredArgsConstructor
public class UserEnumerationService {

    private final ScanUserRepository scanUserRepo;
    private final ObjectMapper mapper = new ObjectMapper();

    /**
     * Performs JSON API user enumeration and stores results in scan_users table.
     * Uses HttpRequest to count requests.
     */
    public void enumerateUsers(ScanResult scanResult) {

        String baseUrl = scanResult.getUrl();
        if (!baseUrl.endsWith("/")) baseUrl += "/";

        try {
            // Use your HttpRequest class to open connection
            var conn = HttpRequest.getRequest(baseUrl, "wp-json/wp/v2/users");

            int code = conn.getResponseCode();
            if (code != 200) {
                return; // enumeration not possible
            }

            // Read response
            try (BufferedReader reader = new BufferedReader(
                    new java.io.InputStreamReader(conn.getInputStream()))) {

                JsonNode json = mapper.readTree(reader);

                if (!json.isArray()) return; // unexpected JSON

                for (JsonNode userNode : json) {

                    String username = userNode.path("slug").asText(null);
                    String display = userNode.path("name").asText(null);

                    if (username == null) continue;

                    ScanUser u = new ScanUser();
                    u.setScan(scanResult);
                    u.setUsername(username);
                    u.setDisplayName(display);

                    scanUserRepo.save(u);
                }
            }

        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
