import { DatePipe } from '@angular/common';
import { Component, OnInit, computed, inject, input, signal,effect } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { Api, EvaluateResponse, FixtureDetail, FixtureView, League, LineResult, Meta, ModelOutput,NewsItem } from '../core/api';
import { AuthService } from '../core/auth.service';
import { FORMAT_PIPES } from '../core/fmt';
import { errorText } from '../core/http.interceptor';
import { SlipStore } from '../core/slip.store';

interface MarketRow { key: string; label: string; }
interface MarketGroup { title: string; rows: MarketRow[]; }

@Component({
  selector: 'ke-analyzer',
  imports: [FormsModule, RouterLink, DatePipe, ...FORMAT_PIPES],
  template: `
    <div class="stack">
      <div>
        <h1>Match analyzer</h1>
        <p class="muted">Pick a match, type in the odds you can see at your bookmaker, and compare them with the model.</p>
      </div>

      <div class="card stack">
        <div class="row">
          <button type="button" [class.ghost]="mode() !== 'fixture'" class="small" (click)="mode.set('fixture')">Upcoming fixture</button>
          <button type="button" [class.ghost]="mode() !== 'custom'" class="small" (click)="mode.set('custom')">Any matchup</button>
        </div>

        <div class="grid three">
          <div>
            <label for="lg">League</label>
            <select id="lg" [ngModel]="league()" (ngModelChange)="onLeague($event)">
              <option value="">Choose a league</option>
              @for (l of leagues(); track l.code) { <option [value]="l.code">{{ l.name }}</option> }
            </select>
          </div>
          @if (mode() === 'fixture') {
            <div style="grid-column: span 2">
              <label for="fx">Fixture</label>
              <select id="fx" [ngModel]="fixtureId()" (ngModelChange)="onFixture($event)">
                <option [ngValue]="null">Choose a fixture</option>
                @for (f of fixtures(); track f.id) {
                  <option [ngValue]="f.id">{{ f.home }} v {{ f.away }} · {{ f.kickoff | date: 'EEE d MMM HH:mm' }}</option>
                }
              </select>
            </div>
          } @else {
            <div>
              <label for="hm">Home team</label>
              <select id="hm" [ngModel]="home()" (ngModelChange)="home.set($event); previewCustom()">
                <option value="">Home team</option>
                @for (t of teams(); track t) { <option [value]="t">{{ t }}</option> }
              </select>
            </div>
            <div>
              <label for="aw">Away team</label>
              <select id="aw" [ngModel]="away()" (ngModelChange)="away.set($event); previewCustom()">
                <option value="">Away team</option>
                @for (t of teams(); track t) { <option [value]="t">{{ t }}</option> }
              </select>
            </div>
          }
        </div>
      </div>

      @if (loadError()) { <div class="alert error">{{ loadError() }}</div> }

      @if (model(); as m) {
        <div class="card stack">
          <div class="row between">
            <h2>{{ m.home }} v {{ m.away }}</h2>
            <span class="muted mono">Expected goals {{ m.expectedHomeGoals.toFixed(2) }} - {{ m.expectedAwayGoals.toFixed(2) }}</span>
          </div>
          @for (w of m.warnings; track w) { <div class="alert warn">{{ w }}</div> }
          <div class="grid two">
            <div class="stack">
              <h3>Model probabilities</h3>
              <div class="grid four">
                <div class="stat"><div class="v mono">{{ m.markets['1X2_HOME'] | pct:0 }}</div><div class="l">Home</div></div>
                <div class="stat"><div class="v mono">{{ m.markets['1X2_DRAW'] | pct:0 }}</div><div class="l">Draw</div></div>
                <div class="stat"><div class="v mono">{{ m.markets['1X2_AWAY'] | pct:0 }}</div><div class="l">Away</div></div>
                <div class="stat"><div class="v mono">{{ m.markets['BTTS_YES'] | pct:0 }}</div><div class="l">BTTS</div></div>
              </div>
              <h3>Most likely scores</h3>
              <div class="row">
                @for (s of m.topScores; track $index) {
                  <span class="chip mono">{{ s.home }}-{{ s.away }} <small>{{ s.probability | pct }}</small></span>
                }
              </div>
            </div>
            <div>
              <h3>Scoreline map</h3>
              <div class="heat" role="img" aria-label="Heat map of scoreline probabilities, home goals down, away goals across">
                <div class="hc corner">H\\A</div>
                @for (c of cols(); track c) { <div class="hc head">{{ c }}</div> }
                @for (row of m.grid; track $index; let h = $index) {
                  <div class="hc head">{{ h }}</div>
                  @for (v of row; track $index; let a = $index) {
                    <div class="hc cell mono" [style.background]="shade(v, m)" [title]="h + '-' + a + ': ' + (v * 100).toFixed(1) + '%'">{{ (v * 100).toFixed(0) }}</div>
                  }
                }
              </div>
              <p class="muted small">Cells show % chance of each exact score (home goals down, away goals across).</p>
            </div>
          </div>
        </div>
        <div class="card stack">
          <h2>Latest news</h2>
          @if (newsLoading()) { <p class="muted small">Loading news...</p> }
          <div class="grid two">
            @for (t of [m.home, m.away]; track t) {
              <div class="stack">
                <h3>{{ t }}</h3>
                @for (n of (news()[t] ?? []); track n.url) {
                  <div>
                    <a [href]="n.url" target="_blank" rel="noopener noreferrer">{{ n.title }}</a>
                    <div class="muted small">{{ n.source }}@if (n.published) { · {{ n.published | date: 'd MMM HH:mm' }} }</div>
                  </div>
                } @empty {
                  @if (!newsLoading()) { <p class="muted small">No recent news found.</p> }
                }
              </div>
            }
          </div>
          <p class="muted small">Headlines come from Google News and are for context only. They are not part of the model's numbers.</p>
        </div>
        <div class="card stack">
          <div class="row between">
            <h2>Enter the odds you can see</h2>
            @if (auth.user(); as u) {
              <span class="muted small">
                {{ u.analysesRemainingToday < 0 ? 'Unlimited analyses' : (remaining() ?? u.analysesRemainingToday) + ' free analyses left today' }}
              </span>
            }
          </div>

          @if (!auth.loggedIn()) {
            <div class="alert warn">
              <a routerLink="/login">Sign in</a> or <a routerLink="/register">create a free account</a> to compare odds. The model view above is free for everyone.
            </div>
          }

          <div class="grid three">
            <div>
              <label for="bk">Bookmaker</label>
              <select id="bk" [(ngModel)]="bookmaker">
                @for (b of bookmakers(); track b) { <option [value]="b">{{ b }}</option> }
              </select>
            </div>
            <div>
              <label for="br">Bankroll (Rand, optional)</label>
              <input id="br" type="number" min="0" inputmode="decimal" [(ngModel)]="bankroll" placeholder="e.g. 2000">
            </div>
          </div>
          @if (oddsNote()) { <div class="alert warn">{{ oddsNote() }}</div> }
          <p class="muted small">Tip: enter all outcomes of a market (for example all three of 1X2) to unlock the margin X-ray and the stress test.</p>

          <div class="grid two">
            @for (g of marketGroups(); track g.title) {
              <fieldset class="mk">
                <legend>{{ g.title }}</legend>
                @for (r of g.rows; track r.key) {
                  <div class="mrow">
                    <label [for]="'o-' + r.key">{{ r.label }}</label>
                    <input [id]="'o-' + r.key" type="number" step="0.01" min="1.01" inputmode="decimal" placeholder="odds"
                           [ngModel]="oddsInput()[r.key] ?? ''" (ngModelChange)="setOdds(r.key, $event)">
                  </div>
                }
              </fieldset>
            }
          </div>

          <div class="row">
            <button type="button" [disabled]="busy() || !canSubmit()" (click)="evaluate()">{{ busy() ? 'Analysing...' : 'Compare with the model' }}</button>
            <button type="button" class="ghost" (click)="fillFrom1x2()">Fill double chance &amp; draw no bet from 1X2</button>
            <button type="button" class="ghost" (click)="oddsInput.set({})">Clear odds</button>
          </div>
          @if (submitError()) { <div class="alert error">{{ submitError() }}</div> }
        </div>
      }

      @if (result(); as r) {
        <div class="card stack">
          <h2>Verdict on {{ r.bookmaker }} prices</h2>

          @if (r.groups.length > 0) {
            <div class="row">
              @for (g of r.groups; track g.group) {
                <span class="chip">{{ g.label }}: margin <strong class="mono">{{ g.overroundPct.toFixed(1) }}%</strong></span>
              }
            </div>
          }

          <div class="scroll-x">
            <table>
              <thead>
                <tr><th>Selection</th><th>Betway odds</th><th>Model</th><th>Model odds</th><th>Market (no margin)</th><th>Profit (Model)</th><th>Profit (Model and Betway)</th><th>Verdict</th><th></th></tr>
              </thead>
              <tbody>
                @for (l of r.lines; track l.marketKey) {
                  <tr>
                    <td><strong>{{ l.label }}</strong>
                      @for (n of l.notes; track n) { <div class="muted small">{{ n }}</div> }
                    </td>
                    <td class="mono">{{ l.odds | odds }}</td>
                    <td class="mono">{{ l.modelProbability | pct }}</td>
                    <td class="mono">{{ l.modelFairOdds | odds }}</td>
                    <td class="mono">{{ l.marketFairProbability === null ? '-' : (l.marketFairProbability | pct) }}</td>
                    <td class="mono" [class.pos]="l.expectedValue > 0" [class.neg]="l.expectedValue < 0">{{ l.expectedValue | spct }}</td>
                    <td class="mono" [class.pos]="(l.stressTestedEv ?? 0) > 0" [class.neg]="(l.stressTestedEv ?? 0) < 0">{{ l.stressTestedEv === null ? '-' : (l.stressTestedEv | spct) }}</td>
                    <td>
                      <span class="pill" [class.value]="l.verdict === 'VALUE'" [class.lean]="l.verdict === 'LEAN'" [class.pass]="l.verdict === 'PASS'">{{ l.verdict }}</span>
                      @if (l.suggestedStake !== null) { <div class="small mono">Stake ~{{ l.suggestedStake | rand }}</div> }
                    </td>
                    <td>
                      <div class="row" style="flex-wrap:nowrap">
                        <button type="button" class="small ghost" [disabled]="l.pushProbability > 0 || slip.has(slipLabel(l, r))" (click)="addToSlip(l, r)"
                                [title]="l.pushProbability > 0 ? 'Draw-no-bet cannot be added to a slip' : 'Add to accumulator lab'">+ Slip</button>
                        <button type="button" class="small ghost" (click)="startLog(l)">Log bet</button>
                      </div>
                    </td>
                  </tr>
                  @if (logging()?.marketKey === l.marketKey) {
                    <tr>
                      <td colspan="9">
                        <div class="row">
                          <div style="width:160px">
                            <label for="stk">Stake in Rand</label>
                            <input id="stk" type="number" min="1" [(ngModel)]="logStake" inputmode="decimal">
                          </div>
                          <button type="button" class="small" [disabled]="busy()" (click)="confirmLog(l, r)">Save to journal</button>
                          <button type="button" class="small ghost" (click)="logging.set(null)">Cancel</button>
                        </div>
                        <p class="muted small">This only records a bet you placed yourself. KickEdge cannot place bets.</p>
                      </td>
                    </tr>
                  }
                }
              </tbody>
            </table>
          </div>

          @if (logMessage()) { <div class="alert ok">{{ logMessage() }}</div> }
          @for (w of r.warnings; track w) { <div class="alert warn">{{ w }}</div> }
          <p class="muted small">{{ r.disclaimer }}</p>
        </div>
      }
    </div>
  `,
  styles: [`
    .chip { display: inline-flex; gap: 6px; align-items: baseline; padding: 4px 10px; border: 1px solid var(--line); border-radius: 999px; background: var(--bg-2); font-size: .85rem; }
    .small { font-size: .8rem; }
    .heat { display: grid; grid-template-columns: repeat(8, minmax(0, 1fr)); gap: 3px; max-width: 420px; }
    .hc { aspect-ratio: 1.15; display: grid; place-items: center; font-size: .72rem; border-radius: 5px; }
    .hc.head { color: var(--muted); font-weight: 700; }
    .hc.corner { color: var(--muted); font-size: .6rem; }
    .hc.cell { color: var(--text); }
    fieldset.mk { border: 1px solid var(--line); border-radius: 12px; padding: 10px 12px; margin: 0; }
    legend { padding: 0 6px; color: var(--accent); font-weight: 700; font-size: .85rem; }
    .mrow { display: grid; grid-template-columns: 1fr 96px; gap: 10px; align-items: center; margin: 6px 0; }
    .mrow label { margin: 0; color: var(--text); font-weight: 500; }
  `],
})
export class AnalyzerComponent implements OnInit {
  /** Bound from the ?fixtureId= query parameter. */
  readonly fixtureIdParam = input<string | undefined>(undefined, { alias: 'fixtureId' });

