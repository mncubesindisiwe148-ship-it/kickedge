import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';

/**
 * PLACEHOLDER LEGAL COPY. It must be reviewed and replaced by a South African
 * lawyer (POPIA, consumer protection, gambling-advertising rules) before launch.
 */
@Component({
  selector: 'ke-legal',
  imports: [RouterLink],
  template: `
    <div class="stack legal">
      <h1>About, terms and privacy</h1>
      <div class="alert warn">
        Draft text. Have a qualified South African lawyer review and finalise it before this site is launched commercially.
      </div>

      <section class="card stack">
        <h2>What KickEdge is</h2>
        <p>
          KickEdge is an independent statistics tool. It estimates match probabilities from historical results and
          compares them with odds you type in. It does not place bets, hold money, or accept deposits. It is not
          affiliated with, endorsed by or connected to Betway, Hollywoodbets or any other bookmaker; those names are
          used only to describe where you may find the odds you enter.
        </p>
      </section>

      <section class="card stack">
        <h2>No guarantees</h2>
        <p>
          Predictions are estimates and can be wrong. The model only sees past scores, not injuries, line-ups,
          weather or motivation. Past performance does not guarantee future results. Bookmakers build in a margin,
          so most people lose money betting over time. Only stake money you can afford to lose, and only if you are
          18 or older. See <a routerLink="/safe-play">Safer play</a> for help.
        </p>
      </section>

      <section class="card stack">
        <h2>Terms of use</h2>
        <ul>
          <li>You must be 18 or older and legally allowed to bet where you live.</li>
          <li>You are responsible for every decision you make. KickEdge gives information, not advice.</li>
          <li>Do not scrape, resell or abuse the service. Accounts that do may be suspended.</li>
          <li>We may change or discontinue features, and we provide the service "as is".</li>
        </ul>
      </section>

      <section class="card stack">
        <h2>Privacy</h2>
        <p>
          We store your email, display name, a securely hashed password, the bets you choose to log and your safer-play
          settings, to run your account. We do not sell your data. Your browser keeps a sign-in token and your
          draft slip in local storage. You can ask us to delete your account and data at any time.
        </p>
        <p class="muted">Contact: add your support email and registered business details here.</p>
      </section>
    </div>
  `,
  styles: [`.legal ul { margin: 0; padding-left: 1.2rem; } .legal li { margin: 4px 0; }`],
})
export class LegalComponent {}
