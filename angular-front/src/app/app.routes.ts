import { Routes } from '@angular/router';
import {Accounts} from './accounts/accounts';
import {BotUi} from './bot-ui/bot-ui';
import {Home} from './home/home';
import {Forbidden} from './forbidden/forbidden';
import {CreditNew} from './credit-new/credit-new';
import {MyCredits} from './my-credits/my-credits';
import {TelegramLink} from './telegram-link/telegram-link';
import {AdvisorCredits} from './advisor-credits/advisor-credits';
import {AdvisorDashboard} from './advisor-dashboard/advisor-dashboard';
import {AnalyticsDashboard} from './analytics-dashboard/analytics-dashboard';
import {roleGuard} from './guards/role-guard';
import {ROLE_CLIENT, ROLE_CONSEILLER} from './app.settings';

export const routes: Routes = [
  {path : "", component : Home, pathMatch : "full"},

  // Client space
  {path : "credit/new", component : CreditNew, canActivate : [roleGuard(ROLE_CLIENT)]},
  {path : "credit/mine", component : MyCredits, canActivate : [roleGuard(ROLE_CLIENT)]},
  {path : "telegram", component : TelegramLink, canActivate : [roleGuard(ROLE_CLIENT)]},

  // Advisor space
  {path : "advisor/credits", component : AdvisorCredits, canActivate : [roleGuard(ROLE_CONSEILLER)]},
  {path : "advisor/dashboard", component : AdvisorDashboard, canActivate : [roleGuard(ROLE_CONSEILLER)]},
  {path : "advisor/analytics", component : AnalyticsDashboard, canActivate : [roleGuard(ROLE_CONSEILLER)]},
  {path : "accounts", component : Accounts, canActivate : [roleGuard(ROLE_CONSEILLER)]},
  {path : "bot", component : BotUi, canActivate : [roleGuard(ROLE_CONSEILLER)]},

  {path : "forbidden", component : Forbidden},
  {path : "**", redirectTo : ""}
];
