package org.wpinspector.backend.service.scanner.modules;

import lombok.RequiredArgsConstructor;
import org.wpinspector.backend.entity.ScanResult;
import org.wpinspector.backend.repository.ScanResultRepository;
import org.wpinspector.backend.utils.HttpRequest;
import org.wpinspector.backend.utils.ScanUrl;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

@Service
@RequiredArgsConstructor
public class UserRegistrationService {

    private final ScanResultRepository resultRepo;

    public void check(ScanResult scanResult) {

        String urlStr = ScanUrl.resolve(scanResult);
        String registrationPath = "wp-login.php?action=register";

        try {
            HttpURLConnection connection = HttpRequest.getRequest(urlStr, registrationPath);

            // Read response body
            StringBuilder body = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    body.append(line).append("\n");
                }
            }

            String response = body.toString().toLowerCase();

            // Check for disabled redirect or message
            if (response.contains("registration=disabled") || response.contains("registration is disabled")) {
                scanResult.setUserRegistrationEnabled(false);
                scanResult.setUserRegistration("User registration disabled.");
            }
            // Check for the actual registration form
            else if (response.contains("register") && response.contains("user_login")) {
                scanResult.setUserRegistrationEnabled(true);
                scanResult.setUserRegistration(urlStr + registrationPath);
            } else {
                scanResult.setUserRegistrationEnabled(false);
                scanResult.setUserRegistration("User registration not available.");
            }

            resultRepo.save(scanResult);
            connection.disconnect();

        } catch (IOException e) {
            scanResult.setUserRegistrationEnabled(false);
            scanResult.setUserRegistration("Error: " + e.getMessage());
            resultRepo.save(scanResult);
        }
    }
}

