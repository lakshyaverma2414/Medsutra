import React, { useCallback, useEffect, useState } from "react";
import { useNavigate } from "react-router-dom";
import { CreditCard, Receipt } from "lucide-react";
import PatientShell from "../../components/PatientShell";
import { apiRequest, getAuthToken } from "../../utils/apiClient";

const PAY_BADGE = {
  PAID: "bg-emerald-50 text-emerald-700",
  PARTIALLY_PAID: "bg-amber-50 text-amber-700",
  PENDING: "bg-rose-50 text-rose-700",
};

export default function PatientBillingPage() {
  const token = getAuthToken();
  const nav = useNavigate();
  const [bills, setBills] = useState([]);
  const [selected, setSelected] = useState(null);
  const [amount, setAmount] = useState("");
  const [method, setMethod] = useState("UPI");
  const [message, setMessage] = useState("");
  const [error, setError] = useState("");
  const [loading, setLoading] = useState(false);

  const load = useCallback(async () => {
    try {
      const d = await apiRequest("/patient-portal/billing");
      setBills(Array.isArray(d) ? d : []);
    } catch (e) {
      setError(e.message);
    }
  }, []);

  useEffect(() => {
    if (!token) {
      nav("/patient/login", { replace: true });
      return;
    }
    load();
  }, [token, nav, load]);

  const open = async (id) => {
    setError("");
    try {
      const d = await apiRequest(`/patient-portal/billing/${id}`);
      setSelected(d);
      setAmount(d.bill.balanceDue > 0 ? String(d.bill.balanceDue) : "");
    } catch (e) {
      setError(e.message);
    }
  };

  const pay = async (e) => {
    e.preventDefault();
    setError("");
    setMessage("");
    setLoading(true);
    try {
      const d = await apiRequest(`/patient-portal/billing/${selected.bill.id}/payments`, {
        method: "POST",
        body: JSON.stringify({ amount: Number(amount), paymentMethod: method }),
      });
      setSelected(d);
      setMessage(`Payment successful. Receipt ${d.receipt?.receiptNumber || "generated"}.`);
      setAmount(d.bill.balanceDue > 0 ? String(d.bill.balanceDue) : "");
      await load();
    } catch (err) {
      setError(err.message);
    } finally {
      setLoading(false);
    }
  };

  return (
    <PatientShell title="Patient Billing" subtitle="Invoices & receipts">
      {error && <div role="alert" className="status-banner status-banner--error">{error}</div>}
      {message && <div role="status" className="status-banner status-banner--success">{message}</div>}

      <section className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
        <h1 className="flex items-center gap-2 text-2xl font-bold text-slate-900">
          <Receipt className="h-5 w-5 text-[#1F3A5F]" />
          My bills
        </h1>
        <p className="mt-1 text-sm text-slate-500">Select any invoice to inspect line items or pay your balance.</p>

        <div className="mt-4 grid gap-4 md:grid-cols-2">
          {bills.length === 0 ? (
            <div className="rounded-xl border border-dashed border-slate-200 p-6 text-center text-sm text-slate-500 md:col-span-2">
              No bills available.
            </div>
          ) : (
            bills.map((b) => {
              const isSelected = selected?.bill?.id === b.id;
              return (
                <button
                  key={b.id}
                  type="button"
                  onClick={() => open(b.id)}
                  className={`rounded-2xl border p-4 text-left transition ${
                    isSelected
                      ? "border-[#1F3A5F] bg-slate-50 ring-2 ring-[#1F3A5F]/15"
                      : "border-slate-200 hover:border-slate-300 hover:bg-slate-50"
                  }`}
                >
                  <div className="flex items-center justify-between gap-2">
                    <b className="text-slate-900">{b.invoiceNumber || `Bill #${b.id}`}</b>
                    <span className={`rounded-full px-2.5 py-0.5 text-xs font-semibold ${PAY_BADGE[b.paymentStatus] || "bg-slate-100 text-slate-700"}`}>
                      {b.paymentStatus}
                    </span>
                  </div>
                  <div className="mt-2 text-xs text-slate-500">
                    Created {String(b.createdAt || "").slice(0, 10)}
                  </div>
                  <div className="mt-3 flex items-baseline justify-between">
                    <span className="text-xl font-bold text-slate-900">₹{Number(b.total || 0).toFixed(2)}</span>
                    <span className="text-sm text-slate-600">
                      Due: <b>₹{Number(b.balanceDue || 0).toFixed(2)}</b>
                    </span>
                  </div>
                </button>
              );
            })
          )}
        </div>
      </section>

      {selected && (
        <section className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
          <div className="flex items-start justify-between gap-3">
            <div>
              <h2 className="text-xl font-bold text-slate-900">{selected.bill.invoiceNumber}</h2>
              <div className="mt-1 text-sm text-slate-500">
                Payment status: <b>{selected.bill.paymentStatus}</b>
              </div>
            </div>
            <button type="button" className="btn-secondary" onClick={() => setSelected(null)}>
              Close
            </button>
          </div>

          <div className="mt-5 grid gap-3 sm:grid-cols-2 md:grid-cols-5">
            {[
              ["Consultation", selected.bill.consultationAmount],
              ["Room", selected.bill.roomAmount],
              ["Lab", selected.bill.labAmount],
              ["Medicine", selected.bill.medicineAmount],
              ["Other", selected.bill.otherAmount],
            ].map(([label, val]) => (
              <div className="rounded-xl border border-slate-200 bg-slate-50/70 p-3" key={label}>
                <div className="text-xs text-slate-500">{label}</div>
                <div className="font-bold text-slate-900">₹{Number(val || 0).toFixed(2)}</div>
              </div>
            ))}
          </div>

          <h3 className="mt-6 font-bold text-slate-900">Invoice items</h3>
          <div className="mt-3 space-y-2">
            {selected.items.map((i) => (
              <div key={i.id} className="flex justify-between rounded-xl border border-slate-200 p-3 text-sm">
                <span>{i.description} × {i.quantity}</span>
                <b>₹{Number(i.amount || 0).toFixed(2)}</b>
              </div>
            ))}
          </div>

          <div className="mt-5 space-y-1.5 border-t border-slate-200 pt-4 text-sm">
            <div className="flex justify-between"><span>Total</span><b>₹{Number(selected.bill.total || 0).toFixed(2)}</b></div>
            <div className="flex justify-between"><span>Paid</span><b>₹{Number(selected.bill.paidAmount || 0).toFixed(2)}</b></div>
            <div className="flex justify-between text-lg text-slate-900">
              <span>Outstanding</span>
              <b>₹{Number(selected.bill.balanceDue || 0).toFixed(2)}</b>
            </div>
          </div>

          {Number(selected.bill.balanceDue || 0) > 0 && (
            <form onSubmit={pay} className="mt-6 rounded-2xl border border-slate-200 bg-slate-50 p-4">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <h3 className="flex items-center gap-2 font-bold text-slate-900">
                  <CreditCard className="h-4 w-4 text-[#2A9D8F]" />
                  Make payment
                </h3>
                <button
                  type="button"
                  className="text-xs font-semibold text-[#2A9D8F] hover:underline"
                  onClick={() => setAmount(String(selected.bill.balanceDue))}
                >
                  Fill full balance (₹{Number(selected.bill.balanceDue).toFixed(2)})
                </button>
              </div>
              <div className="mt-3 grid gap-3 md:grid-cols-3">
                <input
                  className="input-ui"
                  type="number"
                  min="1"
                  max={selected.bill.balanceDue}
                  step="0.01"
                  aria-label="Payment amount"
                  value={amount}
                  onChange={(e) => setAmount(e.target.value)}
                  placeholder="Amount"
                  required
                />
                <select
                  className="input-ui"
                  aria-label="Payment method"
                  value={method}
                  onChange={(e) => setMethod(e.target.value)}
                >
                  <option>UPI</option>
                  <option>CARD</option>
                  <option>NET_BANKING</option>
                  <option>ONLINE</option>
                </select>
                <button className="btn-primary" disabled={loading}>
                  {loading ? "Processing..." : "Pay now"}
                </button>
              </div>
            </form>
          )}

          <h3 className="mt-6 font-bold text-slate-900">Payment history</h3>
          <div className="mt-3 space-y-2">
            {selected.payments.length === 0 ? (
              <div className="text-sm text-slate-500">No payments recorded.</div>
            ) : (
              selected.payments.map((p) => (
                <div key={p.id} className="flex justify-between rounded-xl border border-slate-200 p-3 text-sm">
                  <div>
                    <b>{p.receiptNumber || `Payment #${p.id}`}</b>
                    <div className="text-slate-500">{p.paymentMethod} · {String(p.paidAt || "").replace("T", " ")}</div>
                  </div>
                  <b>₹{Number(p.amount || 0).toFixed(2)}</b>
                </div>
              ))
            )}
          </div>
        </section>
      )}
    </PatientShell>
  );
}
