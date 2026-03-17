package com.example.logging.structured;

import com.example.logging.wrapper.StructuredLogger;

public class StructuredLoggingExample {

    private static final StructuredLogger log = StructuredLogger.getLogger(StructuredLoggingExample.class);

    public static void run() {
        System.out.println("\n===== STRUCTURED LOGGING OUTPUT (JSON) =====\n");

        log.info("Order placed successfully")
                .data("userId", "USR-123").data("orderId", "ORD-456")
                .data("status", "SUCCESS").data("amount", 299.99).log();

        log.warn("User login failed")
                .data("userId", "USR-789").data("errorCode", "AUTH_FAILED")
                .data("ipAddress", "192.168.1.42").data("attempts", 3).log();

        log.error("Payment processing failed")
                .data("userId", "USR-123").data("orderId", "ORD-456")
                .data("errorCode", "PAYMENT_DECLINED").data("gateway", "stripe")
                .data("amount", 299.99).log();

        log.debug("Cache lookup performed")
                .data("cacheKey", "user:USR-123:profile").data("hit", false)
                .data("latencyMs", 12).log();
    }
}