  private api = inject(Api);
  readonly auth = inject(AuthService);
  readonly slip = inject(SlipStore);

  readonly mode = signal<'fixture' | 'custom'>('fixture');
  readonly leagues = signal<League[]>([]);
  readonly league = signal('');
  readonly fixtures = signal<FixtureView[]>([]);
  readonly fixtureId = signal<number | null>(null);
  readonly teams = signal<string[]>([]);
  readonly home = signal('');
  readonly away = signal('');
  readonly model = signal<ModelOutput | null>(null);
  readonly result = signal<EvaluateResponse | null>(null);
  readonly oddsInput = signal<Record<string, number | string>>({});
  readonly bookmakers = signal<string[]>(['Betway', 'Hollywoodbets', 'Other']);
  readonly remaining = signal<number | null>(null);
  readonly busy = signal(false);
  readonly loadError = signal('');
  readonly submitError = signal('');
  readonly logging = signal<LineResult | null>(null);
  readonly logMessage = signal('');
  readonly oddsNote = signal('');
  readonly news = signal<Record<string, NewsItem[]>>({});
  readonly newsLoading = signal(false);
  readonly cols = computed(() => Array.from({ length: 7 }, (_, i) => i));
  bookmaker = 'Betway';
  bankroll: number | null = null;
  logStake: number | null = null;

