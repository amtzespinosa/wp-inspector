package org.wpinspector.backend.service.scanner.modules;

import lombok.RequiredArgsConstructor;
import org.wpinspector.backend.entity.ScanResult;
import org.wpinspector.backend.repository.ScanResultRepository;
import org.wpinspector.backend.service.ScanLogService;
import org.wpinspector.backend.utils.HttpRequest;
import org.wpinspector.backend.utils.ScanUrl;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.net.HttpURLConnection;

@Service
@RequiredArgsConstructor
public class XmlRpcService {

    private final ScanResultRepository resultRepo;
    private final ScanLogService scanLogService;

    // TODO: Check if system.multicall and if vulnerable

    /**
     * Checks if XML-RPC is accessible and accepts payloads.
     */
    public void check(ScanResult scanResult) {
        String urlStr = ScanUrl.resolve(scanResult);
        String xmlrpcPath = "xmlrpc.php";
        String xmlrpcUrl = urlStr + xmlrpcPath;

        try {
            HttpURLConnection connection = HttpRequest.postRequest(
                    urlStr + xmlrpcPath,
                    "<methodCall><methodName>system.listMethods</methodName></methodCall>"
            );
            String response = HttpRequest.readResponse(connection);
            int code = connection.getResponseCode();

            boolean enabled = false;
            boolean multicallEnabled = false;
            if (code == HttpURLConnection.HTTP_OK) {
                String lower = response.toLowerCase();
                enabled = lower.contains("methodresponse")
                        || lower.contains("system.listmethods")
                        || lower.contains("wp.");
                multicallEnabled = lower.contains("system.multicall");
            } else if (code == HttpURLConnection.HTTP_FORBIDDEN
                    || code == HttpURLConnection.HTTP_UNAUTHORIZED
                    || code == HttpURLConnection.HTTP_BAD_METHOD) {
                enabled = true;
            }

            scanResult.setXmlrpcEnabled(enabled);
            scanResult.setXmlrpcUrl(enabled ? xmlrpcUrl : null);
            scanResult.setXmlrpcMulticallEnabled(enabled && multicallEnabled);
            if (enabled) {
                scanLogService.info(scanResult, "XML-RPC endpoint responded (" + code + ").");
                if (multicallEnabled) {
                    scanLogService.warn(scanResult, "XML-RPC system.multicall appears enabled.");
                }
            } else {
                scanLogService.warn(scanResult, "XML-RPC endpoint did not respond as expected (" + code + ").");
            }

            resultRepo.save(scanResult);
            connection.disconnect();
        } catch (IOException e) {
            scanResult.setXmlrpcEnabled(false);
            scanResult.setXmlrpcUrl(null);
            scanResult.setXmlrpcMulticallEnabled(false);
            resultRepo.save(scanResult);
            scanLogService.error(scanResult, "XML-RPC check failed: " + e.getMessage());
        }
    }

}

