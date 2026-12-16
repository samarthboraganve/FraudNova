import { useState } from "react";
import { Link, Navigate, useLocation, useNavigate } from "react-router-dom";
import { Eye, EyeOff, Lock, ShieldCheck, Sparkles, Zap } from "lucide-react";
import { NOTICE_KEY, useAuth } from "../auth/AuthContext";
import { toApiError } from "../api/client";
import { homePathFor } from "../components/layout/navigation";
import Field from "../components/ui/Field";
import { InlineError } from "../components/ui/States";

export default function Login() {
  const { login, isAuthenticated, user } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const from = location.state?.from;
  const [form, setForm] = useState({ email: location.state?.registeredEmail || "", password: "" });
  const [errors, setErrors] = useState({});
  const [serverError, setServerError] = useState("");
  const [show, setShow] = useState(false);
  const [busy, setBusy] = useState(false);
  const [notice] = useState(() => {
    const n = sessionStorage.getItem(NOTICE_KEY);
    if (n) sessionStorage.removeItem(NOTICE_KEY);
    return n || (location.state?.registeredEmail ? "Account created. Sign in to continue." : "");
  });

  if (isAuthenticated) return <Navigate to={from || homePathFor(user)} replace />;

  const set = (field) => (e) => setForm((f) => ({ ...f, [field]: e.target.value }));

  const submit = async (e) => {
    e.preventDefault();
    const next = {};
    if (!form.email.trim()) next.email = "Enter your email";
    else if (!/^\S+@\S+\.\S+$/.test(form.email.trim())) next.email = "Enter a valid email address";
    if (!form.password) next.password = "Enter your password";
    setErrors(next);
    setServerError("");
    if (Object.keys(next).length) return;

    setBusy(true);
    try {
      const signedIn = await login(form.email.trim(), form.password);
      navigate(from || homePathFor(signedIn), { replace: true });
    } catch (err) {
      const apiError = toApiError(err);
      setServerError(apiError.status === 401 ? "Invalid email or password." : apiError.message);
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="fn-auth">
      <section className="fn-auth-brand" aria-hidden="true">
        <div className="fn-brand"><span className="fn-brand-mark"><ShieldCheck size={20} color="#fff" /></span><span>FraudNova</span></div>
        <div>
          <h1>Catch suspicious payments before they cost money.</h1>
          <p>Rules, machine learning and human investigation in one platform: every decision comes with a reason.</p>
          <ul className="fn-auth-points">
            <li><Zap size={18} /> Transactions are scored within seconds of being created</li>
            <li><Sparkles size={18} /> Explainable risk: see which signals drove each score</li>
            <li><Lock size={18} /> Synthetic data only: no real cards, accounts or money</li>
          </ul>
        </div>
        <small style={{ color: "#5f719b" }}>Educational payment-fraud simulation</small>
      </section>
      <section className="fn-auth-form">
        <form onSubmit={submit} noValidate aria-label="Sign in">
          <h2>Welcome back</h2>
          <p className="muted mb-4">Sign in to your FraudNova workspace.</p>
          {notice && <div className="fn-alert info mb-3" role="status">{notice}</div>}
          <InlineError>{serverError}</InlineError>
          <div className={serverError ? "mt-3" : ""}>
            <Field label="Email" error={errors.email}>
              {(p) => <input {...p} type="email" className={`form-control${errors.email ? " is-invalid" : ""}`} autoComplete="username" value={form.email} onChange={set("email")} />}
            </Field>
            <Field label="Password" error={errors.password}>
              {(p) => (
                <div className="input-group">
                  <input {...p} type={show ? "text" : "password"} className={`form-control${errors.password ? " is-invalid" : ""}`} autoComplete="current-password" value={form.password} onChange={set("password")} />
                  <button type="button" className="btn btn-outline-secondary" onClick={() => setShow((s) => !s)} aria-label={show ? "Hide password" : "Show password"}>
                    {show ? <EyeOff size={16} /> : <Eye size={16} />}
                  </button>
                </div>
              )}
            </Field>
          </div>
          <button type="submit" className="btn btn-primary w-100 mt-2" disabled={busy}>{busy ? "Signing in..." : "Sign in"}</button>
          <p className="mt-4 mb-0">New here? <Link to="/register">Create an account</Link></p>
          <p className="fn-sim-note">This is a simulation. Do not enter real banking credentials.</p>
        </form>
      </section>
    </div>
  );
}
