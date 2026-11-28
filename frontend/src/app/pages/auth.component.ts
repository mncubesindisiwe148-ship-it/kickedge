import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { AuthService } from '../core/auth.service';
import { errorText } from '../core/http.interceptor';

@Component({
  selector: 'ke-auth',
  imports: [FormsModule, RouterLink],
  template: `
    <div class="wrap">
      <form class="card stack" (ngSubmit)="submit()" #f="ngForm" novalidate>
        <h1>{{ register ? 'Create your account' : 'Welcome back' }}</h1>
        @if (register) {
          <div>
            <label for="dn">Display name</label>
            <input id="dn" name="displayName" [(ngModel)]="displayName" required maxlength="80" autocomplete="nickname">
          </div>
        }
        <div>
          <label for="em">Email</label>
          <input id="em" name="email" type="email" [(ngModel)]="email" required autocomplete="email">
        </div>
        <div>
          <label for="pw">Password</label>
          <input id="pw" name="password" type="password" [(ngModel)]="password" required [minlength]="register ? 10 : 1"
                 [attr.autocomplete]="register ? 'new-password' : 'current-password'">
          @if (register) { <small class="muted">At least 10 characters.</small> }
        </div>
        @if (register) {
          <label class="check">
            <input type="checkbox" name="adult" [(ngModel)]="adult" style="width:auto">
            <span>I am 18 or older and betting is legal where I live.</span>
          </label>
        }
        @if (error()) { <div class="alert error" role="alert">{{ error() }}</div> }
        <button type="submit" [disabled]="busy()">{{ busy() ? 'Please wait...' : register ? 'Create account' : 'Sign in' }}</button>
        <p class="muted">
          @if (register) { Already registered? <a routerLink="/login">Sign in</a> } @else { New here? <a routerLink="/register">Create a free account</a> }
        </p>
        @if (register) {
          <p class="muted small">By joining you accept the <a routerLink="/about">terms and privacy notice</a>.</p>
        }
      </form>
    </div>
  `,
  styles: [`
    .wrap { max-width: 440px; margin: 24px auto; }
    .check { display: flex; gap: 10px; align-items: flex-start; color: var(--text); font-size: .9rem; }
    .small { font-size: .8rem; }
  `],
})
export class AuthComponent {
  private auth = inject(AuthService);
  private router = inject(Router);
  private route = inject(ActivatedRoute);

  readonly register = this.route.snapshot.data['mode'] === 'register';
  readonly busy = signal(false);
  readonly error = signal('');
  email = '';
  password = '';
  displayName = '';
  adult = false;

  submit(): void {
    this.error.set('');
    if (!this.email.trim() || !this.password) {
      this.error.set('Enter your email and password.');
      return;
    }
    if (this.register) {
      if (!this.displayName.trim()) { this.error.set('Choose a display name.'); return; }
      if (this.password.length < 10) { this.error.set('Use at least 10 characters.'); return; }
      if (!this.adult) { this.error.set('You must confirm that you are 18 or older.'); return; }
    }
    this.busy.set(true);
    const call = this.register
      ? this.auth.register(this.email.trim(), this.password, this.displayName.trim(), this.adult)
      : this.auth.login(this.email.trim(), this.password);
    call.subscribe({
      next: () => { this.busy.set(false); void this.router.navigateByUrl('/analyze'); },
      error: (e: unknown) => { this.busy.set(false); this.error.set(errorText(e)); },
    });
  }
}
