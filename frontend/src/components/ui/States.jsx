import { AlertCircle, RefreshCw } from "lucide-react";

export function Loading({ label = "Loading..." }) {
  return (
    <div className="fn-state" role="status" aria-live="polite">
      <div className="fn-spinner" />
      <span>{label}</span>
    </div>
  );
}

/** error is { status, message } from toApiError. 503 means an optional service (ML, assistant) is offline. */
export function ErrorState({ error, onRetry, compact = false }) {
  const offline = error?.status === 503;
  return (
    <div className="fn-state" role="alert" style={compact ? { padding: "22px 12px" } : undefined}>
      <span className={`fn-chip ${offline ? "warning" : "danger"}`}><AlertCircle size={22} /></span>
      <h3>{offline ? "Not available right now" : "Something went wrong"}</h3>
      <p>{error?.message || "Unexpected error."}</p>
      {onRetry && (
        <button type="button" className="btn btn-outline-secondary btn-sm mt-2" onClick={() => onRetry()}>
          <RefreshCw size={14} /> Try again
        </button>
      )}
    </div>
  );
}

export function InlineError({ children }) {
  if (!children) return null;
  return <div className="fn-alert danger" role="alert"><AlertCircle size={18} style={{ flexShrink: 0, marginTop: 2 }} /><div>{children}</div></div>;
}
