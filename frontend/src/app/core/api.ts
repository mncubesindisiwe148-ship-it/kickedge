import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

export interface Helpline { name: string; phone: string | null; url: string | null; note: string | null; }
export interface Meta {
  appName: string; minAge: number; bookmakers: string[]; limits: Record<string, number>;
  disclaimer: string; helplines: Helpline[];
}
export interface UserView {
  id: number; email: string; displayName: string; role: string; plan: string;
  coolingOffUntil: string | null; selfExcludedUntil: string | null; analysesRemainingToday: number;
}
export interface AuthResponse { token: string; user: UserView; }
export interface League { code: string; name: string; country: string | null; teams: number; matches: number; }
export interface Scoreline { home: number; away: number; probability: number; }
export interface ModelOutput {
  league: string; home: string; away: string; expectedHomeGoals: number; expectedAwayGoals: number;
  markets: Record<string, number>; topScores: Scoreline[]; grid: number[][]; gridOther: number;
  homeGames: number; awayGames: number; warnings: string[];
}
export interface FixtureView {
  id: number; league: string; leagueName: string; kickoff: string; home: string; away: string;
  status: string; homeGoals: number | null; awayGoals: number | null;
  probHome: number; probDraw: number; probAway: number; probOver25: number; probBtts: number;
  expectedHomeGoals: number; expectedAwayGoals: number;
}
export interface OddsSnapshot { bookmaker: string; lines: Record<string, number>; updatedAt: string | null; note: string; }
export interface FixtureDetail { fixture: FixtureView; model: ModelOutput; odds?: OddsSnapshot; }
export interface TeamRating { team: string; attack: number; defence: number; netRating: number; games: number; }
export interface OddsLine { marketKey: string; odds: number; }
export interface EvaluateRequest {
  fixtureId?: number | null; league?: string | null; home?: string | null; away?: string | null;
  bookmaker: string; lines: OddsLine[]; bankroll?: number | null;
}
export interface LineResult {
  marketKey: string; label: string; odds: number; modelProbability: number; pushProbability: number;
  modelFairOdds: number; impliedProbability: number; marketFairProbability: number | null;
  modelVsMarket: number | null; expectedValue: number; stressTestedEv: number | null;
  kellyFull: number; suggestedStake: number | null; verdict: 'VALUE' | 'LEAN' | 'PASS'; notes: string[];
}
export interface GroupResult { group: string; label: string; overroundPct: number; complete: boolean; }
export interface EvaluateResponse {
  model: ModelOutput; bookmaker: string; lines: LineResult[]; groups: GroupResult[];
  analysesRemainingToday: number; warnings: string[]; disclaimer: string;
}
export interface SlipLeg { label: string; fixtureKey: string | null; odds: number; probability: number; }
export interface SlipImpact { index: number; label: string; legExpectedValue: number; slipEvWithout: number; evGain: number; }
export interface SlipResponse {
  legs: number; combinedOdds: number; combinedProbability: number; fairOdds: number; expectedValue: number;
  impliedProbability: number; probabilityEdge: number; oneIn: number; sameFixtureLegs: boolean;
  impacts: SlipImpact[]; weakestLeg: number | null; warnings: string[];
}
export interface CreateBet {
  leagueCode?: string | null; homeTeam?: string | null; awayTeam?: string | null; marketKey: string;
  selectionLabel: string; bookmaker: string; odds: number; stake: number;
  modelProbability?: number | null; note?: string | null;
}
export interface Bet {
  id: number; leagueCode: string | null; homeTeam: string | null; awayTeam: string | null; marketKey: string;
  selectionLabel: string; bookmaker: string; odds: number; stake: number; modelProbability: number | null;
  status: 'OPEN' | 'WON' | 'LOST' | 'VOID'; closingOdds: number | null; placedAt: string;
  settledAt: string | null; note: string | null; profit: number;
}
export interface CurvePoint { at: string; cumulativeProfit: number; }
export interface BetStats {
  totalBets: number; openBets: number; settledBets: number; wins: number; losses: number; voids: number;
  stakedSettled: number; returned: number; profit: number; roiPct: number | null; hitRatePct: number | null;
  averageOdds: number | null; averageModelEdgePct: number | null; averageClvPct: number | null;
  openExposure: number; curve: CurvePoint[];
}
export interface LimitView {
  period: 'DAILY' | 'WEEKLY' | 'MONTHLY'; amount: number | null; pendingAmount: number | null;
  pendingRemoval: boolean; pendingFrom: string | null; staked: number;
}
export interface SafePlay {
  limits: LimitView[]; coolingOffUntil: string | null; selfExcludedUntil: string | null;
  helplines: Helpline[]; note: string;
}
export interface CalibrationBucket { lower: number; upper: number; meanPredicted: number; observedFrequency: number; count: number; }
export interface TrackRecord {
  sample: number; brierScore: number; baselineBrier: number; skillScore: number; logLoss: number;
  topPickAccuracy: number; calibration: CalibrationBucket[]; asOf: string; explanation: string;
}
export interface ImportReport { inserted: number; updated: number; skipped: number; errors: string[]; }
export interface AdminUser { id: number; email: string; displayName: string; role: string; plan: string; enabled: boolean; createdAt: string; }
export interface NewsItem { title: string; url: string; source: string; published: string; }
@Injectable({ providedIn: 'root' })
export class Api {
  private http = inject(HttpClient);

