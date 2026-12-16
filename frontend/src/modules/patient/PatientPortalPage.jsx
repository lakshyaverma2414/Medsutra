import React, { useEffect, useState } from "react";
import { Link, useNavigate } from "react-router-dom";
import { Activity, Calendar, CreditCard, FileText, FlaskConical } from "lucide-react";
import PatientShell from "../../components/PatientShell";
import { apiRequest, getAuthToken } from "../../utils/apiClient";

export default function PatientPortalPage() {
  const navigate = useNavigate();
  const [data, setData] = useState(null);
  const [dischargeDocuments, setDischargeDocuments] = useState([]);
  const [error, setError] = useState("");
  const token = getAuthToken();

  useEffect(() => {
    if (!token) {
      navigate("/patient/login", { replace: true });
      return;
    }
    Promise.all([
      apiRequest("/patient-portal/profile"),
      apiRequest("/patient-portal/discharge-documents"),
    ])
      .then(([profile, docs]) => {
        setData(profile);
        setDischargeDocuments(Array.isArray(docs) ? docs : []);
      })
      .catch((e) => setError(e.message));
  }, [token, navigate]);

  if (error) {
    return (
      <PatientShell title="Patient Portal">
        <div role="alert" className="status-banner status-banner--error">{error}</div>
      </PatientShell>
    );
  }

  if (!data) {
    return (
      <PatientShell title="Patient Portal">
        <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4" aria-busy="true">
          {[1, 2, 3, 4].map((i) => (
            <div key={i} className="h-28 animate-pulse rounded-2xl bg-white p-5 shadow-sm" />
          ))}
        </div>
      </PatientShell>
    );
  }

  const p = data.patient;
  const stats = [
    { label: "Appointments", count: data.appointments.length, to: "/patient/appointments", icon: Calendar },
    { label: "Medical Records", count: data.medicalRecords.length, to: "/patient/timeline", icon: FileText },
    { label: "Lab Reports", count: data.labReports.length, to: "/patient/timeline", icon: FlaskConical },
    { label: "Bills", count: data.bills.length, to: "/patient/billing", icon: CreditCard },
  ];

  return (
    <PatientShell title="Patient Portal" subtitle={`Signed in as ${p.name}`}>
      <section className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
        <div className="flex flex-col justify-between gap-4 sm:flex-row sm:items-center">
          <div>
            <h1 className="text-2xl font-bold text-slate-900">Welcome, {p.name}</h1>
            <p className="mt-1 text-sm text-slate-500">Your longitudinal health information and hospital services</p>
          </div>
          <div className="flex flex-wrap gap-2">
            <Link className="btn-primary" to="/patient/appointments">Book Appointment</Link>
            <Link className="btn-secondary" to="/patient/timeline">Clinical Timeline</Link>
          </div>
        </div>

        <div className="mt-6 grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
          {stats.map((s) => {
            const Icon = s.icon;
            return (
              <Link
                key={s.label}
                to={s.to}
                className="group rounded-2xl border border-slate-200 bg-slate-50/70 p-4 transition hover:border-[#2A9D8F] hover:bg-white hover:shadow-sm"
              >
                <div className="flex items-center justify-between text-slate-500">
                  <span className="text-xs font-semibold uppercase tracking-wider">{s.label}</span>
                  <Icon className="h-4 w-4 text-[#2A9D8F]" />
                </div>
                <div className="mt-2 text-3xl font-bold text-slate-900">{s.count}</div>
              </Link>
            );
          })}
        </div>
      </section>

      <section className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div>
            <h2 className="flex items-center gap-2 font-bold text-slate-900">
              <Activity className="h-4 w-4 text-[#2A9D8F]" />
              Clinical History
            </h2>
            <p className="mt-1 text-sm text-slate-500">
              Appointments, consultations, labs, inpatient care, prescriptions and discharge activity in one timeline.
            </p>
          </div>
          <Link className="btn-secondary" to="/patient/timeline">Open Timeline</Link>
        </div>
      </section>

      <section className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
        <h2 className="font-bold text-slate-900">Discharge Documents</h2>
        <p className="mt-1 text-sm text-slate-500">Final discharge summaries from completed hospital admissions.</p>
        <div className="mt-4 space-y-3">
          {dischargeDocuments.length === 0 ? (
            <div className="rounded-xl border border-dashed border-slate-200 p-6 text-center text-sm text-slate-500">
              No discharge documents available.
            </div>
          ) : (
            dischargeDocuments.map((d) => (
              <div className="rounded-xl border border-slate-200 p-4" key={d.id}>
                <div className="flex items-start justify-between gap-3">
                  <div>
                    <b className="text-slate-900">{d.documentNumber}</b>
                    <div className="text-xs text-slate-500">
                      Admission #{d.admissionId} · {String(d.generatedAt || "").replace("T", " ")}
                    </div>
                  </div>
                  <span className="rounded-full bg-slate-100 px-2.5 py-1 text-xs font-semibold text-slate-700">
                    {d.financialStatus}
                  </span>
                </div>
                <div className="mt-3 grid gap-2 text-sm md:grid-cols-2">
                  <div><span className="font-semibold">Diagnosis:</span> {d.diagnosis || "—"}</div>
                  <div><span className="font-semibold">Condition:</span> {d.conditionAtDischarge || "—"}</div>
                  <div className="md:col-span-2"><span className="font-semibold">Summary:</span> {d.dischargeSummary || "—"}</div>
                  <div className="md:col-span-2"><span className="font-semibold">Follow-up:</span> {d.followUpInstructions || "—"}</div>
                </div>
                <div className="mt-3 text-sm font-semibold text-slate-900">
                  Outstanding balance: ₹{Number(d.outstandingBalance || 0).toFixed(2)}
                </div>
              </div>
            ))
          )}
        </div>
      </section>

      <section className="grid gap-6 lg:grid-cols-2">
        <div className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
          <h2 className="font-bold text-slate-900">Profile</h2>
          <div className="mt-4 grid gap-3 text-sm">
            {[
              ["Phone", p.phone],
              ["Email", p.email],
              ["Blood Group", p.bloodGroup],
              ["Allergies", p.allergies || "None recorded"],
              ["Medical History", p.medicalHistory || "None recorded"],
            ].map(([k, v]) => (
              <div key={k} className="flex justify-between gap-4 border-b border-slate-100 pb-2 last:border-0">
                <span className="font-medium text-slate-500">{k}</span>
                <span className="text-right font-medium text-slate-900">{v || "—"}</span>
              </div>
            ))}
          </div>
        </div>

        <div className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
          <div className="flex items-center justify-between">
            <h2 className="font-bold text-slate-900">Recent Appointments</h2>
            <Link to="/patient/appointments" className="text-xs font-semibold text-[#2A9D8F] hover:underline">
              View all
            </Link>
          </div>
          <div className="mt-4 space-y-2.5">
            {data.appointments.length === 0 ? (
              <p className="text-sm text-slate-500">No appointments scheduled.</p>
            ) : (
              data.appointments.slice(0, 5).map((a) => (
                <div className="flex items-center justify-between rounded-xl border border-slate-200 p-3 text-sm" key={a.id}>
                  <span>Appointment #{a.id} · {a.appointmentDate}</span>
                  <span className="rounded-full bg-slate-100 px-2.5 py-0.5 text-xs font-semibold">{a.status}</span>
                </div>
              ))
            )}
          </div>
        </div>

        <div className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
          <h2 className="font-bold text-slate-900">Lab Reports</h2>
          <div className="mt-4 space-y-2.5">
            {data.labReports.length === 0 ? (
              <p className="text-sm text-slate-500">No lab reports recorded.</p>
            ) : (
              data.labReports.slice(0, 5).map((r) => (
                <div className="rounded-xl border border-slate-200 p-3 text-sm" key={r.id}>
                  <b>Report #{r.id}</b>
                  <div className="mt-0.5 text-slate-600">{r.resultSummary || "Result available"}</div>
                </div>
              ))
            )}
          </div>
        </div>

        <div className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
          <div className="flex items-center justify-between">
            <h2 className="font-bold text-slate-900">Billing</h2>
            <Link to="/patient/billing" className="text-xs font-semibold text-[#2A9D8F] hover:underline">
              Manage bills
            </Link>
          </div>
          <div className="mt-4 space-y-2.5">
            {data.bills.length === 0 ? (
              <p className="text-sm text-slate-500">No bills recorded.</p>
            ) : (
              data.bills.slice(0, 5).map((b) => (
                <div className="flex items-center justify-between rounded-xl border border-slate-200 p-3 text-sm" key={b.id}>
                  <span>Bill #{b.id} · ₹{b.totalAmount || b.total || 0}</span>
                  <span className="rounded-full bg-slate-100 px-2.5 py-0.5 text-xs font-semibold">
                    {b.paymentStatus || b.status}
                  </span>
                </div>
              ))
            )}
          </div>
        </div>
      </section>
    </PatientShell>
  );
}
