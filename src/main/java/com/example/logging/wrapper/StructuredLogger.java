package com.example.logging.wrapper;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.slf4j.event.Level;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Fluent structured logging wrapper around SLF4J.
 * Collects key-value pairs via MDC so they appear as top-level JSON fields
 * when using Log4j2's JsonTemplateLayout with MDC resolver.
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
        return new LogEntry(logger, Level.INFO, message);
    }

    public LogEntry warn(String message) {
        return new LogEntry(logger, Level.WARN, message);
    }

    public LogEntry error(String message) {
        return new LogEntry(logger, Level.ERROR, message);
    }

    public LogEntry debug(String message) {
        return new LogEntry(logger, Level.DEBUG, message);
    }

    public static class LogEntry {
        private final Logger logger;
        private final Level level;
        private final String message;
        private final Map<String, String> fields = new LinkedHashMap<>();

        LogEntry(Logger logger, Level level, String message) {
            this.logger = logger;
            this.level = level;
            this.message = message;
        }

        public LogEntry data(String key, Object value) {
            fields.put(key, String.valueOf(value));
            return this;
        }

        public void log() {
            fields.forEach(MDC::put);
            try {
                switch (level) {
                    case INFO  -> logger.info(message);
                    case WARN  -> logger.warn(message);
                    case ERROR -> logger.error(message);
                    case DEBUG -> logger.debug(message);
                    default    -> logger.info(message);
                }
            } finally {
                fields.keySet().forEach(MDC::remove);
            }
        }
    }
}
