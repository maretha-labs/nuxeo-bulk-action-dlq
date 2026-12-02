/*
 * (C) Copyright 2026 Maretha Solutions
 * Licensed under the Apache License, Version 2.0
 */
package io.maretha.bulkdlq.operations;

import java.io.IOException;
import java.util.Map;

import org.nuxeo.ecm.core.api.Blob;
import org.nuxeo.ecm.core.api.Blobs;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Shared JSON serialization helpers for {@code BulkDLQ.*} Automation operations.
 */
final class DlqJsonHelper {

    static final ObjectMapper MAPPER = new ObjectMapper();
    static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {
    };

    private DlqJsonHelper() {
    }

    static Blob jsonBlob(Object payload) throws IOException {
        return Blobs.createJSONBlobFromValue(payload);
    }

    static Map<String, Object> parseMap(String json) throws IOException {
        if (json == null || json.isBlank()) {
            return Map.of();
        }
        return MAPPER.readValue(json, MAP_TYPE);
    }
}
