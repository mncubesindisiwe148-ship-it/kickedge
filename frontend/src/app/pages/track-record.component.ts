import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { Api, TrackRecord } from '../core/api';
import { FORMAT_PIPES } from '../core/fmt';

@Component({
  selector: 'ke-track-record',
  imports: [...FORMAT_PIPES],
  template: `
    <div class="stack">
      <div>
        <h1>Model track record</h1>
        <p class="muted">
          Every prediction is frozen before kickoff and graded against the real result. If the model is not
          accurate, this page will show it.
        </p>
      </div>

      @if (error()) { <div class="alert error">Could not load the track record.</div> }

      @if (t(); as r) {
        @if (r.sample === 0) {
          <div class="card"><p class="muted">No graded predictions yet. Scores appear here once matches that were predicted in advance have finished.</p></div>
        } @else {
          <div class="grid four">
            <div class="card stat"><div class="v mono">{{ r.sample }}</div><div class="l">Matches graded</div></div>
            <div class="card stat"><div class="v mono">{{ r.brierScore.toFixed(3) }}</div><div class="l">Brier score (lower is better)</div></div>
            <div class="card stat"><div class="v mono" [class.pos]="r.skillScore > 0" [class.neg]="r.skillScore < 0">{{ r.skillScore | spct }}</div><div class="l">Skill vs. a naive forecaster</div></div>
            <div class="card stat"><div class="v mono">{{ r.topPickAccuracy | pct:0 }}</div><div class="l">Top pick correct</div></div>
          </div>

          <div class="card stack">
            <h2>Calibration</h2>
            <p class="muted small">When the model says 30%, it should happen about 30% of the time. Points on the diagonal mean honest probabilities.</p>
            <svg viewBox="0 0 220 220" role="img" aria-label="Calibration chart of predicted versus observed frequency" class="cal">
              <rect x="30" y="10" width="180" height="180" fill="none" stroke="var(--line)"/>
              <line x1="30" y1="190" x2="210" y2="10" stroke="var(--muted)" stroke-dasharray="4 4"/>
              @for (p of points(); track $index) {
                <circle [attr.cx]="p.x" [attr.cy]="p.y" [attr.r]="p.r" fill="var(--accent)" fill-opacity=".75"/>
              }
              <text x="120" y="212" fill="var(--muted)" font-size="9" text-anchor="middle">Predicted probability</text>
              <text x="10" y="100" fill="var(--muted)" font-size="9" text-anchor="middle" transform="rotate(-90 10 100)">Observed frequency</text>
              <text x="30" y="201" fill="var(--muted)" font-size="8" text-anchor="middle">0</text>
              <text x="210" y="201" fill="var(--muted)" font-size="8" text-anchor="middle">1</text>
            </svg>
            <p class="muted small">Dot size reflects how many predictions fall in each band. Small samples wobble, so read this with caution until the sample is large.</p>
          </div>
        }
        <p class="muted small">{{ r.explanation }}</p>
      }
    </div>
  `,
  styles: [`.small { font-size: .82rem; } .cal { width: min(100%, 380px); height: auto; }`],
})
export class TrackRecordComponent implements OnInit {
  private api = inject(Api);
  readonly t = signal<TrackRecord | null>(null);
  readonly error = signal(false);

  readonly points = computed(() => {
    const r = this.t();
    if (!r) { return []; }
    const max = Math.max(1, ...r.calibration.map((c) => c.count));
    return r.calibration.map((c) => ({
      x: 30 + c.meanPredicted * 180,
      y: 190 - c.observedFrequency * 180,
      r: 3 + 6 * Math.sqrt(c.count / max),
    }));
  });

  ngOnInit(): void {
    this.api.trackRecord().subscribe({ next: (r) => this.t.set(r), error: () => this.error.set(true) });
  }
}
