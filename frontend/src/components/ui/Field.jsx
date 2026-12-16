import { useId } from "react";

/** Label + control + error/hint, wired for accessibility. Pass a render function to receive the generated id. */
export default function Field({ label, error, hint, children }) {
  const id = useId();
  return (
    <div className="mb-3">
      {label && <label className="form-label" htmlFor={id}>{label}</label>}
      {typeof children === "function" ? children({ id, "aria-invalid": error ? true : undefined, "aria-describedby": error ? `${id}-err` : undefined }) : children}
      {error ? <div className="fn-field-error" id={`${id}-err`} role="alert">{error}</div> : hint ? <div className="fn-field-hint">{hint}</div> : null}
    </div>
  );
}
