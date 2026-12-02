/*
 * (C) Copyright 2026 Maretha Solutions
 * Licensed under the Apache License, Version 2.0
 */
package io.maretha.bulkdlq;

import static io.maretha.bulkdlq.BulkActionDlqConstants.*;
import static io.maretha.bulkdlq.config.BulkDlqConfigDefaults.*;
import static org.junit.Assert.*;

import java.util.List;
import java.util.Map;

import javax.inject.Inject;

import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.nuxeo.ecm.core.api.CoreSession;
import org.nuxeo.ecm.core.api.DocumentModel;
import org.nuxeo.ecm.core.api.DocumentModelList;
import org.nuxeo.ecm.core.test.CoreFeature;
import org.nuxeo.runtime.api.Framework;
import org.nuxeo.runtime.test.runner.Deploy;
import org.nuxeo.runtime.test.runner.Features;
import org.nuxeo.runtime.test.runner.FeaturesRunner;

import io.maretha.bulkdlq.config.BulkActionDlqConfigService;
import io.maretha.bulkdlq.config.ConfigPrecedence;
import io.maretha.bulkdlq.config.EffectiveDlqConfig;
import io.maretha.bulkdlq.config.ResolvedConfigField;

@RunWith(FeaturesRunner.class)
@Features(CoreFeature.class)
@Deploy("io.maretha.bulkdlq.core")
public class TestBulkDlqConfigService {

    @Inject
    protected CoreSession session;

    @Inject
    protected BulkActionDlqConfigService configService;

    @After
    public void cleanupConf() {
        Framework.getProperties().remove(CONF_PRECEDENCE);
        Framework.getProperties().remove(CONF_CAPTURE_ABORTED);
        Framework.getProperties().remove(CONF_STALL_THRESHOLD_MINUTES);
        Framework.getProperties().remove(CONF_STORAGE_MODE);
        Framework.getProperties().remove(CONF_EXCLUDED_ACTIONS);
        configService.invalidateCache();
    }

    @Test
    public void testConfigDocumentIsHiddenFromNavigationAndSearch() {
        DocumentModel configDoc = configService.getOrCreateConfigDocument(session);
        assertNotNull(configDoc);
        assertEquals(DOCTYPE_DLQ_CONFIG, configDoc.getType());
        assertEquals(DLQ_CONFIG_PATH, configDoc.getPathAsString());
        assertTrue("Config doc must have HiddenInNavigation facet", configDoc.hasFacet("HiddenInNavigation"));
        assertTrue("Config doc must have HiddenInCreation facet", configDoc.hasFacet("HiddenInCreation"));

        // Standard Nuxeo search excludes HiddenInNavigation documents
        DocumentModelList visibleDocs = session.query(
                "SELECT * FROM Document WHERE ecm:mixinType != 'HiddenInNavigation' AND ecm:isTrashed = 0");
        for (DocumentModel d : visibleDocs) {
            assertNotEquals("BulkActionDLQConfig must never appear in standard search results",
                    DOCTYPE_DLQ_CONFIG, d.getType());
        }
    }

    @Test
    public void testThreeLayerPrecedenceConfWinsByDefaultAndDocumentWinsWhenConfigured() {
        // 1. Out-of-the-box: built-in default applies
        EffectiveDlqConfig initial = configService.getEffectiveConfig(session);
        assertEquals(ConfigPrecedence.CONF, initial.getPrecedence());
        assertTrue(initial.isCaptureAborted());
        assertEquals(30, initial.getStallThresholdMinutes());
        assertEquals(ResolvedConfigField.SOURCE_DEFAULT, initial.getField(KEY_CAPTURE_ABORTED).getEffectiveSource());

        // 2. Save document overrides (no nuxeo.conf set) -> document takes effect immediately
        EffectiveDlqConfig docOnly = configService.saveConfig(session, Map.of(
                KEY_CAPTURE_ABORTED, false,
                KEY_STALL_THRESHOLD_MINUTES, 15,
                KEY_STORAGE_MODE, STORAGE_BLOB,
                KEY_EXCLUDED_ACTIONS, List.of("idle", "customNoisy")));
        assertFalse(docOnly.isCaptureAborted());
        assertEquals(15, docOnly.getStallThresholdMinutes());
        assertEquals(STORAGE_BLOB, docOnly.getStorageMode());
        assertEquals(List.of("idle", "customNoisy"), docOnly.getExcludedActions());
        assertEquals(ResolvedConfigField.SOURCE_DOCUMENT, docOnly.getField(KEY_CAPTURE_ABORTED).getEffectiveSource());
        assertFalse(docOnly.getField(KEY_CAPTURE_ABORTED).hasConflict());

        // 3. Pin conflicting values in nuxeo.conf while precedence=conf (default) -> CONF WINS!
        Framework.getProperties().setProperty(CONF_CAPTURE_ABORTED, "true");
        Framework.getProperties().setProperty(CONF_STALL_THRESHOLD_MINUTES, "45");
        configService.invalidateCache();

        EffectiveDlqConfig confWins = configService.getEffectiveConfig(session);
        assertEquals(ConfigPrecedence.CONF, confWins.getPrecedence());
        assertTrue("nuxeo.conf must win on conflict by default", confWins.isCaptureAborted());
        assertEquals(45, confWins.getStallThresholdMinutes());
        assertEquals(ResolvedConfigField.SOURCE_CONF, confWins.getField(KEY_CAPTURE_ABORTED).getEffectiveSource());
        assertTrue("Conflict flag must be reported to UI", confWins.getField(KEY_CAPTURE_ABORTED).hasConflict());
        assertEquals(Boolean.FALSE, confWins.getField(KEY_CAPTURE_ABORTED).getDocumentValue());
        assertEquals(Boolean.TRUE, confWins.getField(KEY_CAPTURE_ABORTED).getConfValue());
        // Unpinned field still comes from document!
        assertEquals(STORAGE_BLOB, confWins.getStorageMode());
        assertEquals(ResolvedConfigField.SOURCE_DOCUMENT, confWins.getField(KEY_STORAGE_MODE).getEffectiveSource());

        // 4. Switch precedence=document in nuxeo.conf -> DOCUMENT WINS!
        Framework.getProperties().setProperty(CONF_PRECEDENCE, "document");
        configService.invalidateCache();

        EffectiveDlqConfig docWins = configService.getEffectiveConfig(session);
        assertEquals(ConfigPrecedence.DOCUMENT, docWins.getPrecedence());
        assertFalse("BulkActionDLQConfig document must win when precedence=document", docWins.isCaptureAborted());
        assertEquals(15, docWins.getStallThresholdMinutes());
        assertEquals(ResolvedConfigField.SOURCE_DOCUMENT, docWins.getField(KEY_CAPTURE_ABORTED).getEffectiveSource());
        assertTrue(docWins.getField(KEY_CAPTURE_ABORTED).hasConflict());

        // 5. Reset document key -> falls back cleanly to nuxeo.conf!
        EffectiveDlqConfig afterReset = configService.resetConfig(session, List.of(KEY_CAPTURE_ABORTED));
        assertTrue("After clearing doc value, falls back to nuxeo.conf", afterReset.isCaptureAborted());
        assertEquals(ResolvedConfigField.SOURCE_CONF, afterReset.getField(KEY_CAPTURE_ABORTED).getEffectiveSource());
        assertFalse(afterReset.getField(KEY_CAPTURE_ABORTED).hasConflict());
    }
}
