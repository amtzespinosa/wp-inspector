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
public class PhpInfoService {

    private final ScanResultRepository resultRepo;

    public void check(ScanResult scanResult) {
        String urlStr = ScanUrl.resolve(scanResult);
        String phpInfoPath = "php-info.php";
        String phpInfoAltPath = "phpinfo.php";

        try {
            HttpURLConnection connection = HttpRequest.getRequest(urlStr, phpInfoPath);
            if (HttpRequest.requestResponseCodeOk(connection)) {
                scanResult.setPhpInfo(urlStr + phpInfoPath);
                resultRepo.save(scanResult);
                connection.disconnect();
                return;
            }
            connection.disconnect();

            HttpURLConnection altConnection = HttpRequest.getRequest(urlStr, phpInfoAltPath);
            if (HttpRequest.requestResponseCodeOk(altConnection)) {
                scanResult.setPhpInfo(urlStr + phpInfoAltPath);
            } else {
                scanResult.setPhpInfo(null);
            }
            resultRepo.save(scanResult);
            altConnection.disconnect();
        } catch (IOException e) {
            scanResult.setPhpInfo(null);
            resultRepo.save(scanResult);
        }
    }

}

