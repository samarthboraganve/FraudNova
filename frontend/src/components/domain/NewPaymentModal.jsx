import { useState } from "react";
import { transactionsApi } from "../../api/services";
import { toApiError } from "../../api/client";
import Modal from "../ui/Modal";
import Field from "../ui/Field";
import { InlineError } from "../ui/States";
import { useToast } from "../ui/Toast";

export const CATEGORIES = ["GROCERY", "FOOD", "RETAIL", "FUEL", "PHARMACY", "ENTERTAINMENT", "TRAVEL", "ELECTRONICS", "JEWELRY", "GIFT_CARDS"];
export const COUNTRIES = [["IN", "India"], ["US", "United States"], ["GB", "United Kingdom"], ["SG", "Singapore"], ["AE", "United Arab Emirates"],
  ["DE", "Germany"], ["RU", "Russia"], ["NG", "Nigeria"], ["BR", "Brazil"], ["CN", "China"]];
const CHANNELS = ["WEB", "MOBILE", "POS", "ATM"];

/** One stable fake device id per browser, so repeated payments look like the same device. */
export function browserDeviceId() {
  let id = localStorage.getItem("fn.device");
  if (!id) {
    id = `web-${Math.random().toString(16).slice(2, 10)}`;
    localStorage.setItem("fn.device", id);
  }
  return id;
}

const initialForm = () => ({
  amount: "", merchantName: "", merchantCategory: "GROCERY", country: "IN", city: "Bengaluru", channel: "WEB",
  instrumentLast4: "4821", deviceId: browserDeviceId(), paymentStatus: "SUCCESS",
});

export function validatePayment(f) {
  const e = {};
  const amount = Number(f.amount);
  if (f.amount === "" || !Number.isFinite(amount) || amount <= 0) e.amount = "Enter an amount greater than 0";
  else if (!/^\d{1,13}(\.\d{1,2})?$/.test(String(f.amount).trim())) e.amount = "Up to 2 decimal places";
  if (!f.merchantName.trim()) e.merchantName = "Enter the merchant name";
  if (!f.city.trim()) e.city = "Enter the city";
  if (!/^\d{4}$/.test(f.instrumentLast4)) e.instrumentLast4 = "Exactly 4 digits";
  return e;
}

export function toPayload(f) {
  return {
    amount: Number(f.amount), merchantName: f.merchantName.trim(), merchantCategory: f.merchantCategory,
    country: f.country, city: f.city.trim(), channel: f.channel, instrumentLast4: f.instrumentLast4,
    deviceId: f.deviceId.trim() || null, paymentStatus: f.paymentStatus,
  };
}

export default function NewPaymentModal({ open, onClose, onCreated }) {
  const toast = useToast();
  const [form, setForm] = useState(initialForm);
  const [errors, setErrors] = useState({});
  const [serverError, setServerError] = useState("");
  const [busy, setBusy] = useState(false);
  const set = (field) => (e) => setForm((f) => ({ ...f, [field]: e.target.value }));

  const submit = async (e) => {
    e?.preventDefault();
    const next = validatePayment(form);
    setErrors(next);
    setServerError("");
    if (Object.keys(next).length) return;
    setBusy(true);
    try {
      const created = await transactionsApi.create(toPayload(form));
      toast.success("Payment submitted. Fraud analysis is running.");
      setForm(initialForm());
      onCreated?.(created);
    } catch (err) {
      const apiError = toApiError(err);
      if (apiError.fieldErrors && Object.keys(apiError.fieldErrors).length) setErrors(apiError.fieldErrors);
      setServerError(apiError.message);
    } finally {
      setBusy(false);
    }
  };

  return (
    <Modal open={open} title="New payment (simulation)" onClose={busy ? undefined : onClose} wide
      footer={(
        <>
          <button type="button" className="btn btn-outline-secondary" onClick={onClose} disabled={busy}>Cancel</button>
          <button type="button" className="btn btn-primary" onClick={submit} disabled={busy}>{busy ? "Submitting..." : "Submit payment"}</button>
        </>
      )}>
      <form onSubmit={submit} noValidate>
        <InlineError>{serverError}</InlineError>
        <div className="row g-3 mt-0">
          <div className="col-md-6">
            <Field label="Amount (INR)" error={errors.amount}>
              {(p) => <input {...p} inputMode="decimal" className={`form-control${errors.amount ? " is-invalid" : ""}`} value={form.amount} onChange={set("amount")} placeholder="2499.50" />}
            </Field>
          </div>
          <div className="col-md-6">
            <Field label="Merchant" error={errors.merchantName}>
              {(p) => <input {...p} className={`form-control${errors.merchantName ? " is-invalid" : ""}`} value={form.merchantName} onChange={set("merchantName")} placeholder="Big Bazaar" />}
            </Field>
          </div>
          <div className="col-md-6">
            <Field label="Merchant category">
              {(p) => <select {...p} className="form-select" value={form.merchantCategory} onChange={set("merchantCategory")}>{CATEGORIES.map((c) => <option key={c}>{c}</option>)}</select>}
            </Field>
          </div>
          <div className="col-md-6">
            <Field label="Channel">
              {(p) => <select {...p} className="form-select" value={form.channel} onChange={set("channel")}>{CHANNELS.map((c) => <option key={c}>{c}</option>)}</select>}
            </Field>
          </div>
          <div className="col-md-6">
            <Field label="Country">
              {(p) => <select {...p} className="form-select" value={form.country} onChange={set("country")}>{COUNTRIES.map(([c, n]) => <option key={c} value={c}>{n} ({c})</option>)}</select>}
            </Field>
          </div>
          <div className="col-md-6">
            <Field label="City" error={errors.city}>
              {(p) => <input {...p} className={`form-control${errors.city ? " is-invalid" : ""}`} value={form.city} onChange={set("city")} />}
            </Field>
          </div>
          <div className="col-md-6">
            <Field label="Card last 4 digits (synthetic)" error={errors.instrumentLast4} hint="Never enter a real card number">
              {(p) => <input {...p} inputMode="numeric" maxLength={4} className={`form-control${errors.instrumentLast4 ? " is-invalid" : ""}`} value={form.instrumentLast4} onChange={set("instrumentLast4")} />}
            </Field>
          </div>
        </div>
        <details className="mt-1">
          <summary className="fw-semibold" style={{ cursor: "pointer" }}>Simulation options</summary>
          <p className="muted mt-2">Use these to try the fraud rules: a FAILED payment feeds the failed-attempts rule; a new device id or a different country feeds the unusual-device and unusual-location signals.</p>
          <div className="row g-3">
            <div className="col-md-6">
              <Field label="Payment outcome">
                {(p) => <select {...p} className="form-select" value={form.paymentStatus} onChange={set("paymentStatus")}><option>SUCCESS</option><option>FAILED</option></select>}
              </Field>
            </div>
            <div className="col-md-6">
              <Field label="Device id">
                {(p) => <input {...p} className="form-control" maxLength={64} value={form.deviceId} onChange={set("deviceId")} />}
              </Field>
            </div>
          </div>
        </details>
      </form>
    </Modal>
  );
}
