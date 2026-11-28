import { DatePipe } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { Api, Helpline, LimitView, Meta, SafePlay } from '../core/api';
import { AuthService } from '../core/auth.service';
import { FORMAT_PIPES } from '../core/fmt';
import { errorText } from '../core/http.interceptor';

@Component({
  selector: 'ke-safe-play',
  imports: [FormsModule, RouterLink, DatePipe, ...FORMAT_PIPES],
  template: `
    <div class="stack">
      <div>
        <h1>Safer play</h1>
        <p class="muted">
          Betting should stay fun and affordable. Most bettors lose over time because every price includes the
          bookmaker's margin. These tools help you stay in control.
        </p>
      </div>

      <div class="card stack">
        <h2>Warning signs</h2>
        <ul class="muted">
          <li>Betting more than you planned, or chasing losses.</li>
          <li>Borrowing money or using rent and bill money to bet.</li>
          <li>Hiding your betting from people close to you.</li>
          <li>Feeling anxious, irritable or low when you are not betting.</li>
        </ul>
        <div class="grid two">
          @for (h of helplines(); track h.name) {
            <div class="card flat">
              <strong>{{ h.name }}</strong>
              @if (h.phone) { <div class="mono">{{ h.phone }}</div> }
              @if (h.url) { <div><a [href]="h.url" rel="noopener">{{ h.url }}</a></div> }
              @if (h.note) { <div class="muted small">{{ h.note }}</div> }
            </div>
          }
        </div>
      </div>

      @if (!auth.loggedIn()) {
        <div class="alert warn"><a routerLink="/login">Sign in</a> to set staking limits, a cooling-off break or self-exclusion.</div>
      } @else {
        @if (message()) { <div class="alert ok">{{ message() }}</div> }
        @if (error()) { <div class="alert error">{{ error() }}</div> }

        @if (state(); as s) {
          @if (s.selfExcludedUntil && isFuture(s.selfExcludedUntil)) {
            <div class="alert error">You are self-excluded until {{ s.selfExcludedUntil | date: 'd MMM yyyy' }}. Analysis and bet logging are switched off.</div>
          }
          @if (s.coolingOffUntil && isFuture(s.coolingOffUntil)) {
            <div class="alert warn">Cooling-off break active until {{ s.coolingOffUntil | date: 'd MMM yyyy HH:mm' }}.</div>
          }

          <div class="card stack">
            <h2>Staking limits</h2>
            <p class="muted small">{{ s.note }} Lowering a limit applies immediately. Raising or removing one takes 24 hours, so a bad moment cannot undo it.</p>
            <div class="grid three">
              @for (l of s.limits; track l.period) {
                <div class="card flat stack">
                  <h3>{{ l.period === 'DAILY' ? 'Daily' : l.period === 'WEEKLY' ? 'Weekly' : 'Monthly' }}</h3>
                  <div class="mono">Limit: {{ l.amount === null ? 'none' : (l.amount | rand) }}</div>
                  <div class="mono muted small">Logged so far: {{ l.staked | rand }}</div>
                  @if (l.pendingFrom) {
                    <div class="alert warn small">
                      Change to {{ l.pendingRemoval ? 'no limit' : (l.pendingAmount | rand) }} takes effect {{ l.pendingFrom | date: 'd MMM HH:mm' }}.
                    </div>
                  }
                  <div>
                    <label [for]="'lim-' + l.period">New limit (Rand)</label>
                    <input [id]="'lim-' + l.period" type="number" min="1" inputmode="decimal" [ngModel]="draft[l.period]" (ngModelChange)="draft[l.period] = $event">
                  </div>
                  <div class="row">
                    <button type="button" class="small" [disabled]="!draft[l.period]" (click)="save(l)">Save</button>
                    <button type="button" class="small ghost" [disabled]="l.amount === null" (click)="removeLimit(l)">Remove</button>
                  </div>
                </div>
              }
            </div>
          </div>

          <div class="grid two">
            <div class="card stack">
              <h2>Take a break</h2>
              <p class="muted small">Switches off the analysis tools and bet logging for the period you choose. It cannot be cut short.</p>
              <div class="row">
                @for (d of [1, 7, 14, 30]; track d) {
                  <button type="button" class="ghost small" (click)="cool(d)">{{ d }} {{ d === 1 ? 'day' : 'days' }}</button>
                }
              </div>
            </div>
            <div class="card stack">
              <h2>Self-exclude</h2>
              <p class="muted small">A longer, firmer break. Tools stay off for the whole period. To exclude yourself from bookmakers, contact them directly as well.</p>
              <div class="row">
                @for (d of [30, 90, 180, 365]; track d) {
                  <button type="button" class="danger small" (click)="exclude(d)">{{ d }} days</button>
                }
              </div>
            </div>
          </div>
        }
      }
    </div>
  `,
  styles: [`.small { font-size: .82rem; } ul { margin: 0; padding-left: 1.2rem; }`],
})
export class SafePlayComponent implements OnInit {
  private api = inject(Api);
  readonly auth = inject(AuthService);
  readonly state = signal<SafePlay | null>(null);
  readonly helplines = signal<Helpline[]>([]);
  readonly message = signal('');
  readonly error = signal('');
  draft: Record<string, number | null> = { DAILY: null, WEEKLY: null, MONTHLY: null };

  ngOnInit(): void {
    this.api.meta().subscribe({ next: (m: Meta) => this.helplines.set(m.helplines), error: () => undefined });
    if (this.auth.loggedIn()) {
      this.api.safePlay().subscribe({ next: (s) => this.state.set(s), error: (e: unknown) => this.error.set(errorText(e)) });
    }
  }

  isFuture(iso: string): boolean { return new Date(iso).getTime() > Date.now(); }

  private done(msg: string): { next: (s: SafePlay) => void; error: (e: unknown) => void } {
    return {
      next: (s) => { this.state.set(s); this.message.set(msg); this.error.set(''); this.auth.refreshUser(); },
      error: (e) => { this.error.set(errorText(e)); this.message.set(''); },
    };
  }

  save(l: LimitView): void {
    const v = this.draft[l.period];
    if (!v || v <= 0) { return; }
    this.api.setLimit(l.period, v).subscribe(this.done('Limit saved.'));
    this.draft[l.period] = null;
  }

  removeLimit(l: LimitView): void {
    if (!confirm('Remove this limit? The removal takes effect after 24 hours.')) { return; }
    this.api.setLimit(l.period, null).subscribe(this.done('Limit removal scheduled.'));
  }

  cool(days: number): void {
    if (!confirm(`Switch off the tools for ${days} day(s)? You will not be able to undo this.`)) { return; }
    this.api.coolOff(days).subscribe(this.done('Cooling-off break started.'));
  }

  exclude(days: number): void {
    if (!confirm(`Self-exclude for ${days} days? You will not be able to undo this.`)) { return; }
    this.api.selfExclude(days).subscribe(this.done('Self-exclusion started.'));
  }
}
