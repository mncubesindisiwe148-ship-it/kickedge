import { DatePipe } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Api, AdminUser, FixtureView, ImportReport } from '../core/api';
import { errorText } from '../core/http.interceptor';

@Component({
  selector: 'ke-admin',
  imports: [FormsModule, DatePipe],
  template: `
    <div class="stack">
      <h1>Admin</h1>
      @if (message()) { <div class="alert ok">{{ message() }}</div> }
      @if (error()) { <div class="alert error">{{ error() }}</div> }

      <div class="card stack">
        <h2>Import data (CSV)</h2>
        <p class="muted small">
          Football-data.co.uk layout. Results need <code>Date, HomeTeam, AwayTeam, FTHG, FTAG</code>; fixtures need
          <code>Date, HomeTeam, AwayTeam</code> (Time optional). Add a <code>Div</code> column or fill in the league code below.
          Confirm your data source's licence permits commercial use before importing.
        </p>
        <div class="grid three">
          <div><label for="lc">League code (if no Div column)</label><input id="lc" [(ngModel)]="league" placeholder="e.g. E0" maxlength="20"></div>
          <div>
            <label for="kd">Type</label>
            <select id="kd" [(ngModel)]="kind"><option value="results">Results</option><option value="fixtures">Upcoming fixtures</option></select>
          </div>
        </div>
                <div>
          <label for="csvfile">Choose a CSV file</label>
          <input id="csvfile" type="file" accept=".csv,.txt,text/csv" (change)="onFile($event)">
          @if (fileName()) {
            <p class="muted small">Loaded <strong>{{ fileName() }}</strong> ({{ rowCount() }} data rows). Pick the Type above, then click Import.</p>
          }
        </div>
        <textarea [(ngModel)]="csv" aria-label="CSV contents" placeholder="...or paste CSV text here"></textarea>
        <div class="row">
          <button type="button" [disabled]="busy() || !csv.trim()" (click)="runImport()">{{ busy() ? 'Importing...' : 'Import' }}</button>
          <button type="button" class="ghost" (click)="refit()">Refit models</button>
        </div>
        @if (report(); as r) {
          <div class="alert ok">Added {{ r.inserted }}, odds refreshed on {{ r.updated }}, skipped {{ r.skipped }}, {{ r.errors.length }} error(s).</div>
          @for (e of r.errors; track e) { <div class="alert warn small">{{ e }}</div> }
        }
      </div>

      <div class="card stack">
        <h2>Fixtures awaiting a result</h2>
        @if (pending().length === 0) { <p class="muted">Nothing to settle.</p> }
        @for (f of pending(); track f.id) {
          <div class="row between">
            <span>{{ f.leagueName }} · {{ f.kickoff | date: 'd MMM HH:mm' }} · <strong>{{ f.home }}</strong> v <strong>{{ f.away }}</strong></span>
            <span class="row">
              <input type="number" min="0" max="30" style="width:64px" [ngModel]="score[f.id + 'h']" (ngModelChange)="score[f.id + 'h'] = $event" [attr.aria-label]="'Home goals ' + f.home">
              <input type="number" min="0" max="30" style="width:64px" [ngModel]="score[f.id + 'a']" (ngModelChange)="score[f.id + 'a'] = $event" [attr.aria-label]="'Away goals ' + f.away">
              <button type="button" class="small" (click)="setResult(f)">Save</button>
            </span>
          </div>
        }
      </div>

      <div class="card stack">
        <h2>Users</h2>
        <div class="scroll-x">
          <table>
            <thead><tr><th>Email</th><th>Name</th><th>Role</th><th>Plan</th><th>Active</th></tr></thead>
            <tbody>
              @for (u of users(); track u.id) {
                <tr>
                  <td>{{ u.email }}</td><td>{{ u.displayName }}</td><td>{{ u.role }}</td>
                  <td>
                    <select [ngModel]="u.plan" (ngModelChange)="update(u, { plan: $event })" [attr.aria-label]="'Plan for ' + u.email" style="width:auto">
                      <option value="FREE">FREE</option><option value="PRO">PRO</option>
                    </select>
                  </td>
                  <td><input type="checkbox" style="width:auto" [checked]="u.enabled" (change)="update(u, { enabled: !u.enabled })" [attr.aria-label]="'Enabled ' + u.email"></td>
                </tr>
              }
            </tbody>
          </table>
        </div>
      </div>
    </div>
  `,
  styles: [`.small { font-size: .82rem; } code { background: var(--bg-2); padding: 1px 5px; border-radius: 4px; }`],
})
export class AdminComponent implements OnInit {
  private api = inject(Api);
  readonly users = signal<AdminUser[]>([]);
  readonly pending = signal<FixtureView[]>([]);
  readonly report = signal<ImportReport | null>(null);
  readonly message = signal('');
  readonly error = signal('');
  readonly busy = signal(false);
  readonly fileName = signal('');
  readonly rowCount = signal(0);
  score: Record<string, number | null> = {};
  csv = '';
  league = '';
  kind: 'results' | 'fixtures' = 'results';

  ngOnInit(): void { this.reload(); }

  reload(): void {
    this.api.adminUsers().subscribe({ next: (u) => this.users.set(u), error: (e: unknown) => this.error.set(errorText(e)) });
    this.api.adminPending().subscribe({ next: (p) => this.pending.set(p), error: () => undefined });
  }

    onFile(ev: Event): void {
    const input = ev.target as HTMLInputElement;
    const file = input.files?.[0];
    if (!file) { return; }
    this.error.set('');
    this.report.set(null);
    if (file.size > 5_000_000) {
      this.error.set('That file is over 5 MB. Split it into smaller files.');
      input.value = '';
      return;
    }
    file.text().then(
      (text) => {
        this.csv = text;
        this.fileName.set(file.name);
        this.rowCount.set(Math.max(0, text.split(/\r?\n/).filter((l) => l.trim() !== '').length - 1));
      },
      () => this.error.set('Could not read that file.'),
    );
  }
  
  runImport(): void {
    this.busy.set(true);
    this.error.set('');
    this.api.adminImport(this.kind, this.csv, this.league).subscribe({
      next: (r) => { this.report.set(r); this.busy.set(false); this.reload(); },
      error: (e: unknown) => { this.error.set(errorText(e)); this.busy.set(false); },
    });
  }

  refit(): void {
    this.api.adminRefit().subscribe({ next: () => this.message.set('Models will refit on next use.'), error: (e: unknown) => this.error.set(errorText(e)) });
  }

  setResult(f: FixtureView): void {
    const h = this.score[f.id + 'h'];
    const a = this.score[f.id + 'a'];
    if (h === null || h === undefined || a === null || a === undefined) { this.error.set('Enter both scores.'); return; }
    this.api.adminSetResult(f.id, Number(h), Number(a)).subscribe({
      next: () => { this.message.set('Result saved and model refitted.'); this.reload(); },
      error: (e: unknown) => this.error.set(errorText(e)),
    });
  }

  update(u: AdminUser, body: { plan?: string; enabled?: boolean }): void {
    this.api.adminUpdateUser(u.id, body).subscribe({
      next: (r) => this.users.update((list) => list.map((x) => (x.id === r.id ? r : x))),
      error: (e: unknown) => { this.error.set(errorText(e)); this.reload(); },
    });
  }
}
