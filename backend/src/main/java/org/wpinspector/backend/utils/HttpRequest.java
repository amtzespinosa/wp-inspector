package org.wpinspector.backend.utils;

import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

@Service
public class HttpRequest {

    // GET
    public static HttpURLConnection getRequest(String baseUrl) throws IOException {
        return buildRequest(baseUrl, null, "GET", null);
    }

    public static HttpURLConnection getRequest(String baseUrl, String requestPath) throws IOException {
        return buildRequest(baseUrl, requestPath, "GET", null);
    }


    // POST
    public static HttpURLConnection postRequest(String baseUrl, String payload) throws IOException {
        return buildRequest(baseUrl, null, "POST", payload, "text/xml; charset=UTF-8");
    }

    public static HttpURLConnection postForm(String baseUrl, String payload) throws IOException {
        return buildRequest(baseUrl, null, "POST", payload, "application/x-www-form-urlencoded");
    }

    public static HttpURLConnection postForm(String baseUrl, String requestPath, String payload) throws IOException {
        return buildRequest(baseUrl, requestPath, "POST", payload, "application/x-www-form-urlencoded");
    }

    // HEAD
    public static HttpURLConnection headRequest(String baseUrl) throws IOException {
        return buildRequest(baseUrl, null, "HEAD", null);
    }

    public static HttpURLConnection headRequest(String baseUrl, String requestPath) throws IOException {
        return buildRequest(baseUrl, requestPath, "HEAD", null);
    }


    // Read Response
    public static String readResponse(HttpURLConnection connection) throws IOException {
        try (BufferedReader reader =
                     new BufferedReader(new InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8))) {

            StringBuilder response = new StringBuilder();
            String line;

            while ((line = reader.readLine()) != null) {
                response.append(line).append("\n");
            }

            return response.toString().trim();
        }
    }


    // Response Code Check
    public static boolean requestResponseCodeOk(HttpURLConnection connection) throws IOException {
        return connection.getResponseCode() == HttpURLConnection.HTTP_OK;
    }


    // Internal Builder
    private static HttpURLConnection buildRequest(
            String baseUrl,
            String path,
            String method,
            String payload
    ) throws IOException {
        return buildRequest(baseUrl, path, method, payload, null);
    }

    private static HttpURLConnection buildRequest(
            String baseUrl,
            String path,
            String method,
            String payload,
            String contentType
    ) throws IOException {

        String fullUrl;
        if (path == null) {
            fullUrl = baseUrl;
        } else {
            boolean baseEndsWithSlash = baseUrl.endsWith("/");
            boolean pathStartsWithSlash = path.startsWith("/");
            if (baseEndsWithSlash && pathStartsWithSlash) {
                fullUrl = baseUrl + path.substring(1);
            } else if (!baseEndsWithSlash && !pathStartsWithSlash) {
                fullUrl = baseUrl + "/" + path;
            } else {
                fullUrl = baseUrl + path;
            }
        }

        URL url = new URL(fullUrl);
        HttpURLConnection connection = (HttpURLConnection) url.openConnection();
        connection.setRequestMethod(method);

        String userAgent = UserAgentRotation.getNextUserAgent();
        setHeaders(connection, baseUrl, userAgent);

        if ("POST".equals(method) && payload != null) {
            connection.setDoOutput(true);
            byte[] bytes = payload.getBytes(StandardCharsets.UTF_8);

            String resolvedContentType =
                    (contentType == null || contentType.isBlank())
                            ? "text/xml; charset=UTF-8"
                            : contentType;
            connection.setRequestProperty("Content-Type", resolvedContentType);
            connection.setRequestProperty("Content-Length", String.valueOf(bytes.length));

            try (OutputStream os = connection.getOutputStream()) {
                os.write(bytes);
                os.flush();
            }
        }

        RequestsCounter.addRequest();
        return connection;
    }

    // Default Headers
    private static void setHeaders(HttpURLConnection connection, String baseUrl, String userAgent) {
        connection.setRequestProperty("User-Agent", userAgent);
        connection.setRequestProperty("Connection", "keep-alive");
        connection.setRequestProperty("Referer", baseUrl);
    }

    /**
     * Reads up to `maxChars` characters from the response body.
     * Useful for large files or heuristics without fetching the full content.
     */
    public static String readPartial(HttpURLConnection connection, int maxChars) throws IOException {
        StringBuilder response = new StringBuilder();
        try (BufferedReader reader =
                     new BufferedReader(new InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8))) {

            int charsRead = 0;
            int c;
            while ((c = reader.read()) != -1 && charsRead < maxChars) {
                response.append((char) c);
                charsRead++;
            }
        }
        return response.toString();
    }

    /**
     * Reads the full body from an HttpURLConnection (both success & error streams).
     */
    public static String readBody(HttpURLConnection connection) throws IOException {
        StringBuilder response = new StringBuilder();

        // Try normal input stream first
        try (BufferedReader reader =
                     new BufferedReader(new InputStreamReader(
                             connection.getInputStream(),
                             StandardCharsets.UTF_8
                     ))) {

            String line;
            while ((line = reader.readLine()) != null) {
                response.append(line).append("\n");
            }

        } catch (IOException ex) {
            // If failed, read error stream (common for 403/404)
            InputStreamReader errStream = null;
            try {
                if (connection.getErrorStream() != null) {
                    errStream = new InputStreamReader(connection.getErrorStream(), StandardCharsets.UTF_8);
                    BufferedReader reader = new BufferedReader(errStream);

                    String line;
                    while ((line = reader.readLine()) != null) {
                        response.append(line).append("\n");
                    }
                }
            } catch (Exception ignored) {
            }
        }

        return response.toString().trim();
    }

}
