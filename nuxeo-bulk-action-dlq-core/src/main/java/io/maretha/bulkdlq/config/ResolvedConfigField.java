/*
 * (C) Copyright 2026 Maretha Solutions
 * Licensed under the Apache License, Version 2.0
 */
package io.maretha.bulkdlq.config;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Resolution metadata for a single BulkActionDLQ configuration field, exposing both sources
 * and whether a conflict exists between nuxeo.conf and the BulkActionDLQConfig document.
 */
public final class ResolvedConfigField<T> {

    public static final String SOURCE_CONF = "conf";
    public static final String SOURCE_DOCUMENT = "document";
    public static final String SOURCE_DEFAULT = "default";

    private final String key;
    private final String xpath;
    private final String confKey;
    private final T documentValue;
    private final T confValue;
    private final T defaultValue;
    private final T effectiveValue;
    private final String effectiveSource;
    private final boolean hasConflict;

    public ResolvedConfigField(String key, String xpath, String confKey, T documentValue, T confValue, T defaultValue,
            T effectiveValue, String effectiveSource, boolean hasConflict) {
        this.key = key;
        this.xpath = xpath;
        this.confKey = confKey;
        this.documentValue = documentValue;
        this.confValue = confValue;
        this.defaultValue = defaultValue;
        this.effectiveValue = effectiveValue;
        this.effectiveSource = effectiveSource;
        this.hasConflict = hasConflict;
    }

    public static <T> ResolvedConfigField<T> resolve(String key, String xpath, String confKey, T documentValue,
            T confValue, T defaultValue, ConfigPrecedence precedence) {
        boolean hasConf = confValue != null;
        boolean hasDoc = documentValue != null;
        boolean conflict = hasConf && hasDoc && !Objects.equals(confValue, documentValue);

        T effective;
        String source;
        if (precedence == ConfigPrecedence.DOCUMENT) {
            if (hasDoc) {
                effective = documentValue;
                source = SOURCE_DOCUMENT;
            } else if (hasConf) {
                effective = confValue;
                source = SOURCE_CONF;
            } else {
                effective = defaultValue;
                source = SOURCE_DEFAULT;
            }
        } else {
            if (hasConf) {
                effective = confValue;
                source = SOURCE_CONF;
            } else if (hasDoc) {
                effective = documentValue;
                source = SOURCE_DOCUMENT;
            } else {
                effective = defaultValue;
                source = SOURCE_DEFAULT;
            }
        }
        return new ResolvedConfigField<>(key, xpath, confKey, documentValue, confValue, defaultValue, effective, source,
                conflict);
    }

    public String getKey() {
        return key;
    }

    public String getXpath() {
        return xpath;
    }

    public String getConfKey() {
        return confKey;
    }

    public T getDocumentValue() {
        return documentValue;
    }

    public T getConfValue() {
        return confValue;
    }

    public T getDefaultValue() {
        return defaultValue;
    }

    public T getEffectiveValue() {
        return effectiveValue;
    }

    public String getEffectiveSource() {
        return effectiveSource;
    }

    public boolean hasConflict() {
        return hasConflict;
    }

    public Map<String, Object> toMap() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("key", key);
        map.put("xpath", xpath);
        map.put("confKey", confKey);
        map.put("documentValue", documentValue);
        map.put("confValue", confValue);
        map.put("defaultValue", defaultValue);
        map.put("effectiveValue", effectiveValue);
        map.put("effectiveSource", effectiveSource);
        map.put("hasConflict", hasConflict);
        return map;
    }
}
