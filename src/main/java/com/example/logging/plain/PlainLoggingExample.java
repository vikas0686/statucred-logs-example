package com.example.logging.plain;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class PlainLoggingExample {

    private static final Logger log = LoggerFactory.getLogger(PlainLoggingExample.class);

    public static void run() {
        System.out.println("\n===== PLAIN TEXT LOGGING OUTPUT =====\n");

        log.info("Order placed successfully for userId=USR-123, orderId=ORD-456, status=SUCCESS, amount=299.99");
        log.warn("User login failed for userId=USR-789, errorCode=AUTH_FAILED, ipAddress=192.168.1.42, attempts=3");
        log.error("Payment processing failed for userId=USR-123, orderId=ORD-456, errorCode=PAYMENT_DECLINED, gateway=stripe, amount=299.99");
        log.debug("Cache lookup performed for cacheKey=user:USR-123:profile, hit=false, latencyMs=12");
    }
}
