import { Injectable, effect, signal } from '@angular/core';
import { SlipLeg } from './api';

const KEY = 'ke.slip';

function load(): SlipLeg[] {
  try {
    const raw = localStorage.getItem(KEY);
    const parsed: unknown = raw ? JSON.parse(raw) : [];
    return Array.isArray(parsed) ? (parsed as SlipLeg[]).slice(0, 20) : [];
  } catch {
    return [];
  }
}

/** The accumulator being built, kept across pages and reloads. */
@Injectable({ providedIn: 'root' })
export class SlipStore {
  readonly legs = signal<SlipLeg[]>(load());

  constructor() {
    effect(() => {
      const value = this.legs();
      try { localStorage.setItem(KEY, JSON.stringify(value)); } catch { /* ignore */ }
    });
  }

  add(leg: SlipLeg): void {
    this.legs.update((l) => (l.length >= 20 ? l : [...l, leg]));
  }

  has(label: string): boolean {
    return this.legs().some((l) => l.label === label);
  }

  remove(index: number): void {
    this.legs.update((l) => l.filter((_, i) => i !== index));
  }

  clear(): void {
    this.legs.set([]);
  }
}
