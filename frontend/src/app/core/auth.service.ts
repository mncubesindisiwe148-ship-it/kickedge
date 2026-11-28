import { HttpClient } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { Observable, tap } from 'rxjs';
import { AuthResponse, UserView } from './api';

const TOKEN_KEY = 'ke.token';

function readToken(): string | null {
  try { return localStorage.getItem(TOKEN_KEY); } catch { return null; }
}
function writeToken(t: string | null): void {
  try {
    if (t) { localStorage.setItem(TOKEN_KEY, t); } else { localStorage.removeItem(TOKEN_KEY); }
  } catch { /* storage blocked: session lives in memory only */ }
}

@Injectable({ providedIn: 'root' })
export class AuthService {
  private http = inject(HttpClient);
  private router = inject(Router);

  readonly token = signal<string | null>(readToken());
  readonly user = signal<UserView | null>(null);
  readonly loggedIn = computed(() => this.token() !== null);
  readonly isAdmin = computed(() => this.user()?.role === 'ADMIN');

  /** Called once at start-up: restores the profile if a token is stored. */
  restore(): void {
    if (!this.token()) { return; }
    this.http.get<UserView>('/api/auth/me').subscribe({
      next: (u) => this.user.set(u),
      error: () => this.clear(),
    });
  }

  refreshUser(): void {
    if (!this.token()) { return; }
    this.http.get<UserView>('/api/auth/me').subscribe({ next: (u) => this.user.set(u), error: () => undefined });
  }

  login(email: string, password: string): Observable<AuthResponse> {
    return this.http.post<AuthResponse>('/api/auth/login', { email, password }).pipe(tap((r) => this.accept(r)));
  }

  register(email: string, password: string, displayName: string, confirmAdult: boolean): Observable<AuthResponse> {
    return this.http
      .post<AuthResponse>('/api/auth/register', { email, password, displayName, confirmAdult })
      .pipe(tap((r) => this.accept(r)));
  }

  logout(): void {
    this.clear();
    void this.router.navigateByUrl('/');
  }

  /** Used by the interceptor when the server says the token is no longer valid. */
  expire(): void {
    if (this.token()) {
      this.clear();
      void this.router.navigateByUrl('/login');
    }
  }

  private accept(r: AuthResponse): void {
    writeToken(r.token);
    this.token.set(r.token);
    this.user.set(r.user);
  }

  private clear(): void {
    writeToken(null);
    this.token.set(null);
    this.user.set(null);
  }
}
