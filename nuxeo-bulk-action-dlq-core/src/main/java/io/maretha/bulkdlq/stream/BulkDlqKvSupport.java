/*
 * (C) Copyright 2026 Maretha Solutions
 * Licensed under the Apache License, Version 2.0
 */
package io.maretha.bulkdlq.stream;

import static io.maretha.bulkdlq.BulkActionDlqConstants.*;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Stream;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.nuxeo.ecm.core.bulk.BulkCodecs;
import org.nuxeo.ecm.core.bulk.BulkService;
import org.nuxeo.ecm.core.bulk.introspection.StreamIntrospectionComputation;
import org.nuxeo.ecm.core.bulk.message.BulkCommand;
import org.nuxeo.runtime.api.Framework;
import org.nuxeo.runtime.kv.KeyValueService;
import org.nuxeo.runtime.kv.KeyValueStore;
import org.nuxeo.runtime.kv.KeyValueStoreProvider;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import io.maretha.bulkdlq.model.CapturedErrorDelta;

/**
 * Encapsulates all {@code bulkDlq} KeyValueStore state: mirrored {@link BulkCommand} snapshots
 * (preserving commands deleted by Nuxeo on ABORT), per-bucket {@link CapturedErrorDelta} buffers,
 * active command heartbeats for the Stall Watchdog, retry lineage pointers, and hourly rate limits.
 */
public final class BulkDlqKvSupport {

    private static final Logger log = LogManager.getLogger(BulkDlqKvSupport.class);
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final TypeReference<List<CapturedErrorDelta>> DELTA_LIST_TYPE = new TypeReference<>() {
    };
    private static final DateTimeFormatter HOUR_BUCKET_FMT = DateTimeFormatter.ofPattern("yyyyMMddHH")
                                                                              .withZone(ZoneOffset.UTC);

    private BulkDlqKvSupport() {
        // Utility
    }

    public static KeyValueStore getKvStore() {
        KeyValueService kvs = Framework.getService(KeyValueService.class);
        return kvs != null ? kvs.getKeyValueStore(DLQ_KV_STORE_NAME) : null;
    }

    public static void saveCommandMirror(String commandId, byte[] avroBytes, int ttlDays) {
        KeyValueStore kv = getKvStore();
        if (kv == null || commandId == null || avroBytes == null) {
            return;
        }
        long ttlSec = Duration.ofDays(Math.max(1, ttlDays)).toSeconds();
        kv.put(KV_CMD_PREFIX + commandId, avroBytes, ttlSec);
    }

    public static byte[] getCommandAvro(String commandId) {
        KeyValueStore kv = getKvStore();
        if (kv != null && commandId != null) {
            byte[] mirrored = kv.get(KV_CMD_PREFIX + commandId);
            if (mirrored != null) {
                return mirrored;
            }
        }
        BulkService bulkService = Framework.getService(BulkService.class);
        if (bulkService != null && commandId != null) {
            BulkCommand cmd = bulkService.getCommand(commandId);
            if (cmd != null) {
                return BulkCodecs.getCommandCodec().encode(cmd);
            }
        }
        return null;
    }

    public static BulkCommand resolveCommand(String commandId) {
        byte[] avro = getCommandAvro(commandId);
        if (avro == null) {
            return null;
        }
        try {
            return BulkCodecs.getCommandCodec().decode(avro);
        } catch (RuntimeException e) {
            log.warn("Failed to decode mirrored BulkCommand for id={}", commandId, e);
            return null;
        }
    }

    public static void appendErrorDelta(String commandId, CapturedErrorDelta delta, int maxDeltas, int ttlDays) {
        KeyValueStore kv = getKvStore();
        if (kv == null || commandId == null || delta == null) {
            return;
        }
        String key = KV_ERR_PREFIX + commandId;
        long ttlSec = Duration.ofDays(Math.max(1, ttlDays)).toSeconds();
        for (int attempt = 0; attempt < 8; attempt++) {
            String expectedJson = kv.getString(key);
            List<CapturedErrorDelta> existing = parseDeltas(commandId, expectedJson);
            if (existing.size() >= maxDeltas) {
                return;
            }
            List<CapturedErrorDelta> updated = new ArrayList<>(existing);
            updated.add(delta);
            try {
                String updatedJson = MAPPER.writeValueAsString(updated);
                if (kv.compareAndSet(key, expectedJson, updatedJson, ttlSec)) {
                    return;
                }
            } catch (IOException e) {
                log.warn("Unable to serialize error deltas for command {}", commandId, e);
                return;
            }
        }
        log.warn("Exceeded CAS retries appending error delta for command {}", commandId);
    }

