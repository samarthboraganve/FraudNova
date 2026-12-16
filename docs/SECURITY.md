# Security overview

## Implemented

| Area | Control |
|---|---|
| Passwords | BCrypt (cost 10), 8-72 characters with a letter and a digit, never returned by any API; login spends equal time on unknown emails; same error for unknown email, wrong password and disabled account |
| Sessions | Stateless JWT (HS256, issuer-checked, 60 min). The secret must be 32+ characters, shorter ones stop the service at startup |
| Authorisation | Enforced **server-side in every service** (`@PreAuthorize`), not just hidden in the UI. The gateway also rejects missing/invalid tokens early. Plain users only ever see their own transactions (a foreign id returns 404, not 403, so existence is not revealed) |
| Identity | The payment account comes from the token, never from the request body |
| Input | Bean Validation on every request DTO, JSON-safe error bodies, no stack traces to clients, DB `CHECK`/`UNIQUE` constraints as a second line |
| Data protection | Only synthetic identifiers and masked display values; no card numbers, CVVs or bank credentials exist anywhere in the schema |
| Secrets | Environment only (`.env`, git-ignored); compose refuses to start without required secrets; no credentials in code or migrations |
| Database | One MySQL user per service, each limited to its own database |
| Messaging | Idempotent consumers, retry then dead-letter topics, events carry no personal data |
| Audit | Logins, role/status changes, password changes, rule/policy edits, alert/case actions and every assistant use are written to `audit_logs` |
| Browser | Same-origin API behind nginx/Vite proxy (no wildcard CORS); `X-Content-Type-Options`, `X-Frame-Options`, `Referrer-Policy` set; all user text rendered as text (React escapes), assistant output as plain text |
| ML service | Optional `X-API-Key` (constant-time compare), only numeric features accepted, strict validation; published on localhost only in Compose |
| AI assistant | See [AI_ASSISTANT.md](AI_ASSISTANT.md) |

## Known gaps (be upfront about these)

- **No TLS.** Everything is plain HTTP. Put a reverse proxy with HTTPS in front before any real deployment.
- **No rate limiting or account lockout** on login or the API (the gateway has no Redis-backed limiter yet).
- **Token revocation.** Disabling a user, or changing a password, does not invalidate tokens already issued; they expire after at most `JWT_EXPIRATION_MINUTES`. There is no refresh-token flow.
- **Token storage.** The web app keeps the token in `sessionStorage` (cleared when the tab closes). It is readable by any script running on the page, so XSS would expose it; httpOnly cookies would be stronger but need backend changes (CSRF protection etc.).
- **Kafka and MySQL inside Docker** use plaintext connections and the MySQL root password from `.env`; fine for a laptop, not for a shared network.
- **Shared JWT secret** across services (HS256). Asymmetric keys (RS256 with a JWKS endpoint) would avoid sharing a signing secret.
- **No dependency or container scanning** in CI yet, and no SBOM.
- **Audit logs** are ordinary rows: not tamper-evident.
- **Synthetic ML data.** The model's published metrics describe simulated fraud, not real-world performance.
