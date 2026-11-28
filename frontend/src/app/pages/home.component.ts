import { DatePipe } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { Api, FixtureView, League } from '../core/api';
import { FORMAT_PIPES } from '../core/fmt';

@Component({
  selector: 'ke-home',
  imports: [RouterLink, FormsModule, DatePipe, ...FORMAT_PIPES],
  template: `
    <section class="hero stack">
      <span class="pill">Probability engine · not tips</span>
      <h1>See the match the way a bookmaker's<br>pricing desk does.</h1>
      <p class="lead">
        KickEdge rates every team from past results, simulates the scoreline, and then checks the odds you are
        looking at on Betway or Hollywoodbets for hidden margin and real edge, before you stake a cent.
      </p>
      <div class="row">
        <a class="btn" routerLink="/analyze">Analyse a match</a>
        <a class="btn ghost" routerLink="/track-record">See how accurate we are</a>
      </div>
      <div class="grid three feats">
        <div class="card flat"><h3>Margin X-ray</h3><p class="muted">Strip the bookmaker's built-in margin to reveal the price they truly believe.</p></div>
        <div class="card flat"><h3>Edge, stress-tested</h3><p class="muted">Edges are re-checked against the market, so a fluke of the model is not called value.</p></div>
        <div class="card flat"><h3>Honest scoreboard</h3><p class="muted">Every prediction is frozen before kickoff and graded in public.</p></div>
      </div>
    </section>

    <section class="stack" style="margin-top:36px">
      <div class="row between">
        <h2>Upcoming fixtures</h2>
        <div class="row">
          <select [ngModel]="league()" (ngModelChange)="league.set($event); load()" aria-label="League" style="width:auto">
            <option value="">All leagues</option>
            @for (l of leagues(); track l.code) { <option [value]="l.code">{{ l.name }}</option> }
          </select>
        </div>
      </div>

      @if (loading()) { <p class="muted">Loading fixtures...</p> }
      @if (error()) { <div class="alert error">{{ error() }}</div> }
      @if (!loading() && !error() && fixtures().length === 0) {
        <div class="card"><p class="muted">No upcoming fixtures loaded yet. Use the analyzer to price any matchup by hand.</p></div>
      }

      <div class="grid two">
        @for (f of fixtures(); track f.id) {
          <a class="card fx" [routerLink]="['/analyze']" [queryParams]="{ fixtureId: f.id }">
            <div class="row between small muted">
              <span>{{ f.leagueName }}</span>
              <span>{{ f.kickoff | date: 'EEE d MMM, HH:mm' }}</span>
            </div>
            <div class="teams"><strong>{{ f.home }}</strong><span class="muted">v</span><strong>{{ f.away }}</strong></div>
            <div class="bar" role="img" [attr.aria-label]="'Win probabilities: home ' + (f.probHome | pct:0) + ', draw ' + (f.probDraw | pct:0) + ', away ' + (f.probAway | pct:0)">
              <i [style.width.%]="f.probHome * 100" style="background:var(--accent)"></i>
              <i [style.width.%]="f.probDraw * 100" style="background:var(--muted)"></i>
              <i [style.width.%]="f.probAway * 100" style="background:var(--warn)"></i>
            </div>
            <div class="row between mono small">
              <span>H {{ f.probHome | pct:0 }}</span><span>D {{ f.probDraw | pct:0 }}</span><span>A {{ f.probAway | pct:0 }}</span>
            </div>
            <div class="row between small muted">
              <span>Exp. goals {{ f.expectedHomeGoals.toFixed(2) }} - {{ f.expectedAwayGoals.toFixed(2) }}</span>
              <span>O2.5 {{ f.probOver25 | pct:0 }} · BTTS {{ f.probBtts | pct:0 }}</span>
            </div>
          </a>
        }
      </div>
    </section>
  `,
  styles: [`
    .hero { padding: 18px 0 8px; }
    .lead { font-size: 1.1rem; color: var(--muted); max-width: 720px; }
    .feats { margin-top: 12px; }
    .fx { text-decoration: none; color: inherit; display: grid; gap: 10px; transition: transform .12s, border-color .12s; }
    .fx:hover { transform: translateY(-2px); border-color: var(--accent); }
    .teams { display: flex; gap: 10px; align-items: baseline; font-size: 1.1rem; flex-wrap: wrap; }
    .small { font-size: .8rem; }
  `],
})
export class HomeComponent implements OnInit {
  private api = inject(Api);
  readonly leagues = signal<League[]>([]);
  readonly fixtures = signal<FixtureView[]>([]);
  readonly league = signal('');
  readonly loading = signal(true);
  readonly error = signal('');

  ngOnInit(): void {
    this.api.leagues().subscribe({ next: (l) => this.leagues.set(l), error: () => undefined });
    this.load();
  }

  load(): void {
    this.loading.set(true);
    this.error.set('');
    this.api.fixtures(this.league() || null, 10).subscribe({
      next: (f) => { this.fixtures.set(f); this.loading.set(false); },
      error: () => { this.error.set('Could not load fixtures right now.'); this.loading.set(false); },
    });
  }
}
