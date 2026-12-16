import React, { useCallback, useEffect, useMemo, useState } from "react";
import { useNavigate } from "react-router-dom";
import { Calendar, Clock, Search, Stethoscope } from "lucide-react";
import PatientShell from "../../components/PatientShell";
import { apiRequest, getAuthToken } from "../../utils/apiClient";

const STATUS_STYLE = {
  BOOKED: "bg-sky-50 text-sky-700",
  CHECKED_IN: "bg-amber-50 text-amber-700",
  IN_PROGRESS: "bg-indigo-50 text-indigo-700",
  COMPLETED: "bg-emerald-50 text-emerald-700",
  CANCELLED: "bg-rose-50 text-rose-700",
};

export default function PatientAppointmentPage() {
  const token = getAuthToken();
  const nav = useNavigate();
  const today = useMemo(() => new Date().toISOString().slice(0, 10), []);
  const [doctors, setDoctors] = useState([]);
  const [doctorQuery, setDoctorQuery] = useState("");
  const [doctorId, setDoctorId] = useState("");
  const [date, setDate] = useState(today);
  const [slots, setSlots] = useState([]);
  const [availabilityMeta, setAvailabilityMeta] = useState({ nextAvailableDate: null, weeklyWindows: [] });
  const [loadingSlots, setLoadingSlots] = useState(false);
  const [time, setTime] = useState("");
  const [reason, setReason] = useState("");
  const [mine, setMine] = useState([]);
  const [error, setError] = useState("");
  const [message, setMessage] = useState("");
  const [loading, setLoading] = useState(false);
  const [reschedule, setReschedule] = useState({ id: null, doctorId: "", date: today, slots: [], time: "", loadingSlots: false });

  const load = useCallback(async () => {
    if (!token) {
      nav("/patient/login", { replace: true });
      return;
    }
    try {
      const [dd, aa] = await Promise.all([
        apiRequest("/patient-appointments/doctors"),
        apiRequest("/patient-appointments"),
      ]);
      setDoctors(Array.isArray(dd) ? dd : []);
      setMine(Array.isArray(aa) ? aa : []);
    } catch (e) {
      setError(e.message);
    }
  }, [token, nav]);

  useEffect(() => {
    load();
  }, [load]);

  useEffect(() => {
    if (!doctorId || !date) {
      setSlots([]);
      setAvailabilityMeta({ nextAvailableDate: null, weeklyWindows: [] });
      return;
    }
    setSlots([]);
    setTime("");
    setLoadingSlots(true);
    apiRequest(`/patient-appointments/doctors/${doctorId}/availability?date=${date}`)
      .then((d) => {
        if (Array.isArray(d)) {
          setSlots(d);
          setAvailabilityMeta({ nextAvailableDate: null, weeklyWindows: [] });
        } else {
          setSlots(Array.isArray(d?.slots) ? d.slots : []);
          setAvailabilityMeta({
            nextAvailableDate: d?.nextAvailableDate || null,
            weeklyWindows: Array.isArray(d?.weeklyWindows) ? d.weeklyWindows : [],
          });
        }
      })
      .catch((e) => setError(e.message))
      .finally(() => setLoadingSlots(false));
  }, [doctorId, date]);

  const filteredDoctors = useMemo(() => {
    const q = doctorQuery.trim().toLowerCase();
    if (!q) return doctors;
    return doctors.filter(
      (d) =>
        String(d.name || "").toLowerCase().includes(q) ||
        (d.specialization || []).join(" ").toLowerCase().includes(q),
    );
  }, [doctors, doctorQuery]);

  const selected = useMemo(
    () => doctors.find((d) => String(d.id) === String(doctorId)),
    [doctors, doctorId],
  );

  const book = async (e) => {
    e.preventDefault();
    setError("");
    setMessage("");
    setLoading(true);
    try {
      const d = await apiRequest("/patient-appointments", {
        method: "POST",
        body: JSON.stringify({
          doctorId: Number(doctorId),
          appointmentDate: date,
          appointmentTime: time,
          reason,
        }),
      });
      setMessage(`Appointment #${d.id} requested successfully for ${date} at ${time}.`);
      setReason("");
      setTime("");
      await load();
    } catch (err) {
      setError(err.message);
    } finally {
      setLoading(false);
    }
  };

  const cancel = async (id) => {
    if (!window.confirm("Cancel this appointment?")) return;
    try {
      await apiRequest(`/patient-appointments/${id}/cancel`, { method: "POST" });
      setMessage(`Appointment #${id} cancelled.`);
      await load();
    } catch (e) {
      setError(e.message);
    }
  };

  const loadRescheduleSlots = async (apptId, docId, targetDate) => {
    setReschedule({ id: apptId, doctorId: docId, date: targetDate, slots: [], time: "", loadingSlots: true });
    try {
      const s = await apiRequest(`/patient-appointments/doctors/${docId}/slots?date=${targetDate}`);
      setReschedule((prev) => ({ ...prev, slots: Array.isArray(s) ? s : [], loadingSlots: false }));
    } catch (e) {
      setError(e.message);
      setReschedule((prev) => ({ ...prev, loadingSlots: false }));
    }
  };

  const submitReschedule = async () => {
    if (!reschedule.id || !reschedule.date || !reschedule.time) return;
    setError("");
    setMessage("");
    try {
      await apiRequest(`/patient-appointments/${reschedule.id}/reschedule`, {
        method: "POST",
        body: JSON.stringify({ appointmentDate: reschedule.date, appointmentTime: reschedule.time }),
      });
      setMessage(`Appointment #${reschedule.id} rescheduled to ${reschedule.date} at ${String(reschedule.time).slice(0, 5)}.`);
      setReschedule({ id: null, doctorId: "", date: today, slots: [], time: "", loadingSlots: false });
      await load();
    } catch (e) {
      setError(e.message);
    }
  };

  return (
    <PatientShell title="Appointments" subtitle="Book & manage visits">
      {error && <div role="alert" className="status-banner status-banner--error">{error}</div>}
      {message && <div role="status" className="status-banner status-banner--success">{message}</div>}

      <section className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
        <div className="flex flex-col justify-between gap-3 sm:flex-row sm:items-center">
          <div>
            <h1 className="text-2xl font-bold text-slate-900">Find a doctor & book a slot</h1>
            <p className="mt-1 text-sm text-slate-500">Choose a specialist, pick a date, and tap an available time slot.</p>
          </div>
          <div className="relative w-full sm:w-64">
            <Search className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-slate-400" />
            <input
              type="search"
              className="input pl-9"
              placeholder="Filter doctor or specialty..."
              aria-label="Filter doctors by name or specialty"
              value={doctorQuery}
              onChange={(e) => setDoctorQuery(e.target.value)}
            />
          </div>
        </div>

        <form onSubmit={book} className="mt-5 space-y-5">
          <div className="grid gap-4 md:grid-cols-2">
            <div>
              <label htmlFor="appt-doctor" className="label-ui">Doctor</label>
              <select
                id="appt-doctor"
                className="input-ui"
                value={doctorId}
                onChange={(e) => setDoctorId(e.target.value)}
                required
              >
                <option value="">Select doctor ({filteredDoctors.length} available)</option>
                {filteredDoctors.map((d) => (
                  <option key={d.id} value={d.id}>
                    {d.name} · {(d.specialization || []).join(", ") || "General"} · ₹{d.consultationFee || 0}
                  </option>
                ))}
              </select>
            </div>

            <div>
              <label htmlFor="appt-date" className="label-ui">Date</label>
              <input
                id="appt-date"
                className="input-ui"
                type="date"
                min={today}
                value={date}
                onChange={(e) => setDate(e.target.value)}
                required
              />
            </div>
          </div>

          <div>
            <span className="label-ui">Available time slots</span>
            {!doctorId ? (
              <p className="rounded-xl border border-dashed border-slate-200 p-4 text-sm text-slate-500">
                Select a doctor above to view open slots.
              </p>
            ) : loadingSlots ? (
              <p className="text-sm text-slate-500">Loading available slots...</p>
            ) : slots.length === 0 ? (
              <div className="rounded-xl border border-dashed border-amber-200 bg-amber-50/50 p-4 text-sm text-amber-800 space-y-2">
                <p>No slots available on {date}.</p>
                {availabilityMeta.weeklyWindows.length > 0 && (
                  <p className="text-xs text-amber-700">
                    Clinic hours:{" "}
                    {availabilityMeta.weeklyWindows
                      .slice(0, 6)
                      .map((w) => `${w.dayOfWeek?.slice(0, 3)} ${String(w.startTime).slice(0, 5)}–${String(w.endTime).slice(0, 5)}`)
                      .join(" · ")}
                  </p>
                )}
                {availabilityMeta.nextAvailableDate && (
                  <button
                    type="button"
                    onClick={() => setDate(availabilityMeta.nextAvailableDate)}
                    className="rounded-lg bg-amber-700 px-3 py-1.5 text-xs font-semibold text-white hover:bg-amber-800 transition"
                  >
                    Jump to next open date ({availabilityMeta.nextAvailableDate})
                  </button>
                )}
              </div>
            ) : (
              <div className="flex flex-wrap gap-2" role="radiogroup" aria-label="Available time slots">
                {slots.map((s) => {
                  const picked = time === s;
                  return (
                    <button
                      key={s}
                      type="button"
                      role="radio"
                      aria-checked={picked}
                      onClick={() => setTime(s)}
                      className={`inline-flex items-center gap-1.5 rounded-xl border px-3.5 py-2 text-sm font-semibold transition ${
                        picked
                          ? "border-[#1F3A5F] bg-[#1F3A5F] text-white shadow-sm"
                          : "border-slate-200 bg-slate-50 text-slate-700 hover:border-[#2A9D8F] hover:bg-white"
                      }`}
                    >
                      <Clock className="h-3.5 w-3.5" />
                      {String(s).slice(0, 5)}
                    </button>
                  );
                })}
              </div>
            )}
          </div>

          <div>
            <label htmlFor="appt-reason" className="label-ui">Reason for visit</label>
            <input
              id="appt-reason"
              className="input-ui"
              value={reason}
              onChange={(e) => setReason(e.target.value)}
              placeholder="e.g. Follow-up, chest discomfort, routine checkup"
            />
          </div>

          <div className="flex flex-wrap items-center justify-between gap-3 border-t border-slate-100 pt-4">
            <div className="flex items-center gap-2 text-sm text-slate-600">
              <Stethoscope className="h-4 w-4 text-[#2A9D8F]" />
              {selected ? (
                <span>
                  <b>{selected.name}</b> · Fee ₹{selected.consultationFee || 0}
                  {time ? ` · ${date} at ${time}` : ""}
                </span>
              ) : (
                <span>No doctor selected</span>
              )}
            </div>
            <button className="btn-primary" disabled={loading || !selected || !time}>
              {loading ? "Booking..." : "Request Appointment"}
            </button>
          </div>
        </form>
      </section>

      <section className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
        <h2 className="flex items-center gap-2 text-lg font-bold text-slate-900">
          <Calendar className="h-4 w-4 text-[#1F3A5F]" />
          My appointments
        </h2>
        <div className="mt-4 space-y-3">
          {mine.length === 0 ? (
            <div className="rounded-xl border border-dashed border-slate-200 p-6 text-center text-sm text-slate-500">
              No appointments yet.
            </div>
          ) : (
            mine.map((a) => {
              const docName =
                a.doctorName ||
                doctors.find((d) => String(d.id) === String(a.doctorId))?.name ||
                `Doctor #${a.doctorId}`;
              const activeAppt = !["COMPLETED", "CANCELLED", "NO_SHOW"].includes(a.status);
              return (
                <div
                  key={a.id}
                  className="rounded-xl border border-slate-200 p-4"
                >
                  <div className="flex flex-col justify-between gap-3 md:flex-row md:items-center">
                    <div>
                      <div className="flex flex-wrap items-center gap-2">
                        <span className="font-semibold text-slate-900">
                          {docName} · #{a.id}
                        </span>
                        <span className={`rounded-full px-2.5 py-0.5 text-xs font-semibold ${STATUS_STYLE[a.status] || "bg-slate-100 text-slate-700"}`}>
                          {a.status}
                        </span>
                      </div>
                      <div className="mt-1 text-sm text-slate-500">
                        {a.appointmentDate} · {String(a.appointmentTime || "").slice(0, 5)}
                        {a.reason ? ` · ${a.reason}` : ""}
                      </div>
                    </div>
                    {activeAppt && (
                      <div className="flex flex-wrap gap-2">
                        <button
                          type="button"
                          className="btn-secondary px-3 py-1.5 text-xs"
                          onClick={() => loadRescheduleSlots(a.id, a.doctorId, a.appointmentDate >= today ? a.appointmentDate : today)}
                        >
                          Reschedule
                        </button>
                        <button type="button" className="btn-danger px-3 py-1.5 text-xs" onClick={() => cancel(a.id)}>
                          Cancel
                        </button>
                      </div>
                    )}
                  </div>

                  {reschedule.id === a.id && (
                    <div className="mt-3 space-y-3 rounded-xl border border-slate-200 bg-slate-50 p-3">
                      <div className="flex flex-wrap items-center gap-3">
                        <input
                          type="date"
                          className="input max-w-[180px]"
                          min={today}
                          value={reschedule.date}
                          onChange={(e) => loadRescheduleSlots(a.id, a.doctorId, e.target.value)}
                        />
                        {reschedule.loadingSlots ? (
                          <span className="text-xs text-slate-500">Loading slots...</span>
                        ) : reschedule.slots.length === 0 ? (
                          <span className="text-xs text-amber-700">No slots on this date.</span>
                        ) : (
                          <div className="flex flex-wrap gap-1.5">
                            {reschedule.slots.map((s) => (
                              <button
                                key={s}
                                type="button"
                                onClick={() => setReschedule((prev) => ({ ...prev, time: s }))}
                                className={`rounded-lg border px-2.5 py-1 text-xs font-semibold ${
                                  reschedule.time === s
                                    ? "border-[#1F3A5F] bg-[#1F3A5F] text-white"
                                    : "border-slate-200 bg-white text-slate-700"
                                }`}
                              >
                                {String(s).slice(0, 5)}
                              </button>
                            ))}
                          </div>
                        )}
                      </div>
                      <div className="flex gap-2">
                        <button
                          type="button"
                          className="btn-primary px-3 py-1.5 text-xs"
                          disabled={!reschedule.time}
                          onClick={submitReschedule}
                        >
                          Confirm New Slot
                        </button>
                        <button
                          type="button"
                          className="btn-secondary px-3 py-1.5 text-xs"
                          onClick={() => setReschedule({ id: null, doctorId: "", date: today, slots: [], time: "", loadingSlots: false })}
                        >
                          Close
                        </button>
                      </div>
                    </div>
                  )}
                </div>
              );
            })
          )}
        </div>
      </section>
    </PatientShell>
  );
}
