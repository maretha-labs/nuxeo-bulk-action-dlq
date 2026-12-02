/*
 * (C) Copyright 2026 Maretha Solutions
 * Licensed under the Apache License, Version 2.0
 */
package io.maretha.bulkdlq.classifier;

import org.nuxeo.common.xmap.annotation.XNode;
import org.nuxeo.common.xmap.annotation.XObject;
import org.nuxeo.runtime.model.Descriptor;

/**
 * Extensible XML descriptor for classifying Bulk Action failures and generating recommended Next Steps.
 */
@XObject("classifier")
public class FailureClassifierDescriptor implements Descriptor {

    @XNode("@id")
    protected String id;

    @XNode("@enabled")
    protected boolean enabled = true;

    @XNode("@priority")
    protected int priority = 100;

    @XNode("@state")
    protected String state;

    @XNode("@action")
    protected String action;

    @XNode("@errorCode")
    protected Integer errorCode;

    @XNode("@messagePattern")
    protected String messagePattern;

    @XNode("category")
    protected String category;

    @XNode("severity")
    protected String severity;

    @XNode("nextSteps")
    protected String nextSteps;

    @Override
    public String getId() {
        return id;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public int getPriority() {
        return priority;
    }

    public String getState() {
        return state;
    }

    public String getAction() {
        return action;
    }

    public Integer getErrorCode() {
        return errorCode;
    }

    public String getMessagePattern() {
        return messagePattern;
    }

    public String getCategory() {
        return category;
    }

    public String getSeverity() {
        return severity;
    }

    public String getNextSteps() {
        return nextSteps;
    }
}
