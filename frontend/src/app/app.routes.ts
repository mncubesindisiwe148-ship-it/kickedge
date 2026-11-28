import { Routes } from '@angular/router';
import { requireAdmin, requireLogin } from './core/guards';

export const routes: Routes = [
  { path: '', title: 'KickEdge', loadComponent: () => import('./pages/home.component').then((m) => m.HomeComponent) },
  {
    path: 'analyze',
    title: 'Match analyzer | KickEdge',
    loadComponent: () => import('./pages/analyzer.component').then((m) => m.AnalyzerComponent),
  },
  {
    path: 'slip',
    title: 'Accumulator lab | KickEdge',
    loadComponent: () => import('./pages/slip.component').then((m) => m.SlipComponent),
  },
  {
    path: 'journal',
    title: 'Bet journal | KickEdge',
    canActivate: [requireLogin],
    loadComponent: () => import('./pages/journal.component').then((m) => m.JournalComponent),
  },
  {
    path: 'safe-play',
    title: 'Safer play | KickEdge',
    loadComponent: () => import('./pages/safe-play.component').then((m) => m.SafePlayComponent),
  },
  {
    path: 'track-record',
    title: 'Model track record | KickEdge',
    loadComponent: () => import('./pages/track-record.component').then((m) => m.TrackRecordComponent),
  },
  {
    path: 'about',
    title: 'About and legal | KickEdge',
    loadComponent: () => import('./pages/legal.component').then((m) => m.LegalComponent),
  },
  {
    path: 'login',
    title: 'Sign in | KickEdge',
    loadComponent: () => import('./pages/auth.component').then((m) => m.AuthComponent),
    data: { mode: 'login' },
  },
  {
    path: 'register',
    title: 'Create account | KickEdge',
    loadComponent: () => import('./pages/auth.component').then((m) => m.AuthComponent),
    data: { mode: 'register' },
  },
  {
    path: 'admin',
    title: 'Admin | KickEdge',
    canActivate: [requireAdmin],
    loadComponent: () => import('./pages/admin.component').then((m) => m.AdminComponent),
  },
  { path: '**', redirectTo: '' },
];
