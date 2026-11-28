package com.kickedge.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Freezes the model's 1X2 view of each match shortly before kickoff, so the
 * public track record grades predictions that were genuinely made in advance.
 */
@Component
public class PredictionSnapshotJob {

    private static final Logger log = LoggerFactory.getLogger(PredictionSnapshotJob.class);
    private final FixtureService fixtures;

    public PredictionSnapshotJob(FixtureService fixtures) {
        this.fixtures = fixtures;
    }

    @Scheduled(initialDelayString = "PT1M", fixedDelayString = "PT30M")
    public void run() {
        try {
            int n = fixtures.refreshSnapshots();
            if (n > 0) {
                log.info("Refreshed {} prediction snapshots", n);
            }
        } catch (RuntimeException e) {
            log.warn("Snapshot refresh failed", e);
        }
    }
}
