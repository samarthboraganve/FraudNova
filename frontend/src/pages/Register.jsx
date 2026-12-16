import { useState } from "react";
import { Link, Navigate, useNavigate } from "react-router-dom";
import { ShieldCheck } from "lucide-react";
import { useAuth } from "../auth/AuthContext";
import { authApi } from "../api/services";
import { toApiError } from "../api/client";
import { homePathFor } from "../components/layout/navigation";
import Field from "../components/ui/Field";
import { InlineError } from "../components/ui/States";

export function validateRegistration({ fullName, email, password, confirm }) {
  const e = {};
  if (!fullName.trim()) e.fullName = "Enter your full name";
  if (!email.trim()) e.email = "Enter your email";
  else if (!/^\S+@\S+\.\S+$/.test(email.trim())) e.email = "Enter a valid email address";
  if (password.length < 8 || password.length > 72) e.password = "Use 8 to 72 characters";
  else if (!/[A-Za-z]/.test(password) || !/\d/.test(password)) e.password = "Include at least one letter and one digit";
  if (confirm !== password) e.confirm = "Passwords do not match";
  return e;
}

export default function Register() {
  const { isAuthenticated, user } = useAuth();
  const navigate = useNavigate();
  const [form, setForm] = useState({ fullName: "", email: "", password: "", confirm: "" });
  const [errors, setErrors] = useState({});
  const [serverError, setServerError] = useState("");
  const [busy, setBusy] = useState(false);

  if (isAuthenticated) return <Navigate to={homePathFor(user)} replace />;
  const set = (field) => (e) => setForm((f) => ({ ...f, [field]: e.target.value }));

  const submit = async (e) => {
    e.preventDefault();
    const next = validateRegistration(form);
    setErrors(next);
    setServerError("");
    if (Object.keys(next).length) return;
    setBusy(true);
    try {
      await authApi.register({ fullName: form.fullName.trim(), email: form.email.trim(), password: form.password });
      navigate("/login", { replace: true, state: { registeredEmail: form.email.trim() } });
    } catch (err) {
      const apiError = toApiError(err);
      if (apiError.status === 409) setErrors({ email: apiError.message });
      else if (apiError.fieldErrors && Object.keys(apiError.fieldErrors).length) setErrors(apiError.fieldErrors);
      else setServerError(apiError.message);
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="fn-auth">
      <section className="fn-auth-brand" aria-hidden="true">
        <div className="fn-brand"><span className="fn-brand-mark"><ShieldCheck size={20} color="#fff" /></span><span>FraudNova</span></div>
        <div>
          <h1>Create your account in a minute.</h1>
          <p>You get a synthetic payment account so you can create transactions and watch the fraud engine score them.</p>
        </div>
        <small style={{ color: "#5f719b" }}>Educational payment-fraud simulation</small>
      </section>
      <section className="fn-auth-form">
        <form onSubmit={submit} noValidate aria-label="Create account">
          <h2>Create account</h2>
          <p className="muted mb-4">New accounts get the standard user role.</p>
          <InlineError>{serverError}</InlineError>
          <div className={serverError ? "mt-3" : ""}>
            <Field label="Full name" error={errors.fullName}>
              {(p) => <input {...p} className={`form-control${errors.fullName ? " is-invalid" : ""}`} autoComplete="name" value={form.fullName} onChange={set("fullName")} />}
            </Field>
            <Field label="Email" error={errors.email}>
              {(p) => <input {...p} type="email" className={`form-control${errors.email ? " is-invalid" : ""}`} autoComplete="email" value={form.email} onChange={set("email")} />}
            </Field>
            <Field label="Password" error={errors.password} hint="8 to 72 characters with at least one letter and one digit">
              {(p) => <input {...p} type="password" className={`form-control${errors.password ? " is-invalid" : ""}`} autoComplete="new-password" value={form.password} onChange={set("password")} />}
            </Field>
            <Field label="Confirm password" error={errors.confirm}>
              {(p) => <input {...p} type="password" className={`form-control${errors.confirm ? " is-invalid" : ""}`} autoComplete="new-password" value={form.confirm} onChange={set("confirm")} />}
            </Field>
          </div>
          <button type="submit" className="btn btn-primary w-100" disabled={busy}>{busy ? "Creating account..." : "Create account"}</button>
          <p className="mt-4 mb-0">Already registered? <Link to="/login">Sign in</Link></p>
        </form>
      </section>
    </div>
  );
}
