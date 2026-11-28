import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { Api, Meta } from './core/api';
import { AuthService } from './core/auth.service';
import { SlipStore } from './core/slip.store';

const AGE_KEY = 'ke.age18';

function ageConfirmed(): boolean {
  try { return localStorage.getItem(AGE_KEY) === '1'; } catch { return false; }
}

@Component({
  selector: 'ke-root',
  imports: [RouterOutlet, RouterLink, RouterLinkActive],
  template: `
    @if (!adult()) {
      <div class="gate" role="dialog" aria-modal="true" aria-labelledby="gate-title">
        <div class="card gate-card stack">
          <div class="brand big"><span class="logo" aria-hidden="true"></span> KickEdge</div>
          <h1 id="gate-title">Are you 18 or older?</h1>
          <p class="muted">
            KickEdge discusses gambling odds and is only for adults. By continuing you confirm you are at least
            18 years old and that betting is legal where you live.
          </p>
          <div class="row">
            <button type="button" (click)="confirmAdult()">Yes, I am 18 or older</button>
            <a class="btn ghost" href="https://www.responsiblegambling.org.za" rel="noopener">No, take me away</a>
          </div>
        </div>
      </div>
    } @else {
      <header class="top">
        <div class="container bar-inner">
          <a class="brand" routerLink="/" aria-label="KickEdge home"><span class="logo" aria-hidden="true"></span> KickEdge</a>
          <nav aria-label="Main">
            <a routerLink="/analyze" routerLinkActive="on">Analyzer</a>
            <a routerLink="/slip" routerLinkActive="on">Slip lab
              @if (slip.legs().length > 0) { <span class="count">{{ slip.legs().length }}</span> }
            </a>
            @if (auth.loggedIn()) { <a routerLink="/journal" routerLinkActive="on">Journal</a> }
            <a routerLink="/track-record" routerLinkActive="on">Track record</a>
            <a routerLink="/safe-play" routerLinkActive="on">Safer play</a>
            @if (auth.isAdmin()) { <a routerLink="/admin" routerLinkActive="on">Admin</a> }
          </nav>
          <div class="who">
            @if (auth.loggedIn()) {
              <span class="muted hide-sm">{{ auth.user()?.displayName }}</span>
              <button type="button" class="ghost small" (click)="auth.logout()">Sign out</button>
            } @else {
              <a class="btn ghost small" routerLink="/login">Sign in</a>
              <a class="btn small" routerLink="/register">Join free</a>
            }
          </div>
        </div>
      </header>

      <main class="container page"><router-outlet /></main>

      <footer class="foot">
        <div class="container stack">
          <p class="small-print">{{ disclaimer() }}</p>
          <p class="small-print">
            Gambling can be addictive. 18+. If betting is causing you harm, call the National Responsible
            Gambling Programme toll-free on 0800 006 008 or visit
            <a href="https://www.responsiblegambling.org.za" rel="noopener">responsiblegambling.org.za</a>.
          </p>
          <p class="small-print">
            <a routerLink="/about">About, terms and privacy</a> ·
            <a routerLink="/safe-play">Safer play tools</a> ·
            <a routerLink="/track-record">How accurate is the model?</a>
          </p>
        </div>
      </footer>
    }
  `,
  styles: [`
    .gate { position: fixed; inset: 0; display: grid; place-items: center; padding: 16px; background: rgba(4, 10, 7, .92); z-index: 50; }
    .gate-card { max-width: 480px; }
    .top { position: sticky; top: 0; z-index: 10; backdrop-filter: blur(10px); background: color-mix(in srgb, var(--bg) 82%, transparent); border-bottom: 1px solid var(--line); }
    .bar-inner { display: flex; align-items: center; gap: 18px; padding: 10px 0; flex-wrap: wrap; }
    nav { display: flex; gap: 4px; flex: 1; flex-wrap: wrap; }
    nav a { color: var(--muted); text-decoration: none; padding: 6px 10px; border-radius: 8px; font-weight: 600; font-size: .92rem; }
    nav a:hover { color: var(--text); }
    nav a.on { color: var(--text); background: var(--card); }
    .count { background: var(--accent); color: var(--accent-ink); border-radius: 999px; padding: 0 7px; font-size: .72rem; margin-left: 4px; font-weight: 800; }
    .who { display: flex; gap: 8px; align-items: center; }
    .brand { display: inline-flex; align-items: center; gap: 9px; font-weight: 850; font-size: 1.15rem; color: var(--text); text-decoration: none; letter-spacing: -.02em; }
    .brand.big { font-size: 1.4rem; }
    .logo { width: 22px; height: 22px; border-radius: 50%; border: 3px solid var(--accent); position: relative; display: inline-block; }
    .logo::after { content: ''; position: absolute; inset: 4px; background: var(--accent); border-radius: 50%; }
    .foot { border-top: 1px solid var(--line); padding: 28px 0 40px; background: var(--bg-2); }
    .small-print { font-size: .78rem; color: var(--muted); max-width: 900px; margin: 0; }
    @media (max-width: 720px) { .hide-sm { display: none; } }
  `],
})
export class AppComponent implements OnInit {
  readonly auth = inject(AuthService);
  readonly slip = inject(SlipStore);
  private api = inject(Api);

  readonly adult = signal(ageConfirmed());
  private meta = signal<Meta | null>(null);
  readonly disclaimer = computed(
    () => this.meta()?.disclaimer
      ?? 'KickEdge provides statistical estimates, not betting advice. 18+. It is independent of Betway and Hollywoodbets.',
  );

  ngOnInit(): void {
    this.auth.restore();
    this.api.meta().subscribe({ next: (m) => this.meta.set(m), error: () => undefined });
  }

  confirmAdult(): void {
    try { localStorage.setItem(AGE_KEY, '1'); } catch { /* remembered for this visit only */ }
    this.adult.set(true);
  }
}
