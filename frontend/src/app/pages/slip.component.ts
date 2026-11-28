import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { Api, SlipResponse } from '../core/api';
import { AuthService } from '../core/auth.service';
import { FORMAT_PIPES } from '../core/fmt';
import { errorText } from '../core/http.interceptor';
import { SlipStore } from '../core/slip.store';

@Component({
  selector: 'ke-slip',
  imports: [FormsModule, RouterLink, ...FORMAT_PIPES],
  template: `
    <div class="stack">
      <div>
        <h1>Accumulator lab</h1>
        <p class="muted">
          Stack legs from the analyzer and see what the combined bet is really worth, and which leg is dragging it down.
        </p>
      </div>

      @if (slip.legs().length === 0) {
        <div class="card">
          <p>Your slip is empty. Add selections with the <strong>+ Slip</strong> button on the <a routerLink="/analyze">analyzer</a>, or add one by hand below.</p>
        </div>
      } @else {
        <div class="card scroll-x">
          <table>
            <thead><tr><th>#</th><th>Selection</th><th>Odds</th><th>Model chance</th><th>Leg EV</th><th></th></tr></thead>
            <tbody>
              @for (l of slip.legs(); track $index) {
                <tr [class.weak]="result()?.weakestLeg === $index">
                  <td>{{ $index + 1 }}</td>
                  <td>{{ l.label }}
                    @if (result()?.weakestLeg === $index) { <span class="pill lean">weakest leg</span> }
                  </td>
                  <td class="mono">{{ l.odds | odds }}</td>
                  <td class="mono">{{ l.probability | pct }}</td>
                  <td class="mono" [class.pos]="l.probability * l.odds - 1 > 0" [class.neg]="l.probability * l.odds - 1 < 0">{{ l.probability * l.odds - 1 | spct }}</td>
                  <td><button type="button" class="small ghost" (click)="remove($index)" [attr.aria-label]="'Remove leg ' + ($index + 1)">Remove</button></td>
                </tr>
              }
            </tbody>
          </table>
        </div>

        <div class="row">
          @if (auth.loggedIn()) {
            <button type="button" [disabled]="busy()" (click)="evaluate()">{{ busy() ? 'Working...' : 'Evaluate slip' }}</button>
          } @else {
            <a class="btn" routerLink="/login">Sign in to evaluate</a>
          }
          <button type="button" class="ghost" (click)="clear()">Clear slip</button>
        </div>
      }

      @if (error()) { <div class="alert error">{{ error() }}</div> }

      @if (result(); as r) {
        <div class="card stack">
          <h2>{{ r.legs }}-leg slip</h2>
          <div class="grid four">
            <div class="stat"><div class="v mono">{{ r.combinedOdds | odds }}</div><div class="l">Combined odds</div></div>
            <div class="stat"><div class="v mono">{{ r.combinedProbability | pct }}</div><div class="l">Model chance of landing</div></div>
            <div class="stat"><div class="v mono">1 in {{ r.oneIn >= 100 ? r.oneIn.toFixed(0) : r.oneIn.toFixed(1) }}</div><div class="l">How often it lands</div></div>
            <div class="stat"><div class="v mono" [class.pos]="r.expectedValue > 0" [class.neg]="r.expectedValue < 0">{{ r.expectedValue | spct }}</div><div class="l">Expected value per R1</div></div>
          </div>
          <p>
            The bookmaker's price implies <strong class="mono">{{ r.impliedProbability | pct }}</strong>; the model says
            <strong class="mono">{{ r.combinedProbability | pct }}</strong>. Fair odds on these numbers would be
            <strong class="mono">{{ r.fairOdds | odds }}</strong>.
          </p>
          @if (r.legs > 1) {
            <h3>What each leg costs you</h3>
            <p class="muted small">"EV if removed" shows the slip's expected value without that leg. A big jump means the leg is hurting you.</p>
            <div class="scroll-x">
              <table>
                <thead><tr><th>Leg</th><th>Leg EV</th><th>Slip EV if removed</th><th>Gain from removing</th></tr></thead>
                <tbody>
                  @for (i of r.impacts; track i.index) {
                    <tr>
                      <td>{{ i.label }}</td>
                      <td class="mono" [class.pos]="i.legExpectedValue > 0" [class.neg]="i.legExpectedValue < 0">{{ i.legExpectedValue | spct }}</td>
                      <td class="mono">{{ i.slipEvWithout | spct }}</td>
                      <td class="mono" [class.pos]="i.evGain > 0">{{ i.evGain | spct }}</td>
                    </tr>
                  }
                </tbody>
              </table>
            </div>
          }
          @for (w of r.warnings; track w) { <div class="alert warn">{{ w }}</div> }
        </div>
      }

      <div class="card stack">
        <h3>Add a leg by hand</h3>
        <div class="grid four">
          <div style="grid-column: span 2"><label for="ml">Description</label><input id="ml" [(ngModel)]="mLabel" maxlength="150" placeholder="e.g. Team A to win"></div>
          <div><label for="mo">Odds</label><input id="mo" type="number" step="0.01" min="1.01" [(ngModel)]="mOdds"></div>
          <div><label for="mp">Your chance (%)</label><input id="mp" type="number" step="0.1" min="0.1" max="99.9" [(ngModel)]="mProb"></div>
        </div>
        <div class="row"><button type="button" class="ghost" [disabled]="!manualOk()" (click)="addManual()">Add leg</button></div>
        <p class="muted small">Hand-added legs use your own probability, so the result is only as good as your estimate. Legs from the same match are flagged because their outcomes are linked.</p>
      </div>
    </div>
  `,
  styles: [`
    .small { font-size: .8rem; }
    tr.weak td { background: rgba(251, 191, 36, .07); }
  `],
})
export class SlipComponent {
  private api = inject(Api);
  readonly slip = inject(SlipStore);
  readonly auth = inject(AuthService);

  readonly result = signal<SlipResponse | null>(null);
  readonly busy = signal(false);
  readonly error = signal('');
  mLabel = '';
  mOdds: number | null = null;
  mProb: number | null = null;

  manualOk(): boolean {
    return this.mLabel.trim().length > 0 && (this.mOdds ?? 0) >= 1.01 && (this.mProb ?? 0) >= 0.1 && (this.mProb ?? 0) <= 99.9;
  }

  addManual(): void {
    if (!this.manualOk()) { return; }
    this.slip.add({ label: this.mLabel.trim(), fixtureKey: null, odds: this.mOdds as number, probability: (this.mProb as number) / 100 });
    this.mLabel = '';
    this.mOdds = null;
    this.mProb = null;
    this.result.set(null);
  }

  remove(i: number): void { this.slip.remove(i); this.result.set(null); }
  clear(): void { this.slip.clear(); this.result.set(null); this.error.set(''); }

  evaluate(): void {
    this.busy.set(true);
    this.error.set('');
    this.api.slip(this.slip.legs()).subscribe({
      next: (r) => { this.result.set(r); this.busy.set(false); },
      error: (e: unknown) => { this.error.set(errorText(e)); this.busy.set(false); },
    });
  }
}
