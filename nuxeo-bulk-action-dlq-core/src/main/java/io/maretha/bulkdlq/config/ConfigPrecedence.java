/*
 * (C) Copyright 2026 Maretha Solutions
 * Licensed under the Apache License, Version 2.0
 */
package io.maretha.bulkdlq.config;

/**
 * Declares which configuration source wins when nuxeo.conf and the BulkActionDLQConfig document differ.
 * Always read exclusively from nuxeo.conf ({@code nuxeo.bulk.dlq.config.precedence}).
 */
public enum ConfigPrecedence {
    /** Default: explicit nuxeo.conf properties win over BulkActionDLQConfig document values. */
    CONF("conf"),
    /** Document wins: non-null BulkActionDLQConfig document properties win over nuxeo.conf values. */
    DOCUMENT("document");

    private final String value;

    ConfigPrecedence(String value) {
        this.value = value;
    }

    public String getValue() {
        return value;
    }

    public static ConfigPrecedence fromString(String raw) {
        if (raw == null || raw.isBlank()) {
            return CONF;
        }
        return "document".equalsIgnoreCase(raw.trim()) ? DOCUMENT : CONF;
    }
}
