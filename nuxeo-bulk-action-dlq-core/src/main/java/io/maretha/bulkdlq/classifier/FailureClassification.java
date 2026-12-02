/*
 * (C) Copyright 2026 Maretha Solutions
 * Licensed under the Apache License, Version 2.0
 */
package io.maretha.bulkdlq.classifier;

/**
 * Automated classification result driving UI badges, alerting severity, and actionable Next Steps.
 */
public record FailureClassification(
        String failureCategory,
        String severity,
        String recommendedNextSteps,
        String errorSignature) {
}
