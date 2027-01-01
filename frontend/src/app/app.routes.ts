import { Routes } from '@angular/router';
import { authGuard, guestGuard, ownerGuard } from './core/auth.guards';
import { APP_NAME } from './core/app-info';

export const routes: Routes = [
  {
    path: 'entrar',
    title: `Entrar · ${APP_NAME}`,
    canActivate: [guestGuard],
    loadComponent: () => import('./features/auth/login-page').then((m) => m.LoginPage),
  },
  {
    path: 'esqueci-senha',
    title: `Esqueci minha senha · ${APP_NAME}`,
    canActivate: [guestGuard],
    loadComponent: () =>
      import('./features/auth/forgot-password-page').then((m) => m.ForgotPasswordPage),
  },
  {
    path: 'redefinir-senha',
    title: `Redefinir senha · ${APP_NAME}`,
    canActivate: [guestGuard],
    loadComponent: () =>
      import('./features/auth/reset-password-page').then((m) => m.ResetPasswordPage),
  },
  {
    path: 'termos',
    title: `Termos de uso · ${APP_NAME}`,
    loadComponent: () => import('./features/legal/terms').then((m) => m.TermosPage),
  },
  {
    path: 'privacidade',
    title: `Política de privacidade · ${APP_NAME}`,
    loadComponent: () =>
      import('./features/legal/privacy').then((m) => m.PrivacidadePage),
  },
  {
    path: '',
    canActivate: [authGuard],
    loadComponent: () => import('./layout/shell').then((m) => m.Shell),
    children: [
      {
        path: 'hoje',
        title: `Hoje · ${APP_NAME}`,
        loadComponent: () => import('./features/today/today-page').then((m) => m.TodayPage),
      },
      {
        path: 'funil',
        title: `Funil · ${APP_NAME}`,
        loadComponent: () => import('./features/funnel/funnel-page').then((m) => m.FunnelPage),
      },
      {
        path: 'alertas',
        title: `Alertas · ${APP_NAME}`,
        loadComponent: () => import('./features/alerts/alerts-page').then((m) => m.AlertsPage),
      },
      {
        path: 'clientes',
        title: `Clientes · ${APP_NAME}`,
        loadComponent: () =>
          import('./features/customers/customers-page').then((m) => m.CustomersPage),
      },
      {
        path: 'projetos',
        title: `Projetos · ${APP_NAME}`,
        loadComponent: () =>
          import('./features/projects/projects-page').then((m) => m.ProjectsPage),
      },
      {
        path: 'projetos/:id',
        title: `Projeto · ${APP_NAME}`,
        loadComponent: () =>
          import('./features/projects/project-detail-page').then((m) => m.ProjectDetailPage),
      },
      {
        path: 'conta',
        title: `Minha conta · ${APP_NAME}`,
        loadComponent: () => import('./features/account/account-page').then((m) => m.AccountPage),
      },
      {
        path: 'painel',
        title: `Painel · ${APP_NAME}`,
        canActivate: [ownerGuard],
        loadComponent: () =>
          import('./features/dashboard/dashboard-page').then((m) => m.DashboardPage),
      },
      {
        path: 'equipe',
        title: `Equipe · ${APP_NAME}`,
        canActivate: [ownerGuard],
        loadComponent: () => import('./features/team/team-page').then((m) => m.TeamPage),
      },
      {
        path: 'historico',
        title: `Histórico · ${APP_NAME}`,
        canActivate: [ownerGuard],
        loadComponent: () => import('./features/audit/audit-page').then((m) => m.AuditPage),
      },
      {
        path: 'configuracoes',
        title: `Configurações · ${APP_NAME}`,
        canActivate: [ownerGuard],
        loadComponent: () =>
          import('./features/settings/settings-page').then((m) => m.SettingsPage),
      },
      {
        path: 'negociacoes/:id',
        title: `Negociação · ${APP_NAME}`,
        loadComponent: () =>
          import('./features/opportunity/opportunity-detail-page').then(
            (m) => m.OpportunityDetailPage,
          ),
      },
      { path: '', pathMatch: 'full', redirectTo: 'hoje' },
    ],
  },
  { path: '**', redirectTo: '' },
];