  readonly marketGroups = computed<MarketGroup[]>(() => {
    const m = this.model();
    const h = m?.home ?? 'Home';
    const a = m?.away ?? 'Away';
    return [
      { title: 'Match result (1X2)', rows: [
        { key: '1X2_HOME', label: h }, { key: '1X2_DRAW', label: 'Draw' }, { key: '1X2_AWAY', label: a }] },
      { title: 'Double chance', rows: [
        { key: 'DC_1X', label: `${h} or draw` }, { key: 'DC_12', label: 'Either team wins' }, { key: 'DC_X2', label: `${a} or draw` }] },
      { title: 'Draw no bet', rows: [
        { key: 'DNB_HOME', label: h }, { key: 'DNB_AWAY', label: a }] },
      { title: 'Both teams to score', rows: [
        { key: 'BTTS_YES', label: 'Yes' }, { key: 'BTTS_NO', label: 'No' }] },
      { title: 'Total goals 1.5', rows: [
        { key: 'OU_1.5_OVER', label: 'Over 1.5' }, { key: 'OU_1.5_UNDER', label: 'Under 1.5' }] },
      { title: 'Total goals 2.5', rows: [
        { key: 'OU_2.5_OVER', label: 'Over 2.5' }, { key: 'OU_2.5_UNDER', label: 'Under 2.5' }] },
      { title: 'Total goals 3.5', rows: [
        { key: 'OU_3.5_OVER', label: 'Over 3.5' }, { key: 'OU_3.5_UNDER', label: 'Under 3.5' }] },
    ];
  });

