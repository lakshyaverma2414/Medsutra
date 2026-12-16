import React, { useCallback, useEffect, useMemo, useState } from "react";
import { Droplets, RefreshCw } from "lucide-react";
import { apiRequest } from "../../../utils/apiClient";

const groups = [
  "O_POSITIVE",
  "O_NEGATIVE",
  "A_POSITIVE",
  "A_NEGATIVE",
  "B_POSITIVE",
  "B_NEGATIVE",
  "AB_POSITIVE",
  "AB_NEGATIVE",
];

const label = (g) => g?.replace("_POSITIVE", "+").replace("_NEGATIVE", "-") || "—";

const STATUS_BADGE = {
  REQUESTED: "bg-amber-50 text-amber-700",
  RESERVED: "bg-sky-50 text-sky-700",
  ISSUED: "bg-emerald-50 text-emerald-700",
  CANCELLED: "bg-rose-50 text-rose-700",
};

export default function BloodBankPage() {
  const [inventory, setInventory] = useState([]);
  const [requests, setRequests] = useState([]);
  const [patients, setPatients] = useState([]);
  const [form, setForm] = useState({
    patientId: "",
    requestedBloodGroup: "O_POSITIVE",
    units: 1,
    priority: "NORMAL",
    clinicalReason: "",
  });
  const [stockForm, setStockForm] = useState({
    bloodGroup: "O_POSITIVE",
    units: 10,
    collectionDate: "",
    expiryDate: "",
  });
  const [busy, setBusy] = useState(false);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [success, setSuccess] = useState("");

  const load = useCallback(async () => {
    setError("");
    try {
      const [i, r, p] = await Promise.all([
        apiRequest("/blood-bank/inventory"),
        apiRequest("/blood-bank/requests"),
        apiRequest("/patients"),
      ]);
      setInventory(Array.isArray(i) ? i : []);
      setRequests(Array.isArray(r) ? r : []);
      setPatients(Array.isArray(p) ? p : []);
    } catch (e) {
      setError(e.message);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    load();
  }, [load]);

  const todayIso = useMemo(() => new Date().toISOString().slice(0, 10), []);

  const isExpired = useCallback(
    (batch) => Boolean(batch?.expiryDate && String(batch.expiryDate) <= todayIso),
    [todayIso],
  );

  const summary = useMemo(
    () =>
      groups.map((g) => ({
        g,
        units: inventory
          .filter((x) => x.bloodGroup === g && !isExpired(x))
          .reduce(
            (s, x) =>
              s + Math.max(0, (x.units || 0) - (x.reservedUnits || 0) - (x.issuedUnits || 0)),
            0,
          ),
      })),
    [inventory, isExpired],
  );

  const act = async (fn, msg) => {
    setBusy(true);
    setError("");
    setSuccess("");
    try {
      await fn();
      if (msg) setSuccess(msg);
      await load();
    } catch (e) {
      setError(e.message);
    } finally {
      setBusy(false);
    }
  };

  const receive = (e) => {
    e.preventDefault();
    act(
      () =>
        apiRequest("/blood-bank/inventory", {
          method: "POST",
          body: JSON.stringify({ ...stockForm, units: Number(stockForm.units) }),
        }),
      `Added ${stockForm.units} unit(s) of ${label(stockForm.bloodGroup)} to inventory.`,
    );
  };

  const create = (e) => {
    e.preventDefault();
    act(
      () =>
        apiRequest("/blood-bank/requests", {
          method: "POST",
          body: JSON.stringify({
            ...form,
            patientId: Number(form.patientId),
            units: Number(form.units),
          }),
        }),
      "Blood request created.",
    );
  };

  return (
    <div className="page-wrap">
      <div className="shell space-y-6">
        <header className="flex flex-col justify-between gap-4 sm:flex-row sm:items-end">
          <div>
            <p className="text-xs font-semibold uppercase tracking-[0.2em] text-slate-400">
              Blood Bank Operations
            </p>
            <h1 className="mt-1 flex items-center gap-2 text-3xl font-bold text-slate-900">
              <Droplets className="h-7 w-7 text-[#C0392B]" />
              Blood Bank
            </h1>
            <p className="mt-1 text-sm text-slate-500">
              Batch inventory, compatibility-aware requests, reservations, and unit issue workflow.
            </p>
          </div>
          <button
            type="button"
            className="btn-secondary inline-flex items-center gap-2 self-start sm:self-auto"
            onClick={load}
            disabled={loading || busy}
          >
            <RefreshCw className={`h-4 w-4 ${loading ? "animate-spin" : ""}`} />
            Refresh
          </button>
        </header>

        {error && (
          <div role="alert" className="status-banner status-banner--error">
            {error}
          </div>
        )}
        {success && (
          <div role="status" className="status-banner status-banner--success">
            {success}
          </div>
        )}

        <section className="grid grid-cols-2 gap-3 sm:grid-cols-4 lg:grid-cols-8">
          {summary.map((x) => {
            const low = x.units <= 2;
            return (
              <div
                key={x.g}
                className={`hospital-metric-tile flex flex-col justify-between ${
                  low ? "border-rose-200 bg-rose-50/40" : ""
                }`}
              >
                <div className="flex items-center justify-between">
                  <span className="text-sm font-bold text-[#C0392B]">{label(x.g)}</span>
                  {low && (
                    <span className="rounded-full bg-rose-100 px-2 py-0.5 text-[10px] font-bold text-rose-700">
                      LOW
                    </span>
                  )}
                </div>
                <div className="mt-2 text-2xl font-bold text-slate-900">{x.units}</div>
                <div className="text-[11px] text-slate-500">available</div>
              </div>
            );
          })}
        </section>

        <div className="grid gap-6 lg:grid-cols-2">
          <form
            onSubmit={receive}
            className="surface-card flex flex-col justify-between p-5 sm:p-6"
          >
            <div>
              <h2 className="text-lg font-bold text-slate-900">Receive Blood Units</h2>
              <p className="mt-1 text-xs text-slate-500">
                Log incoming blood batches with collection and expiry dates.
              </p>

              <div className="mt-4 grid gap-4 sm:grid-cols-2">
                <div>
                  <label htmlFor="bb-group" className="label-ui">Blood Group</label>
                  <select
                    id="bb-group"
                    className="input"
                    value={stockForm.bloodGroup}
                    onChange={(e) => setStockForm({ ...stockForm, bloodGroup: e.target.value })}
                  >
                    {groups.map((g) => (
                      <option key={g} value={g}>{label(g)} ({g})</option>
                    ))}
                  </select>
                </div>

                <div>
                  <label htmlFor="bb-units" className="label-ui">Units</label>
                  <input
                    id="bb-units"
                    className="input"
                    type="number"
                    min="1"
                    required
                    value={stockForm.units}
                    onChange={(e) => setStockForm({ ...stockForm, units: e.target.value })}
                  />
                </div>

                <div>
                  <label htmlFor="bb-collection" className="label-ui">Collection Date</label>
                  <input
                    id="bb-collection"
                    className="input"
                    type="date"
                    value={stockForm.collectionDate}
                    onChange={(e) => setStockForm({ ...stockForm, collectionDate: e.target.value })}
                  />
                </div>

                <div>
                  <label htmlFor="bb-expiry" className="label-ui">Expiry Date</label>
                  <input
                    id="bb-expiry"
                    className="input"
                    type="date"
                    value={stockForm.expiryDate}
                    onChange={(e) => setStockForm({ ...stockForm, expiryDate: e.target.value })}
                  />
                </div>
              </div>
            </div>

            <button disabled={busy} className="btn-primary mt-5 w-full sm:w-auto sm:self-start">
              {busy ? "Saving..." : "Add Inventory Batch"}
            </button>
          </form>

          <form
            onSubmit={create}
            className="surface-card flex flex-col justify-between p-5 sm:p-6"
          >
            <div>
              <h2 className="text-lg font-bold text-slate-900">Create Blood Request</h2>
              <p className="mt-1 text-xs text-slate-500">
                Request compatible units for an admitted or emergency patient.
              </p>

              <div className="mt-4 grid gap-4 sm:grid-cols-2">
                <div>
                  <label htmlFor="req-patient" className="label-ui">Patient</label>
                  <select
                    id="req-patient"
                    className="input"
                    required
                    value={form.patientId}
                    onChange={(e) => setForm({ ...form, patientId: e.target.value })}
                  >
                    <option value="">Select patient</option>
                    {patients.map((p) => (
                      <option key={p.id} value={p.id}>
                        {p.name} (#{p.id})
                      </option>
                    ))}
                  </select>
                </div>

                <div>
                  <label htmlFor="req-group" className="label-ui">Requested Group</label>
                  <select
                    id="req-group"
                    className="input"
                    value={form.requestedBloodGroup}
                    onChange={(e) => setForm({ ...form, requestedBloodGroup: e.target.value })}
                  >
                    {groups.map((g) => (
                      <option key={g} value={g}>{label(g)} ({g})</option>
                    ))}
                  </select>
                </div>

                <div>
                  <label htmlFor="req-units" className="label-ui">Units</label>
                  <input
                    id="req-units"
                    className="input"
                    type="number"
                    min="1"
                    required
                    value={form.units}
                    onChange={(e) => setForm({ ...form, units: e.target.value })}
                  />
                </div>

                <div>
                  <label htmlFor="req-priority" className="label-ui">Priority</label>
                  <select
                    id="req-priority"
                    className="input"
                    value={form.priority}
                    onChange={(e) => setForm({ ...form, priority: e.target.value })}
                  >
                    <option>NORMAL</option>
                    <option>HIGH</option>
                    <option>CRITICAL</option>
                  </select>
                </div>

                <div className="sm:col-span-2">
                  <label htmlFor="req-reason" className="label-ui">Clinical Reason</label>
                  <textarea
                    id="req-reason"
                    className="input min-h-20"
                    placeholder="Surgery, trauma transfusion, anemia..."
                    value={form.clinicalReason}
                    onChange={(e) => setForm({ ...form, clinicalReason: e.target.value })}
                  />
                </div>
              </div>
            </div>

            <button
              disabled={busy || !form.patientId}
              className="btn-primary mt-5 w-full sm:w-auto sm:self-start"
            >
              {busy ? "Submitting..." : "Create Request"}
            </button>
          </form>
        </div>

        <section className="surface-card p-5 sm:p-6">
          <div className="flex items-center justify-between gap-3">
            <div>
              <h2 className="text-lg font-bold text-slate-900">Blood Requests</h2>
              <p className="text-xs text-slate-500">{requests.length} total request(s)</p>
            </div>
          </div>

          <div className="mt-4 overflow-x-auto">
            {requests.length === 0 ? (
              <div className="rounded-2xl border border-dashed border-slate-200 p-8 text-center text-sm text-slate-500">
                No blood requests recorded yet.
              </div>
            ) : (
              <table className="w-full min-w-[640px] text-left text-sm">
                <thead>
                  <tr className="border-b border-slate-200 text-xs uppercase tracking-wider text-slate-400">
                    <th className="px-3 py-3">Request</th>
                    <th className="px-3 py-3">Patient</th>
                    <th className="px-3 py-3">Requested</th>
                    <th className="px-3 py-3">Allocated</th>
                    <th className="px-3 py-3">Status</th>
                    <th className="px-3 py-3 text-right">Action</th>
                  </tr>
                </thead>
                <tbody>
                  {requests.map((r) => (
                    <tr key={r.id} className="border-b border-slate-100 last:border-0">
                      <td className="px-3 py-3 font-mono text-xs text-slate-500">#{r.id}</td>
                      <td className="px-3 py-3 font-medium text-slate-900">
                        {patients.find((p) => p.id === r.patientId)?.name || `Patient #${r.patientId}`}
                      </td>
                      <td className="px-3 py-3 font-semibold">
                        {r.units} × {label(r.requestedBloodGroup)}
                      </td>
                      <td className="px-3 py-3">
                        {r.allocatedDonorGroup ? label(r.allocatedDonorGroup) : "—"}
                      </td>
                      <td className="px-3 py-3">
                        <span
                          className={`rounded-full px-2.5 py-1 text-xs font-semibold ${
                            STATUS_BADGE[r.status] || "bg-slate-100 text-slate-700"
                          }`}
                        >
                          {r.status}
                        </span>
                      </td>
                      <td className="px-3 py-3">
                        <div className="flex justify-end gap-2">
                          {r.status === "REQUESTED" && (
                            <button
                              type="button"
                              disabled={busy}
                              className="btn-secondary px-3 py-1 text-xs"
                              onClick={() =>
                                act(
                                  () =>
                                    apiRequest(`/blood-bank/requests/${r.id}/reserve`, {
                                      method: "POST",
                                    }),
                                  `Request #${r.id} reserved.`,
                                )
                              }
                            >
                              Reserve
                            </button>
                          )}
                          {r.status === "RESERVED" && (
                            <button
                              type="button"
                              disabled={busy}
                              className="btn-primary px-3 py-1 text-xs"
                              onClick={() =>
                                act(
                                  () =>
                                    apiRequest(`/blood-bank/requests/${r.id}/issue`, {
                                      method: "POST",
                                    }),
                                  `Request #${r.id} issued.`,
                                )
                              }
                            >
                              Issue
                            </button>
                          )}
                          {["REQUESTED", "RESERVED"].includes(r.status) && (
                            <button
                              type="button"
                              disabled={busy}
                              className="btn-danger px-3 py-1 text-xs"
                              onClick={() =>
                                act(
                                  () =>
                                    apiRequest(`/blood-bank/requests/${r.id}/cancel`, {
                                      method: "POST",
                                    }),
                                  `Request #${r.id} cancelled.`,
                                )
                              }
                            >
                              Cancel
                            </button>
                          )}
                        </div>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            )}
          </div>
        </section>

        <section className="surface-card p-5 sm:p-6">
          <div className="flex items-center justify-between gap-3">
            <div>
              <h2 className="text-lg font-bold text-slate-900">Inventory Batches</h2>
              <p className="text-xs text-slate-500">{inventory.length} batch(es) tracked</p>
            </div>
          </div>

          <div className="mt-4 overflow-x-auto">
            {inventory.length === 0 ? (
              <div className="rounded-2xl border border-dashed border-slate-200 p-8 text-center text-sm text-slate-500">
                No inventory batches recorded yet.
              </div>
            ) : (
              <table className="w-full min-w-[600px] text-left text-sm">
                <thead>
                  <tr className="border-b border-slate-200 text-xs uppercase tracking-wider text-slate-400">
                    <th className="px-3 py-3">Group</th>
                    <th className="px-3 py-3">Total Units</th>
                    <th className="px-3 py-3">Reserved</th>
                    <th className="px-3 py-3">Issued</th>
                    <th className="px-3 py-3">Expiry</th>
                    <th className="px-3 py-3">Source</th>
                  </tr>
                </thead>
                <tbody>
                  {inventory.map((b) => {
                    const expired = isExpired(b);
                    return (
                      <tr key={b.id} className="border-b border-slate-100 last:border-0">
                        <td className="px-3 py-3 font-bold text-[#C0392B]">
                          {label(b.bloodGroup)}
                        </td>
                        <td className="px-3 py-3 font-semibold">{b.units}</td>
                        <td className="px-3 py-3">{b.reservedUnits || 0}</td>
                        <td className="px-3 py-3">{b.issuedUnits || 0}</td>
                        <td className="px-3 py-3 text-slate-600">
                          <span className="inline-flex items-center gap-2">
                            {b.expiryDate || "—"}
                            {expired && (
                              <span className="rounded-full bg-rose-100 px-2 py-0.5 text-[10px] font-bold text-rose-700">
                                EXPIRED
                              </span>
                            )}
                          </span>
                        </td>
                        <td className="px-3 py-3 text-slate-500">{b.source || "—"}</td>
                      </tr>
                    );
                  })}
                </tbody>
              </table>
            )}
          </div>
        </section>
      </div>
    </div>
  );
}
