// app.routes.ts
import { Routes } from '@angular/router';
import { ChatUiComponent } from './chat-ui/chat-ui.component';
import { HomeComponent } from './home/home.component';
import { ReportsComponent } from './reports/reports.component';
import { HistoryComponent } from './history/history.component';
import { AuthComponent } from './auth/auth.component';

export const routes: Routes = [
  { path: '', redirectTo: 'home', pathMatch: 'full' },

  { path: 'home', component: HomeComponent },
  { path: 'agent', component: ChatUiComponent },
  { path: 'reports', component: ReportsComponent },
  { path: 'history', component: HistoryComponent },
  { path: 'auth', component: AuthComponent },

  { path: '**', redirectTo: 'home' }
];
