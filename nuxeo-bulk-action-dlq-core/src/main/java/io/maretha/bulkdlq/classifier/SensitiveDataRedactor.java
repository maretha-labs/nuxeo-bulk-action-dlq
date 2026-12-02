/*
 * (C) Copyright 2026 Maretha Solutions
 * Licensed under the Apache License, Version 2.0
 */
package io.maretha.bulkdlq.classifier;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

import io.maretha.bulkdlq.config.BulkDlqConfigDefaults;

/**
 * Redacts secrets/credentials in BulkCommand parameter maps, result maps, and free-text logs.
 */
public final class SensitiveDataRedactor {

    public static final String REDACTED = "***REDACTED***";

    private static final Pattern INLINE_SECRET_PATTERN = Pattern.compile(
            "(?i)(Bearer\\s+[A-Za-z0-9._~+/=-]{8,}|(?:password|passwd|secret|token|apikey|api_key)\\s*[=:]\\s*[^\\s,;\"'&]+)");

    private final Pattern keyPattern;

    public SensitiveDataRedactor(String regex) {
        this.keyPattern = compileSafe(regex);
    }

    private static Pattern compileSafe(String regex) {
        String effective = (regex == null || regex.isBlank()) ? BulkDlqConfigDefaults.DEFAULT_REDACT_KEY_PATTERNS
                : regex;
        try {
            return Pattern.compile(effective);
        } catch (PatternSyntaxException e) {
            return Pattern.compile(BulkDlqConfigDefaults.DEFAULT_REDACT_KEY_PATTERNS);
        }
    }

    public RedactionResult<Map<String, Object>> redactMap(Map<String, ?> input) {
        if (input == null || input.isEmpty()) {
            return new RedactionResult<>(Map.of(), false);
        }
        AtomicBoolean changed = new AtomicBoolean(false);
        Map<String, Object> out = redactMapInternal(input, changed);
        return new RedactionResult<>(out, changed.get());
    }

    private Map<String, Object> redactMapInternal(Map<?, ?> input, AtomicBoolean changed) {
        Map<String, Object> out = new LinkedHashMap<>();
        for (Map.Entry<?, ?> entry : input.entrySet()) {
            String key = entry.getKey() == null ? "null" : entry.getKey().toString();
            Object val = entry.getValue();
            if (keyPattern.matcher(key).matches()) {
                out.put(key, REDACTED);
                changed.set(true);
            } else {
                out.put(key, redactValue(val, changed));
            }
        }
        return out;
    }

    private Object redactValue(Object val, AtomicBoolean changed) {
        if (val == null) {
            return null;
        }
        if (val instanceof Map<?, ?> m) {
            return redactMapInternal(m, changed);
        }
        if (val instanceof List<?> list) {
            List<Object> copy = new ArrayList<>(list.size());
            for (Object item : list) {
                copy.add(redactValue(item, changed));
            }
            return copy;
        }
        if (val instanceof String s) {
            String scrubbed = redactText(s);
            if (!scrubbed.equals(s)) {
                changed.set(true);
            }
            return scrubbed;
        }
        return val;
    }

    public String redactText(String text) {
        if (text == null || text.isEmpty()) {
            return text;
        }
        return INLINE_SECRET_PATTERN.matcher(text).replaceAll(REDACTED);
    }

    public record RedactionResult<T>(T value, boolean redacted) {
    }
}