  constructor() {
    effect(() => {
      const m = this.model();
      this.news.set({});
      if (!m) { this.newsLoading.set(false); return; }
      this.newsLoading.set(true);
      this.api.news([m.home, m.away]).subscribe({
        next: (n) => { this.news.set(n); this.newsLoading.set(false); },
        error: () => this.newsLoading.set(false),
      });
    });
  }
  ngOnInit(): void {
    this.api.refreshFeed().subscribe({
      next: (r) => {
        if (r.started) {
          setTimeout(() => {
            const code = this.league();
            if (code) { this.api.fixtures(code, 30).subscribe({ next: (f) => this.fixtures.set(f), error: () => undefined }); }
          }, 20000);
        }
      },
      error: () => undefined,
    });
    this.api.meta().subscribe({ next: (m: Meta) => this.bookmakers.set(m.bookmakers), error: () => undefined });
    this.api.leagues().subscribe({
      next: (l) => {
        this.leagues.set(l);
        const id = Number(this.fixtureIdParam());
        if (Number.isFinite(id) && id > 0) {
          this.openFixtureById(id);
        } else if (l.length === 1) {
          this.onLeague(l[0].code);
        }
      },
      error: () => this.loadError.set('Could not load leagues.'),
    });
  }

  private openFixtureById(id: number): void {
    this.api.fixture(id).subscribe({
      next: (d) => {
        this.mode.set('fixture');
        this.league.set(d.fixture.league);
        this.api.fixtures(d.fixture.league, 30).subscribe({ next: (f) => this.fixtures.set(f), error: () => undefined });
        this.api.teams(d.fixture.league).subscribe({ next: (t) => this.teams.set(t), error: () => undefined });
        this.fixtureId.set(id);
        this.model.set(d.model);
        this.applyOdds(d);
      },
      error: () => this.loadError.set('That fixture could not be found.'),
    });
  }

