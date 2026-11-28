import { Pipe, PipeTransform } from '@angular/core';

export function pct(v: number | null | undefined, digits = 1): string {
  return v === null || v === undefined || Number.isNaN(v) ? '-' : `${(v * 100).toFixed(digits)}%`;
}

export function signedPct(v: number | null | undefined, digits = 1): string {
  if (v === null || v === undefined || Number.isNaN(v)) { return '-'; }
  const s = (v * 100).toFixed(digits);
  return v > 0 ? `+${s}%` : `${s}%`;
}

export function rand(v: number | null | undefined): string {
  if (v === null || v === undefined || Number.isNaN(v)) { return '-'; }
  const sign = v < 0 ? '-' : '';
  return `${sign}R${Math.abs(v).toLocaleString('en-ZA', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`;
}

@Pipe({ name: 'pct' })
export class PctPipe implements PipeTransform {
  transform(v: number | null | undefined, digits = 1): string { return pct(v, digits); }
}

@Pipe({ name: 'spct' })
export class SignedPctPipe implements PipeTransform {
  transform(v: number | null | undefined, digits = 1): string { return signedPct(v, digits); }
}

@Pipe({ name: 'rand' })
export class RandPipe implements PipeTransform {
  transform(v: number | null | undefined): string { return rand(v); }
}

@Pipe({ name: 'odds' })
export class OddsPipe implements PipeTransform {
  transform(v: number | null | undefined): string {
    return v === null || v === undefined || Number.isNaN(v) ? '-' : v >= 999 ? '999+' : v.toFixed(2);
  }
}

export const FORMAT_PIPES = [PctPipe, SignedPctPipe, RandPipe, OddsPipe] as const;
