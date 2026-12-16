import { useState } from "react";
import { LogOut } from "lucide-react";
import { usersApi } from "../api/services";
import { toApiError } from "../api/client";
import { useAuth } from "../auth/AuthContext";
import PageHeader from "../components/ui/PageHeader";
import Card from "../components/ui/Card";
import Field from "../components/ui/Field";
import Segmented from "../components/ui/Segmented";
import { Badge } from "../components/ui/Badges";
import { InlineError } from "../components/ui/States";
import { useToast } from "../components/ui/Toast";
import { ROLE_LABELS } from "../utils/risk";
import { formatDateTime } from "../utils/format";
import { getDensity, setDensity } from "../utils/preferences";

export function validatePasswordChange({ current, next, confirm }) {
  const e = {};
  if (!current) e.current = "Enter your current password";
  if (next.length < 8 || next.length > 72) e.next = "Use 8 to 72 characters";
  else if (!/[A-Za-z]/.test(next) || !/\d/.test(next)) e.next = "Include at least one letter and one digit";
  else if (next === current) e.next = "Choose a different password from the current one";
  if (confirm !== next) e.confirm = "Passwords do not match";
  return e;
}

export default function Profile() {
  const { user, updateUser, logout } = useAuth();
  const toast = useToast();
  const [name, setName] = useState(user.fullName);
  const [nameError, setNameError] = useState("");
  const [savingName, setSavingName] = useState(false);
  const [pw, setPw] = useState({ current: "", next: "", confirm: "" });
  const [pwErrors, setPwErrors] = useState({});
  const [pwServerError, setPwServerError] = useState("");
  const [savingPw, setSavingPw] = useState(false);
  const [density, setDensityState] = useState(getDensity());

  const saveName = async (e) => {
    e.preventDefault();
    if (!name.trim()) { setNameError("Enter your name"); return; }
    setNameError("");
    setSavingName(true);
    try {
      updateUser(await usersApi.updateMe(name.trim()));
      toast.success("Profile updated.");
    } catch (err) { setNameError(toApiError(err).message); } finally { setSavingName(false); }
  };

  const savePassword = async (e) => {
    e.preventDefault();
    const next = validatePasswordChange(pw);
    setPwErrors(next);
    setPwServerError("");
    if (Object.keys(next).length) return;
    setSavingPw(true);
    try {
      await usersApi.changePassword(pw.current, pw.next);
      setPw({ current: "", next: "", confirm: "" });
      toast.success("Password changed.");
    } catch (err) {
      const apiError = toApiError(err);
      if (apiError.status === 400 && /current password/i.test(apiError.message)) setPwErrors({ current: apiError.message });
      else setPwServerError(apiError.message);
    } finally { setSavingPw(false); }
  };

  const setP = (field) => (e) => setPw((p) => ({ ...p, [field]: e.target.value }));

  return (
    <>
      <PageHeader title="Profile & Settings" subtitle="Your account, security and display preferences" />
      <div className="fn-grid two">
        <div className="fn-stack">
          <Card title="Profile">
            <form onSubmit={saveName} noValidate>
              <Field label="Full name" error={nameError}>
                {(p) => <input {...p} className={`form-control${nameError ? " is-invalid" : ""}`} maxLength={120} value={name} onChange={(e) => setName(e.target.value)} />}
              </Field>
              <button type="submit" className="btn btn-primary" disabled={savingName || name.trim() === user.fullName}>{savingName ? "Saving..." : "Save changes"}</button>
            </form>
          </Card>
          <Card title="Account">
            <dl className="fn-kv">
              <dt>Email</dt><dd>{user.email}</dd>
              <dt>Payment account</dt><dd className="mono">{user.accountRef}</dd>
              <dt>Roles</dt><dd className="d-flex gap-1 flex-wrap">{user.roles.map((r) => <Badge key={r} tone={r === "ADMIN" ? "danger" : r === "FRAUD_ANALYST" ? "info" : "neutral"}>{ROLE_LABELS[r] || r}</Badge>)}</dd>
              <dt>Last sign-in</dt><dd>{formatDateTime(user.lastLoginAt)}</dd>
              <dt>Member since</dt><dd>{formatDateTime(user.createdAt)}</dd>
            </dl>
          </Card>
        </div>
        <div className="fn-stack">
          <Card title="Change password">
            <form onSubmit={savePassword} noValidate>
              <InlineError>{pwServerError}</InlineError>
              <div className={pwServerError ? "mt-3" : ""}>
                <Field label="Current password" error={pwErrors.current}>{(p) => <input {...p} type="password" autoComplete="current-password" className={`form-control${pwErrors.current ? " is-invalid" : ""}`} value={pw.current} onChange={setP("current")} />}</Field>
                <Field label="New password" error={pwErrors.next} hint="8 to 72 characters with at least one letter and one digit">{(p) => <input {...p} type="password" autoComplete="new-password" className={`form-control${pwErrors.next ? " is-invalid" : ""}`} value={pw.next} onChange={setP("next")} />}</Field>
                <Field label="Confirm new password" error={pwErrors.confirm}>{(p) => <input {...p} type="password" autoComplete="new-password" className={`form-control${pwErrors.confirm ? " is-invalid" : ""}`} value={pw.confirm} onChange={setP("confirm")} />}</Field>
              </div>
              <button type="submit" className="btn btn-primary" disabled={savingPw}>{savingPw ? "Changing..." : "Change password"}</button>
            </form>
          </Card>
          <Card title="Preferences">
            <p className="muted">Table density</p>
            <Segmented label="Table density" value={density} onChange={(d) => { setDensity(d); setDensityState(d); }}
              options={[{ value: "comfortable", label: "Comfortable" }, { value: "compact", label: "Compact" }]} />
          </Card>
          <Card title="Session">
            <p className="muted">Sessions end automatically when your token expires, or when you close this tab.</p>
            <button type="button" className="btn btn-outline-secondary" onClick={() => logout()}><LogOut size={16} /> Sign out</button>
          </Card>
        </div>
      </div>
    </>
  );
}