  onLeague(code: string): void {
    this.league.set(code);
    this.fixtureId.set(null);
    this.model.set(null);
    this.result.set(null);
    this.fixtures.set([]);
    this.teams.set([]);
    this.oddsInput.set({});
    this.oddsNote.set('');
    if (!code) { return; }
    this.api.fixtures(code, 30).subscribe({ next: (f) => this.fixtures.set(f), error: () => undefined });
    this.api.teams(code).subscribe({ next: (t) => this.teams.set(t), error: () => undefined });
  }

  onFixture(id: number | null): void {
    this.fixtureId.set(id);
    this.result.set(null);
    this.model.set(null);
    this.loadError.set('');
    this.oddsInput.set({});
    this.oddsNote.set('');
    if (id === null) { return; }
    this.api.fixture(id).subscribe({
      next: (d) => { this.model.set(d.model); this.applyOdds(d); },
      error: () => this.loadError.set('Could not load that fixture.'),
    });
  }

  /** Pre-fills the odds boxes with the prices that came with the imported fixtures file. */
  private applyOdds(d: FixtureDetail): void {
    const o = d.odds;
    if (!o) { return; }
    this.oddsInput.set({ ...o.lines });
    if (this.bookmakers().includes(o.bookmaker)) { this.bookmaker = o.bookmaker; }
    const when = o.updatedAt ? new Date(o.updatedAt).toLocaleString('en-ZA', { dateStyle: 'medium', timeStyle: 'short' }) : 'unknown time';
    this.oddsNote.set(`${o.bookmaker} 1X2 prices filled in automatically (last imported ${when}). ${o.note}`);
  }

  previewCustom(): void {
    this.result.set(null);
    const h = this.home();
    const a = this.away();
    if (!this.league() || !h || !a || h === a) { this.model.set(null); return; }
    this.api.matchup(this.league(), h, a).subscribe({
      next: (m) => { this.model.set(m); this.loadError.set(''); },
      error: (e: unknown) => this.loadError.set(errorText(e)),
    });
  }

  /** Works out double chance and draw-no-bet prices from the three 1X2 prices already entered. */
  fillFrom1x2(): void {
    const o = this.oddsInput();
    const h = Number(o['1X2_HOME']);
    const d = Number(o['1X2_DRAW']);
    const a = Number(o['1X2_AWAY']);
    if (![h, d, a].every((x) => Number.isFinite(x) && x >= 1.01)) {
      this.oddsNote.set('Enter all three match result odds (home, draw, away) first.');
      return;
    }
    const ph = 1 / h;
    const pd = 1 / d;
    const pa = 1 / a;
    const r2 = (x: number) => Math.round(x * 100) / 100;
    const est: Record<string, number> = {
      DC_1X: r2(1 / (ph + pd)),
      DC_12: r2(1 / (ph + pa)),
      DC_X2: r2(1 / (pd + pa)),
      DNB_HOME: r2((ph + pa) / ph),
      DNB_AWAY: r2((ph + pa) / pa),
    };
    this.oddsInput.update((cur) => {
      const next = { ...cur };
      for (const [key, value] of Object.entries(est)) {
        if (value >= 1.01 && (next[key] === undefined || next[key] === '')) { next[key] = value; }
      }
      return next;
    });
    this.oddsNote.set('Double chance and draw-no-bet prices were estimated from your 1X2 prices. Replace them with the bookmaker\'s real prices before you bet or log a bet.');
  }

