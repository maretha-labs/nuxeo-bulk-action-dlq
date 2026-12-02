/*
 * (C) Copyright 2026 Maretha Solutions
 * Licensed under the Apache License, Version 2.0
 */
package io.maretha.bulkdlq.logging;

import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.stream.Collectors;

import org.apache.commons.lang3.StringUtils;
import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.LoggerContext;
import org.apache.logging.log4j.core.appender.AbstractAppender;
import org.apache.logging.log4j.core.config.Configuration;
import org.apache.logging.log4j.core.config.Property;
import org.apache.logging.log4j.core.layout.PatternLayout;

/**
 * Lightweight, bounded in-memory Log4j2 ring buffer that captures recent WARN/ERROR log lines
 * related to Bulk Action computations so {@code BulkActionDLQ} documents can attach correlated
 * stack traces without requiring external log infrastructure.
 */
public final class BulkLogCollector {

    public static final String APPENDER_NAME = "BulkActionDlqRingBuffer";
    private static final int MAX_ENTRIES = 1_000;

    private static final Deque<LogEntryRecord> RING = new ArrayDeque<>(MAX_ENTRIES);
    private static volatile boolean installed = false;

    private BulkLogCollector() {
        // Static utility / lifecycle hooks
    }

    public static synchronized void install() {
        if (installed) {
            return;
        }
        try {
            LoggerContext ctx = (LoggerContext) LogManager.getContext(false);
            Configuration config = ctx.getConfiguration();
            if (config.getAppender(APPENDER_NAME) != null) {
                installed = true;
                return;
            }
            RingAppender appender = new RingAppender();
            appender.start();
            config.addAppender(appender);
            config.getRootLogger().addAppender(appender, Level.WARN, null);
            ctx.updateLoggers();
            installed = true;
        } catch (RuntimeException e) {
            // Do not fail bundle activation if non-Log4j2 context is active in tests
        }
    }

    public static synchronized void uninstall() {
        if (!installed) {
            return;
        }
        try {
            LoggerContext ctx = (LoggerContext) LogManager.getContext(false);
            Configuration config = ctx.getConfiguration();
            config.getRootLogger().removeAppender(APPENDER_NAME);
            if (config.getAppender(APPENDER_NAME) != null) {
                config.getAppender(APPENDER_NAME).stop();
            }
            ctx.updateLoggers();
        } catch (RuntimeException ignored) {
            // Ignore shutdown issues
        } finally {
            installed = false;
            synchronized (RING) {
                RING.clear();
            }
        }
    }

    public static String collectForCommand(String commandId, String action, Instant startWindow, Instant endWindow,
            int maxChars) {
        long fromMs = startWindow != null ? startWindow.toEpochMilli() - 5_000L : 0L;
        long toMs = endWindow != null ? endWindow.toEpochMilli() + 10_000L : Long.MAX_VALUE;
        String actionMarker = StringUtils.isNotBlank(action) ? action.toLowerCase() : null;
        String cmdMarker = StringUtils.isNotBlank(commandId) ? commandId : null;

        synchronized (RING) {
            String joined = RING.stream()
                                .filter(e -> e.timestampMs >= fromMs && e.timestampMs <= toMs)
                                .filter(e -> matches(e, cmdMarker, actionMarker))
                                .map(e -> e.formattedLine)
                                .collect(Collectors.joining("\n"));
            if (joined.length() > maxChars) {
                return joined.substring(0, maxChars) + "\n... [log excerpt truncated]";
            }
            return joined;
        }
    }

    private static boolean matches(LogEntryRecord rec, String commandId, String actionLower) {
        if (commandId != null && rec.formattedLine.contains(commandId)) {
            return true;
        }
        if (actionLower != null && rec.loggerLower.contains("bulk") && rec.lineLower.contains(actionLower)) {
            return true;
        }
        return false;
    }

    private static void record(LogEvent event) {
        String loggerName = event.getLoggerName() == null ? "" : event.getLoggerName();
        String msg = event.getMessage() == null ? "" : event.getMessage().getFormattedMessage();
        String loggerLower = loggerName.toLowerCase();
        String msgLower = msg.toLowerCase();
        if (!loggerLower.contains("bulk") && !loggerLower.contains("stream") && !msgLower.contains("bulk")) {
            return;
        }
        StringBuilder sb = new StringBuilder(256);
        sb.append(Instant.ofEpochMilli(event.getTimeMillis()))
          .append(' ')
          .append(event.getLevel())
          .append(" [").append(event.getThreadName()).append("] ")
          .append(loggerName).append(" - ").append(msg);
        Throwable thrown = event.getThrown();
        if (thrown != null) {
            sb.append(" | ").append(thrown.getClass().getName()).append(": ").append(thrown.getMessage());
            StackTraceElement[] frames = thrown.getStackTrace();
            int limit = Math.min(8, frames.length);
            for (int i = 0; i < limit; i++) {
                sb.append("\n    at ").append(frames[i]);
            }
        }
        String formatted = sb.toString();
        LogEntryRecord rec = new LogEntryRecord(event.getTimeMillis(), loggerLower, formatted.toLowerCase(), formatted);
        synchronized (RING) {
            while (RING.size() >= MAX_ENTRIES) {
                RING.pollFirst();
            }
            RING.addLast(rec);
        }
    }

    private record LogEntryRecord(long timestampMs, String loggerLower, String lineLower, String formattedLine) {
    }

    private static final class RingAppender extends AbstractAppender {
        RingAppender() {
            super(APPENDER_NAME, null, PatternLayout.createDefaultLayout(), true, Property.EMPTY_ARRAY);
        }

        @Override
        public void append(LogEvent event) {
            if (event != null && event.getLevel() != null && event.getLevel().isMoreSpecificThan(Level.WARN)) {
                record(event);
            }
        }
    }
}
