package org.wpinspector.backend.utils;

import org.wpinspector.backend.entity.ScanResult;

public final class ScanUrl {

    private ScanUrl() {}

    public static String resolve(ScanResult scanResult) {
        if (scanResult == null) {
            return "";
        }
        String url = scanResult.getUrl();
        if (url == null) {
            return "";
        }
        url = NormalizeURL.normalize(url);
        if (!url.endsWith("/")) {
            url += "/";
        }
        return url;
    }
}
