package com.kickedge.service;

import com.kickedge.domain.Enums;
import com.kickedge.domain.Fixture;
import com.kickedge.repo.FixtureRepository;
import com.kickedge.web.Dto;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Grades the model's frozen pre-match probabilities against real results and
 * publishes the score, so users can see how trustworthy the numbers are.
 */
@Service
public class TrackRecordService {

    private static final int BUCKETS = 10;

    private final FixtureRepository fixtures;
    private final Clock clock;

    public TrackRecordService(FixtureRepository fixtures, Clock clock) {
        this.fixtures = fixtures;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public Dto.TrackRecordView compute() {
        List<Fixture> graded = fixtures.findByStatusAndProbHomeIsNotNull(Enums.FixtureStatus.FINISHED).stream()
                .filter(f -> f.getHomeGoals() != null && f.getAwayGoals() != null
                        && f.getProbDraw() != null && f.getProbAway() != null)
                .toList();
        String explanation = "Brier score: 0 is perfect and 0.667 is a flat one-third guess for every match. "
                + "Skill above 0 means the model beat a forecaster who only knew the historical "
                + "home/draw/away split of this sample. Only predictions frozen before kickoff are graded.";
        int n = graded.size();
        if (n == 0) {
            return new Dto.TrackRecordView(0, 0, 0, 0, 0, 0, List.of(), clock.instant(), explanation);
        }

        double[] freq = new double[3];
        for (Fixture f : graded) {
            freq[outcome(f)]++;
        }
        for (int i = 0; i < 3; i++) {
            freq[i] /= n;
        }

        double brier = 0;
        double base = 0;
        double logLoss = 0;
        int topHits = 0;
        double[] sumP = new double[BUCKETS];
        double[] sumY = new double[BUCKETS];
        int[] cnt = new int[BUCKETS];

        for (Fixture f : graded) {
            double[] p = {f.getProbHome(), f.getProbDraw(), f.getProbAway()};
            int o = outcome(f);
            int top = 0;
            for (int k = 0; k < 3; k++) {
                double y = k == o ? 1.0 : 0.0;
                brier += (p[k] - y) * (p[k] - y);
                base += (freq[k] - y) * (freq[k] - y);
                int b = Math.min(BUCKETS - 1, (int) (p[k] * BUCKETS));
                sumP[b] += p[k];
                sumY[b] += y;
                cnt[b]++;
                if (p[k] > p[top]) {
                    top = k;
                }
            }
            if (top == o) {
                topHits++;
            }
            logLoss += -Math.log(Math.max(1e-9, p[o]));
        }
        brier /= n;
        base /= n;
        logLoss /= n;

        List<Dto.CalibrationBucket> calibration = new ArrayList<>();
        for (int b = 0; b < BUCKETS; b++) {
            if (cnt[b] > 0) {
                calibration.add(new Dto.CalibrationBucket(b / (double) BUCKETS, (b + 1) / (double) BUCKETS,
                        sumP[b] / cnt[b], sumY[b] / cnt[b], cnt[b]));
            }
        }
        double skill = base > 0 ? 1.0 - brier / base : 0.0;
        return new Dto.TrackRecordView(n, brier, base, skill, logLoss, (double) topHits / n,
                calibration, clock.instant(), explanation);
    }

    private static int outcome(Fixture f) {
        if (f.getHomeGoals() > f.getAwayGoals()) {
            return 0;
        }
        return f.getHomeGoals().equals(f.getAwayGoals()) ? 1 : 2;
    }
}
