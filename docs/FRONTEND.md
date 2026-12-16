# Frontend (React + Vite)

`cd frontend && npm install && npm run dev` serves http://localhost:5173; Vite forwards `/api` to the gateway (`VITE_PROXY_TARGET`,
default http://localhost:8080), so there is no CORS to configure. In Docker, nginx does the same job (see `nginx.conf`).
`npm test` runs 150+ tests (Vitest + Testing Library); `npm run build` produces `dist/`.

## Pages

| Route | Page | Who |
|---|---|---|
| `/login`, `/register` | Sign in, create account | public |
| `/admin` | **Admin Dashboard**: 8 headline numbers, risk-health gauge, trend chart, recent alerts | ADMIN, FRAUD_ANALYST |
| `/dashboard` | **Transaction Dashboard**: stats, status breakdown, recent transactions, New payment | everyone (a plain user sees their own data) |
| `/transactions` | **All Transactions**: search, status and date filters, paging, New payment | everyone |
| `/transactions/:id` | **Transaction Details**: payment, status timeline (auto-refreshes while analysing); staff also see assessment, matched rules, SHAP factors | owner or staff |
| `/alerts` | **Fraud Alerts** queue | staff |
| `/investigations/:transactionId` | **Fraud Investigation Details**: assessment, SHAP, AI assistant, case, notes, verdict | staff |
| `/analytics` | **Risk Analytics**: distributions, trend, rule hits, ML model health; rules and decision policy (admins edit) | staff |
| `/users` | **User Management**: search, roles, enable/disable | ADMIN |
| `/notifications` | **Notification Center** | everyone |
| `/profile` | **Profile & Settings**: name, password, table density, sign out | everyone |

## Design system

Inspired by the three reference screenshots (collapsible dark sidebar, search top bar, stat cards with icon chips, gauge with
contributor bars, trend chart with legend, tables with risk-score bars and status badges, an AI panel) but following the written
spec: dark navy sidebar, light content, **blue** accent, green/amber/orange/red risk colours.

- Tokens live in `src/styles/tokens.css`. **Change `--fn-accent` to re-theme everything** (for example `#f97316` for the orange of the
  first reference).
- Reusable components: `components/layout` (Sidebar, Topbar, AppLayout), `components/ui` (Card, StatCard, DataTable, Pagination,
  Badges, Modal/ConfirmDialog, Toast, Field, Segmented, States), `components/charts` (TrendChart, DonutGauge, DonutChart, BarList),
  `components/domain` (ShapFactors, RuleMatches, AssessmentSummary, NewPaymentModal, RulesPanel, PolicyPanel).
- Every data view has loading skeletons, an empty state and a retryable error state. A 503 is shown as "not available right now"
  (an optional service such as ML is offline), never as a session problem.

## How it talks to the backend

`src/api/client.js` (one Axios instance: attaches the token, signs the user out on a 401 from a protected endpoint, converts every
error to `{status, message, fieldErrors}`) and `src/api/services.js` (one function per endpoint). Pages use the `useAsync` hook, which
ignores responses that arrive after a newer request. Roles come from the signed-in user; routes are guarded by `ProtectedRoute`, but
the real enforcement is on the server.
