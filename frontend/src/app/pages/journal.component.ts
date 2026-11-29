import { DatePipe } from '@angular/common';
import { Component,OnDestroy, OnInit, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Api, Bet, BetStats } from '../core/api';
import { FORMAT_PIPES } from '../core/fmt';
import { errorText } from '../core/http.interceptor';

@Component({
  selector: 'ke-journal',
  imports: [FormsModule, DatePipe, ...FORMAT_PIPES],
  template: `
    <div class="stack">
      <div>
        <h1>Bet journal</h1>
        <p class="muted">Your own record of bets you placed elsewhere. It is the fastest way to find out whether you are really beating the market.</p>
      </div>

      @if (error()) { <div class="alert error">{{ error() }}</div> }

      @if (stats(); as s) {
        <div class="grid four">
          <div class="card stat"><div class="v mono" [class.pos]="s.profit > 0" [class.neg]="s.profit < 0">{{ s.profit | rand }}</div><div class="l">Profit / loss (settled)</div></div>
          <div class="card stat"><div class="v mono" [class.pos]="(s.roiPct ?? 0) > 0" [class.neg]="(s.roiPct ?? 0) < 0">{{ s.roiPct === null ? '-' : s.roiPct.toFixed(1) + '%' }}</div><div class="l">Return on stake</div></div>
          <div class="card stat"><div class="v mono">{{ s.hitRatePct === null ? '-' : s.hitRatePct.toFixed(0) + '%' }}</div><div class="l">Win rate ({{ s.wins }}W {{ s.losses }}L)</div></div>
          <div class="card stat"><div class="v mono">{{ s.openExposure | rand }}</div><div class="l">Open stakes ({{ s.openBets }})</div></div>
        </div>
        <div class="grid two">
          <div class="card stack">
            <h3>Profit curve</h3>
            @if (curvePath(); as p) {
              <svg viewBox="0 0 300 110" role="img" aria-label="Cumulative profit over settled bets" class="curve">
                <line x1="0" [attr.y1]="p.zero" x2="300" [attr.y2]="p.zero" stroke="var(--line)" stroke-dasharray="4 4"/>
                <polyline [attr.points]="p.points" fill="none" stroke="var(--accent)" stroke-width="2.5" stroke-linejoin="round"/>
              </svg>
            } @else {
              <p class="muted">Settle a few bets to see your curve.</p>
            }
          </div>
          <div class="card stack">
            <h3>Are you beating the market?</h3>
            <p class="small">
              Average model edge when you bet:
              <strong class="mono">{{ s.averageModelEdgePct === null ? '-' : s.averageModelEdgePct.toFixed(1) + '%' }}</strong>
            </p>
            <p class="small">
              Closing-line value:
              <strong class="mono" [class.pos]="(s.averageClvPct ?? 0) > 0" [class.neg]="(s.averageClvPct ?? 0) < 0">{{ s.averageClvPct === null ? '-' : s.averageClvPct.toFixed(1) + '%' }}</strong>
            </p>
            <p class="muted small">
              Closing-line value compares your odds with the final odds before kickoff. Consistently positive CLV is the
              best sign of skill, long before results confirm it. Enter closing odds when you settle a bet.
            </p>
          </div>
        </div>
      }

      <div class="card scroll-x">
        @if (bets().length === 0) {
          <p class="muted">No bets logged yet. Use <strong>Log bet</strong> on the analyzer after you place a bet at your bookmaker.</p>
        } @else {
          <table>
            <thead><tr><th>Date</th><th>Selection</th><th>Book</th><th>Odds</th><th>Stake</th><th>Status</th><th>P/L</th><th></th></tr></thead>
            <tbody>
              @for (b of bets(); track b.id) {
                <tr>
                  <td class="small">{{ b.placedAt | date: 'd MMM HH:mm' }}</td>
                  <td>{{ b.selectionLabel }}
                    @if (b.homeTeam) { <div class="muted small">{{ b.homeTeam }} v {{ b.awayTeam }}</div> }
                    @if (b.note) { <div class="muted small">{{ b.note }}</div> }
                  </td>
                  <td>{{ b.bookmaker }}</td>
                  <td class="mono">{{ b.odds | odds }}</td>
                  <td class="mono">{{ b.stake | rand }}</td>
                  <td><span class="pill" [class.value]="b.status === 'WON'" [class.lean]="b.status === 'OPEN'">{{ b.status }}</span></td>
                  <td class="mono" [class.pos]="b.profit > 0" [class.neg]="b.profit < 0">{{ b.status === 'OPEN' ? '-' : (b.profit | rand) }}</td>
                  <td>
                    @if (b.status === 'OPEN') {
                      <div class="row" style="flex-wrap:nowrap">
                        <button type="button" class="small" (click)="settle(b, 'WON')">Won</button>
                        <button type="button" class="small ghost" (click)="settle(b, 'LOST')">Lost</button>
                        <button type="button" class="small ghost" (click)="settle(b, 'VOID')">Void</button>
                        <button type="button" class="small ghost" (click)="remove(b)" [attr.aria-label]="'Delete bet ' + b.selectionLabel">Delete</button>
                      </div>
                    }
                  </td>
                </tr>
              }
            </tbody>
          </table>
          <div class="row" style="margin-top:12px">
            <div style="width:220px">
              <label for="co">Closing odds for the next settle (optional)</label>
              <input id="co" type="number" step="0.01" min="1.01" [(ngModel)]="closing" inputmode="decimal">
            </div>
          </div>
        }
      </div>
    </div>
  `,
  styles: [`.small { font-size: .82rem; } .curve { width: 100%; height: auto; }`],
})
export class JournalComponent implements OnInit,OnDestroy  {
  private api = inject(Api);
  readonly bets = signal<Bet[]>([]);
  readonly stats = signal<BetStats | null>(null);
  readonly error = signal('');
  closing: number | null = null;

