import { useEffect, useRef } from "react";
import { X } from "lucide-react";

export default function Modal({ open, title, onClose, children, footer, wide = false }) {
  const ref = useRef(null);
  // Keep the latest onClose in a ref so the effect depends only on `open`. Depending on onClose would re-run it (and move
  // focus to the dialog) every time a parent re-renders with a new inline callback, i.e. after every keystroke in a field.
  const closeRef = useRef(onClose);
  closeRef.current = onClose;
  useEffect(() => {
    if (!open) return undefined;
    const onKey = (e) => { if (e.key === "Escape") closeRef.current?.(); };
    document.addEventListener("keydown", onKey);
    ref.current?.focus();
    return () => document.removeEventListener("keydown", onKey);
  }, [open]);
  if (!open) return null;
  return (
    <div className="fn-overlay" onMouseDown={(e) => { if (e.target === e.currentTarget) onClose?.(); }}>
      <div className={`fn-modal${wide ? " wide" : ""}`} role="dialog" aria-modal="true" aria-label={title} tabIndex={-1} ref={ref}>
        <div className="fn-modal-header">
          <h2>{title}</h2>
          <button type="button" className="fn-icon-btn" style={{ width: 34, height: 34 }} onClick={onClose} aria-label="Close"><X size={16} /></button>
        </div>
        <div className="fn-modal-body">{children}</div>
        {footer && <div className="fn-modal-footer">{footer}</div>}
      </div>
    </div>
  );
}

export function ConfirmDialog({ open, title, message, confirmLabel = "Confirm", danger = false, busy = false, onConfirm, onCancel, children }) {
  return (
    <Modal open={open} title={title} onClose={busy ? undefined : onCancel}
      footer={(
        <>
          <button type="button" className="btn btn-outline-secondary" onClick={onCancel} disabled={busy}>Cancel</button>
          <button type="button" className={`btn ${danger ? "btn-danger" : "btn-primary"}`} onClick={onConfirm} disabled={busy}>
            {busy ? "Working..." : confirmLabel}
          </button>
        </>
      )}>
      <p className="mb-2">{message}</p>
      {children}
    </Modal>
  );
}
