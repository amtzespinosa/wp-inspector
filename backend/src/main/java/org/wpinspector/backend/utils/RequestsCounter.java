package org.wpinspector.backend.utils;

import org.springframework.stereotype.Service;

import java.util.concurrent.atomic.AtomicInteger;

@Service
public class RequestsCounter {

    private static final AtomicInteger REQUESTS = new AtomicInteger(0);

    public static int getRequestsCount() {
        return REQUESTS.get();
    }

    public static void addRequest() {
        REQUESTS.incrementAndGet();
    }

    public static void resetRequestCount() {
        REQUESTS.set(0);
    }
}
