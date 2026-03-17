package com.example.logging.wrapper;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.event.Level;
import org.slf4j.spi.LoggingEventBuilder;

/**
 * Fluent structured logging wrapper using SLF4J 2.x LoggingEventBuilder.
 *
 * Uses addKeyValue() instead of MDC — key-value pairs are scoped to a single
 * log event with no thread-safety concerns or cleanup needed.
 *
 * Usage:
 *   StructuredLogger.getLogger(MyClass.class)
 *       .info("Order placed")
 *       .data("orderId", "ORD-456")
 *       .data("userId", "USR-123")
 *       .log();
 */
public class StructuredLogger {

    private final Logger logger;

    private StructuredLogger(Logger logger) {
        this.logger = logger;
    }

    public static StructuredLogger getLogger(Class<?> clazz) {
        return new StructuredLogger(LoggerFactory.getLogger(clazz));
    }

    public LogEntry info(String message) {
        return new LogEntry(logger.atInfo(), message);
    }

    public LogEntry warn(String message) {
        return new LogEntry(logger.atWarn(), message);
    }

    public LogEntry error(String message) {
        return new LogEntry(logger.atError(), message);
    }

    public LogEntry debug(String message) {
        return new LogEntry(logger.atDebug(), message);
    }

    public static class LogEntry {
        private final LoggingEventBuilder builder;
        private final String message;

        LogEntry(LoggingEventBuilder builder, String message) {
            this.builder = builder;
            this.message = message;
        }

        public LogEntry data(String key, Object value) {
            builder.addKeyValue(key, value);
            return this;
        }

        public void log() {
            builder.log(message);
        }
    }
}
