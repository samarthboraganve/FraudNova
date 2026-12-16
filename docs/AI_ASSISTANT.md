# AI investigation assistant: design and privacy controls

**What it is.** A button on the investigation page ("Generate explanation") that writes a short, plain-language briefing for a
fraud analyst: what happened, the strongest signals, and a checklist of next steps. **It is advisory only.** It never changes a
score, a decision or a case; only an analyst can set a verdict.

```mermaid
sequenceDiagram
    participant UI as Investigation page
    participant FS as fraud-service
    participant ML as ml-service
    participant LLM as External LLM (optional)
    UI->>FS: POST /api/fraud/assessments/{txn}/assistant  (analyst/admin only)
    FS->>FS: load stored assessment + stored ML features, write audit row ASSISTANT_USED
    FS->>ML: scores, rule matches, feature vector (no names, notes or card data)
    ML->>ML: SHAP explanation, deterministic findings and checklist
    alt provider = template (default)
        ML-->>FS: local narrative
    else provider = anthropic AND key AND explicit consent
        ML->>LLM: STRICTLY redacted, pseudonymised context only
        LLM-->>ML: 3-5 sentence narrative (cleaned, length-limited)
        ML-->>FS: narrative (falls back to template on any failure)
    end
    FS-->>UI: narrative, key findings, suggested steps, provider, redaction level, disclaimer
```

## Privacy controls

| Control | How it works |
|---|---|
| **Local by default** | `ASSISTANT_PROVIDER=template` produces the briefing inside the ML service. Nothing leaves your machine. |
| **Three-key opt-in for external AI** | An external model is used only when `ASSISTANT_PROVIDER=anthropic` **and** `ANTHROPIC_API_KEY` is set **and** `ASSISTANT_ALLOW_EXTERNAL=true`. Missing any one: the local template runs and the response says why (`providerNote`). |
| **Pseudonymised identifiers** | Transaction and account ids are replaced by keyed hashes (`TXN-1a2b3c4d`, HMAC-SHA256 with `ASSISTANT_PSEUDONYM_SALT`). They are stable within a deployment and cannot be reversed without the salt. |
| **No exact amounts** | The amount becomes a band ("5,000 to 50,000"); the ratio to the account's average is kept because it is the useful signal. |
| **No free text** | Rule *detail* text (it contains amounts and countries), case notes, names, emails, merchant names and card data are never part of the context. Only rule codes and points, anonymous features and SHAP factors. |
| **Data, not instructions** | The system prompt tells the model to treat the input strictly as data, to ignore instructions inside it, not to invent facts, not to output personal data and not to issue a final verdict. There is no user-supplied free text in the prompt to inject into. |
| **Output hygiene** | The reply is stripped of control characters, limited to 1,500 characters and rendered by the UI as plain text (never as HTML). |
| **Graceful failure** | Timeout, HTTP error or empty reply: the local template is used (`provider: template`, with a note). The investigation screen never breaks. |
| **Role-restricted and audited** | Only `ADMIN` and `FRAUD_ANALYST` can call it; every use writes `ASSISTANT_USED` (who, which transaction, provider, redaction level) to `fraud_db.audit_logs`. |
| **Transparency in the UI** | Before use the page states what the assistant can see; after use it shows provider, redaction level and model, plus a disclaimer. |
| **Kill switch** | `ASSISTANT_ENABLED=false` (fraud-service) disables the endpoint (HTTP 503). |

## What an external model would receive (STRICT)

```json
{ "transaction": "TXN-5e1c7a90", "account": "ACC-91d2f0aa", "finalScore": 72, "riskCategory": "HIGH", "decision": "REVIEW",
  "ruleScore": 45, "mlProbability": 0.91, "amount": "over 50,000", "amountVsAccountAverage": 12.4,
  "hourOfDayUtc": 3, "dayOfWeek": 5, "transactionsLast10Min": 6, "transactionsLastHour": 7, "transactionsLast24h": 9,
  "failedAttemptsLastHour": 3, "newDevice": true, "countryDiffersFromHistory": true, "merchantCategory": "ELECTRONICS",
  "ruleMatches": [{"rule": "HIGH_AMOUNT", "points": 25}], "topFactors": [{"feature": "txnCount1h", "direction": "increases", "impactPercent": 52.4}] }
```

The test-suite asserts that none of the real ids, the exact amount, rule detail text or country names appear in what an external
provider is given (`ml-service/tests/test_assistant.py`).

## Honest limits

- Even pseudonymised behavioural data can be sensitive. Review your own policy before enabling an external provider, and read the
  provider's data-handling terms. The default is off for exactly this reason.
- A language model can phrase things confidently and be wrong. The structured parts (findings from rules and SHAP, the checklist) are
  deterministic and always shown; the narrative is a convenience.
- The external call path was tested against a mocked HTTP transport, not against the live API from this development environment.
- There is no rate limiting or cost cap on assistant calls yet; an analyst can click repeatedly.