  meta(): Observable<Meta> { return this.http.get<Meta>('/api/meta'); }
  refreshFeed(): Observable<{ started: boolean }> { return this.http.post<{ started: boolean }>('/api/feed/refresh', {}); }
    news(teams: string[]): Observable<Record<string, NewsItem[]>> {
    let params = new HttpParams();
    for (const t of teams) { params = params.append('team', t); }
    return this.http.get<Record<string, NewsItem[]>>('/api/news', { params });
  }
  leagues(): Observable<League[]> { return this.http.get<League[]>('/api/leagues'); }
  teams(league: string): Observable<string[]> { return this.http.get<string[]>(`/api/leagues/${encodeURIComponent(league)}/teams`); }
  ratings(league: string): Observable<TeamRating[]> { return this.http.get<TeamRating[]>(`/api/leagues/${encodeURIComponent(league)}/ratings`); }
  fixtures(league: string | null, days: number): Observable<FixtureView[]> {
    let params = new HttpParams().set('days', days);
    if (league) { params = params.set('league', league); }
    return this.http.get<FixtureView[]>('/api/fixtures', { params });
  }
  fixture(id: number): Observable<FixtureDetail> { return this.http.get<FixtureDetail>(`/api/fixtures/${id}`); }
  matchup(league: string, home: string, away: string): Observable<ModelOutput> {
    return this.http.get<ModelOutput>('/api/model/matchup', { params: { league, home, away } });
  }
  trackRecord(): Observable<TrackRecord> { return this.http.get<TrackRecord>('/api/track-record'); }

  evaluate(req: EvaluateRequest): Observable<EvaluateResponse> { return this.http.post<EvaluateResponse>('/api/analysis/evaluate', req); }
  slip(legs: SlipLeg[]): Observable<SlipResponse> { return this.http.post<SlipResponse>('/api/slip/evaluate', { legs }); }

  bets(): Observable<Bet[]> { return this.http.get<Bet[]>('/api/bets'); }
  betStats(): Observable<BetStats> { return this.http.get<BetStats>('/api/bets/stats'); }
  createBet(b: CreateBet): Observable<Bet> { return this.http.post<Bet>('/api/bets', b); }
  settleBet(id: number, status: string, closingOdds: number | null): Observable<Bet> {
    return this.http.put<Bet>(`/api/bets/${id}/settle`, { status, closingOdds });
  }
  deleteBet(id: number): Observable<void> { return this.http.delete<void>(`/api/bets/${id}`); }

  safePlay(): Observable<SafePlay> { return this.http.get<SafePlay>('/api/safe-play'); }
  setLimit(period: string, amount: number | null): Observable<SafePlay> { return this.http.put<SafePlay>('/api/safe-play/limits', { period, amount }); }
  coolOff(days: number): Observable<SafePlay> { return this.http.post<SafePlay>('/api/safe-play/cooling-off', { days }); }
  selfExclude(days: number): Observable<SafePlay> { return this.http.post<SafePlay>('/api/safe-play/self-exclude', { days, confirm: true }); }

  adminUsers(): Observable<AdminUser[]> { return this.http.get<AdminUser[]>('/api/admin/users'); }
  adminUpdateUser(id: number, body: { plan?: string; enabled?: boolean }): Observable<AdminUser> { return this.http.put<AdminUser>(`/api/admin/users/${id}`, body); }
  adminPending(): Observable<FixtureView[]> { return this.http.get<FixtureView[]>('/api/admin/fixtures/pending'); }
  adminSetResult(id: number, homeGoals: number, awayGoals: number): Observable<void> {
    return this.http.put<void>(`/api/admin/fixtures/${id}/result`, { homeGoals, awayGoals });
  }
  adminImport(kind: 'results' | 'fixtures', csv: string, league: string): Observable<ImportReport> {
    let params = new HttpParams();
    if (league.trim()) { params = params.set('league', league.trim()); }
    return this.http.post<ImportReport>(`/api/admin/import/${kind}`, csv, { params, headers: { 'Content-Type': 'text/plain' } });
  }
  adminRefit(): Observable<void> { return this.http.post<void>('/api/admin/refit', {}); }
}