    public static List<CapturedErrorDelta> getErrorDeltas(String commandId) {
        KeyValueStore kv = getKvStore();
        if (kv == null || commandId == null) {
            return Collections.emptyList();
        }
        return parseDeltas(commandId, kv.getString(KV_ERR_PREFIX + commandId));
    }

    private static List<CapturedErrorDelta> parseDeltas(String commandId, String json) {
        if (json == null || json.isBlank()) {
            return Collections.emptyList();
        }
        try {
            return MAPPER.readValue(json, DELTA_LIST_TYPE);
        } catch (IOException e) {
            log.warn("Unable to parse error deltas for command {}", commandId, e);
            return Collections.emptyList();
        }
    }

    public static void updateHeartbeat(String commandId, long epochMillis, int ttlDays) {
        KeyValueStore kv = getKvStore();
        if (kv == null || commandId == null) {
            return;
        }
        long ttlSec = Duration.ofDays(Math.max(1, ttlDays)).toSeconds();
        kv.put(KV_HB_PREFIX + commandId, epochMillis, ttlSec);
    }

    public static void clearHeartbeat(String commandId) {
        KeyValueStore kv = getKvStore();
        if (kv != null && commandId != null) {
            kv.put(KV_HB_PREFIX + commandId, (String) null);
        }
    }

    public static List<String> listActiveHeartbeatCommandIds() {
        KeyValueStore kv = getKvStore();
        if (!(kv instanceof KeyValueStoreProvider provider)) {
            return Collections.emptyList();
        }
        try (Stream<String> keys = provider.keyStream(KV_HB_PREFIX)) {
            return keys.map(k -> k.substring(KV_HB_PREFIX.length())).toList();
        }
    }

    public static Long getHeartbeatMillis(String commandId) {
        KeyValueStore kv = getKvStore();
        return (kv != null && commandId != null) ? kv.getLong(KV_HB_PREFIX + commandId) : null;
    }

    public static void registerRetryLink(String retryCommandId, String parentDlqDocId, int ttlDays) {
        KeyValueStore kv = getKvStore();
        if (kv == null || retryCommandId == null || parentDlqDocId == null) {
            return;
        }
        long ttlSec = Duration.ofDays(Math.max(1, ttlDays)).toSeconds();
        kv.put(KV_RETRY_PREFIX + retryCommandId, parentDlqDocId, ttlSec);
    }

    public static String getParentDlqIdForRetry(String retryCommandId) {
        KeyValueStore kv = getKvStore();
        return (kv != null && retryCommandId != null) ? kv.getString(KV_RETRY_PREFIX + retryCommandId) : null;
    }

    public static void clearRetryLink(String retryCommandId) {
        KeyValueStore kv = getKvStore();
        if (kv != null && retryCommandId != null) {
            kv.put(KV_RETRY_PREFIX + retryCommandId, (String) null);
        }
    }

    public static void cleanupCompletedCommand(String commandId) {
        KeyValueStore kv = getKvStore();
        if (kv == null || commandId == null) {
            return;
        }
        kv.put(KV_HB_PREFIX + commandId, (String) null);
        kv.put(KV_ERR_PREFIX + commandId, (String) null);
        kv.put(KV_CMD_PREFIX + commandId, (String) null);
    }

    /**
     * Checks and increments per-action hourly circuit breaker. Returns true if capture is allowed.
     */
    public static boolean tryAcquireRateLimit(String action, int maxPerHour) {
        if (maxPerHour <= 0) {
            return true;
        }
        KeyValueStore kv = getKvStore();
        if (kv == null) {
            return true;
        }
        String bucket = HOUR_BUCKET_FMT.format(Instant.now());
        String key = KV_RATE_PREFIX + (action == null ? "unknown" : action) + ":" + bucket;
        long count = kv.addAndGet(key, 1L);
        if (count == 1L) {
            kv.setTTL(key, Duration.ofHours(2).toSeconds());
        }
        return count <= maxPerHour;
    }

    public static String readStreamIntrospectionSnapshot() {
        try {
            KeyValueService kvs = Framework.getService(KeyValueService.class);
            if (kvs == null) {
                return null;
            }
            KeyValueStore intro = kvs.getKeyValueStore(StreamIntrospectionComputation.INTROSPECTION_KV_STORE);
            return intro != null ? intro.getString(StreamIntrospectionComputation.INTROSPECTION_KEY) : null;
        } catch (RuntimeException e) {
            return null;
        }
    }
}