  setOdds(key: string, value: number | string | null): void {
    this.oddsInput.update((o) => {
      const next = { ...o };
      if (value === null || value === '') { delete next[key]; } else { next[key] = value; }
      return next;
    });
  }

  private lines(): { marketKey: string; odds: number }[] {
    return Object.entries(this.oddsInput())
      .map(([marketKey, v]) => ({ marketKey, odds: Number(v) }))
      .filter((l) => Number.isFinite(l.odds) && l.odds >= 1.01);
  }

  canSubmit(): boolean {
    return this.auth.loggedIn() && this.lines().length > 0 && this.model() !== null;
  }

  evaluate(): void {
    const m = this.model();
    if (!m) { return; }
    this.busy.set(true);
    this.submitError.set('');
    this.logMessage.set('');
    this.api.evaluate({
      fixtureId: this.mode() === 'fixture' ? this.fixtureId() : null,
      league: this.league(),
      home: m.home,
      away: m.away,
      bookmaker: this.bookmaker,
      lines: this.lines(),
      bankroll: this.bankroll && this.bankroll > 0 ? this.bankroll : null,
    }).subscribe({
      next: (r) => {
        this.result.set(r);
        this.remaining.set(r.analysesRemainingToday < 0 ? null : r.analysesRemainingToday);
        this.busy.set(false);
        this.auth.refreshUser();
      },
      error: (e: unknown) => {
        this.submitError.set(errorText(e));
        this.busy.set(false);
      },
    });
  }

  slipLabel(l: LineResult, r: EvaluateResponse): string {
    return `${l.label} (${r.model.home} v ${r.model.away})`;
  }

  addToSlip(l: LineResult, r: EvaluateResponse): void {
    const key = this.fixtureId() !== null && this.mode() === 'fixture'
      ? `fx${this.fixtureId()}`
      : `${r.model.league}|${r.model.home}|${r.model.away}`;
    this.slip.add({
      label: this.slipLabel(l, r), fixtureKey: key, odds: l.odds,
      probability: Math.min(0.999, Math.max(0.001, l.modelProbability)),
    });
  }

  startLog(l: LineResult): void {
    this.logMessage.set('');
    this.logStake = l.suggestedStake ?? null;
    this.logging.set(this.logging()?.marketKey === l.marketKey ? null : l);
  }

  confirmLog(l: LineResult, r: EvaluateResponse): void {
    if (!this.logStake || this.logStake <= 0) {
      this.submitError.set('Enter a stake first.');
      return;
    }
    this.busy.set(true);
    this.submitError.set('');
    this.api.createBet({
      leagueCode: r.model.league, homeTeam: r.model.home, awayTeam: r.model.away,
      marketKey: l.marketKey, selectionLabel: l.label, bookmaker: r.bookmaker,
      odds: l.odds, stake: this.logStake, modelProbability: l.modelProbability,
    }).subscribe({
      next: () => {
        this.busy.set(false);
        this.logging.set(null);
        this.logMessage.set(`Saved to your journal: ${l.label}.`);
      },
      error: (e: unknown) => { this.busy.set(false); this.submitError.set(errorText(e)); },
    });
  }

  shade(v: number, m: ModelOutput): string {
    let max = 0;
    for (const row of m.grid) { for (const x of row) { if (x > max) { max = x; } } }
    const a = max > 0 ? Math.min(1, v / max) : 0;
    return `rgba(198, 244, 50, ${(0.06 + a * 0.7).toFixed(3)})`;
  }
}