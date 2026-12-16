import React, { useEffect, useMemo, useState } from "react";
import { useNavigate } from "react-router-dom";
import { Search } from "lucide-react";
import PatientShell from "../../components/PatientShell";
import { apiRequest, getAuthToken } from "../../utils/apiClient";

const labels = {
  APPOINTMENT: "Appointment",
  MEDICAL_RECORD: "Clinical Consultation",
  PRESCRIPTION: "Prescription",
  LAB_ORDER: "Laboratory Order",
  LAB_REPORT: "Laboratory Report",
  ADMISSION: "Hospital Admission",
  DISCHARGE: "Hospital Discharge",
  INPATIENT_NOTE: "Inpatient Note",
  NURSING_OBSERVATION: "Nursing Observation",
  MEDICATION_ADMINISTRATION: "Medication Administration",
  CARE_TASK: "Care Task",
  DISCHARGE_DOCUMENT: "Discharge Document",
  BILL: "Billing Event",
};

const GROUPS = {
  ALL: "All",
  CLINICAL: "Clinical",
  LABS: "Labs",
  INPATIENT: "Inpatient",
  BILLING: "Billing",
};

const TYPE_GROUP = {
  APPOINTMENT: "CLINICAL",
  MEDICAL_RECORD: "CLINICAL",
  PRESCRIPTION: "CLINICAL",
  LAB_ORDER: "LABS",
  LAB_REPORT: "LABS",
  ADMISSION: "INPATIENT",
  DISCHARGE: "INPATIENT",
  INPATIENT_NOTE: "INPATIENT",
  NURSING_OBSERVATION: "INPATIENT",
  MEDICATION_ADMINISTRATION: "INPATIENT",
  CARE_TASK: "INPATIENT",
  DISCHARGE_DOCUMENT: "INPATIENT",
  BILL: "BILLING",
};

function formatDate(value) {
  if (!value) return "—";
  return new Date(value).toLocaleString([], { dateStyle: "medium", timeStyle: "short" });
}

export default function ClinicalTimelinePage() {
  const navigate = useNavigate();
  const [events, setEvents] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [group, setGroup] = useState("ALL");
  const [query, setQuery] = useState("");
  const token = getAuthToken();

  useEffect(() => {
    if (!token) {
      navigate("/patient/login", { replace: true });
      return;
    }
    apiRequest("/patient-portal/clinical-timeline")
      .then((data) => setEvents(Array.isArray(data) ? data : []))
      .catch((e) => setError(e.message))
      .finally(() => setLoading(false));
  }, [token, navigate]);

  const filtered = useMemo(() => {
    const q = query.trim().toLowerCase();
    return events.filter((e) => {
      if (group !== "ALL" && TYPE_GROUP[e.type] !== group) return false;
      if (!q) return true;
      return `${e.title || ""} ${e.summary || ""} ${labels[e.type] || e.type}`.toLowerCase().includes(q);
    });
  }, [events, group, query]);

  return (
    <PatientShell title="Clinical Timeline" subtitle="Longitudinal medical history">
      {error && <div role="alert" className="status-banner status-banner--error">{error}</div>}

      <section className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
        <div className="flex flex-col justify-between gap-4 md:flex-row md:items-center">
          <div>
            <h1 className="text-2xl font-bold text-slate-900">Clinical Timeline</h1>
            <p className="mt-1 text-sm text-slate-500">
              Chronological view of your recorded clinical, inpatient, laboratory, medication and discharge activity.
            </p>
          </div>
          <div className="relative w-full md:w-64">
            <Search className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-slate-400" />
            <input
              type="search"
              className="input pl-9"
              placeholder="Search timeline..."
              aria-label="Search clinical timeline"
              value={query}
              onChange={(e) => setQuery(e.target.value)}
            />
          </div>
        </div>

        <div className="mt-4 flex flex-wrap gap-2">
          {Object.entries(GROUPS).map(([key, label]) => (
            <button
              key={key}
              type="button"
              onClick={() => setGroup(key)}
              className={`rounded-xl px-3.5 py-1.5 text-xs font-semibold transition ${
                group === key
                  ? "bg-[#1F3A5F] text-white"
                  : "bg-slate-100 text-slate-600 hover:bg-slate-200"
              }`}
            >
              {label}
            </button>
          ))}
        </div>
      </section>

      <section className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
        {loading ? (
          <div className="space-y-4" aria-busy="true">
            {[1, 2, 3].map((i) => (
              <div key={i} className="h-24 animate-pulse rounded-xl bg-slate-100" />
            ))}
          </div>
        ) : !filtered.length ? (
          <div className="py-10 text-center text-sm text-slate-500">
            No matching clinical activity found.
          </div>
        ) : (
          <div className="space-y-0">
            {filtered.map((event, index) => (
              <div
                className="relative flex gap-4 pb-7 last:pb-0"
                key={`${event.type}-${event.sourceId}-${event.timestamp}-${index}`}
              >
                {index < filtered.length - 1 && (
                  <div className="absolute left-[7px] top-4 h-full w-px bg-slate-200" />
                )}
                <div className="relative mt-1 h-4 w-4 shrink-0 rounded-full border-2 border-[#2A9D8F] bg-white" />
                <div className="min-w-0 flex-1 rounded-xl border border-slate-200 p-4">
                  <div className="flex flex-wrap items-center justify-between gap-2">
                    <div className="font-semibold text-slate-900">
                      {event.title || labels[event.type] || event.type}
                    </div>
                    <div className="text-xs text-slate-500">{formatDate(event.timestamp)}</div>
                  </div>
                  <div className="mt-1 text-sm text-slate-600">
                    {event.summary || "No additional details recorded."}
                  </div>
                  <div className="mt-3 flex flex-wrap gap-2 text-xs">
                    <span className="rounded-full bg-slate-100 px-2.5 py-0.5 font-medium text-slate-700">
                      {labels[event.type] || event.type}
                    </span>
                    {event.status && (
                      <span className="rounded-full bg-emerald-50 px-2.5 py-0.5 font-medium text-emerald-700">
                        {event.status}
                      </span>
                    )}
                    {event.admissionId && (
                      <span className="rounded-full bg-slate-100 px-2.5 py-0.5 text-slate-700">
                        Admission #{event.admissionId}
                      </span>
                    )}
                  </div>
                </div>
              </div>
            ))}
          </div>
        )}
      </section>
    </PatientShell>
  );
}