  readonly curvePath = computed(() => {
    const c = this.stats()?.curve ?? [];
    if (c.length < 2) { return null; }
    const vals = c.map((p) => p.cumulativeProfit);
    const min = Math.min(0, ...vals);
    const max = Math.max(0, ...vals);
    const span = max - min || 1;
    const y = (v: number) => 100 - ((v - min) / span) * 90;
    const points = c.map((p, i) => `${((i / (c.length - 1)) * 300).toFixed(1)},${y(p.cumulativeProfit).toFixed(1)}`).join(' ');
    return { points, zero: y(0).toFixed(1) };
  });

  private timer: ReturnType<typeof setInterval> | undefined;

  ngOnInit(): void {
    this.reload();
    this.timer = setInterval(() => this.reload(), 60_000); // pick up bets the server has just settled
  }

  ngOnDestroy(): void {
    if (this.timer) { clearInterval(this.timer); }
  }

  reload(): void {
    this.api.bets().subscribe({ next: (b) => this.bets.set(b), error: (e: unknown) => this.error.set(errorText(e)) });
    this.api.betStats().subscribe({ next: (s) => this.stats.set(s), error: () => undefined });
  }

  settle(b: Bet, status: 'WON' | 'LOST' | 'VOID'): void {
    this.error.set('');
    const co = this.closing && this.closing >= 1.01 ? this.closing : null;
    this.api.settleBet(b.id, status, co).subscribe({
      next: () => { this.closing = null; this.reload(); },
      error: (e: unknown) => this.error.set(errorText(e)),
    });
  }

  remove(b: Bet): void {
    if (!confirm(`Delete this open bet?\n${b.selectionLabel}`)) { return; }
    this.api.deleteBet(b.id).subscribe({ next: () => this.reload(), error: (e: unknown) => this.error.set(errorText(e)) });
  }
}
