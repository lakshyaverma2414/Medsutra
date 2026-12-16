import React, { useEffect, useMemo, useState } from "react";
import { API_BASE_URL as API, authHeaders, apiRequest as api, getTokenPayload } from "../../../utils/apiClient";

const tokenRole = () => getTokenPayload()?.role || "";

const TAB_LABELS = {
  "doctor-workspace": "Doctor Desk",
  "nurse-workspace": "Nurse Desk",
  "reception-workspace": "Reception Desk",
  overview: "Overview",
  reports: "Analytics",
  patients: "Patients",
  appointments: "Appointments",
  clinical: "Consultation",
  laboratory: "Laboratory",
  pharmacy: "Pharmacy",
  billing: "Billing",
  notifications: "Alerts",
  doctors: "Doctors",
  ambulances: "Ambulances",
  operations: "Inpatient & Wards",
  staff: "Staff & Roles",
};

const formatBloodGroup = (g) =>
  String(g || "")
    .replaceAll("_POSITIVE", "+")
    .replaceAll("_PLUS", "+")
    .replaceAll("_NEGATIVE", "-")
    .replaceAll("_MINUS", "-");

const Card = ({ title, value, subtitle }) => <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm"><p className="text-xs font-semibold uppercase tracking-wider text-slate-400">{title}</p><p className="mt-2 text-3xl font-bold text-slate-900">{value}</p>{subtitle && <p className="mt-1 text-xs text-slate-500">{subtitle}</p>}</div>;

export default function HospitalManagementPage() {
  const [dashboard, setDashboard] = useState(null);
  const [patients, setPatients] = useState([]);
  const [patientProfile, setPatientProfile] = useState(null);
  const [clinicalTimeline, setClinicalTimeline] = useState([]);
  const [loadingProfile, setLoadingProfile] = useState(false);
  const [appointments, setAppointments] = useState([]);
  const [doctors, setDoctors] = useState([]);
  const [schedules, setSchedules] = useState([]);
  const [wards, setWards] = useState([]);
  const [beds, setBeds] = useState([]);
  const [admissions, setAdmissions] = useState([]);
  const [inpatient, setInpatient] = useState({ admissionId:"", note:"", noteType:"PROGRESS", dischargeSummary:"", diagnosis:"", treatmentSummary:"", conditionAtDischarge:"STABLE", followUpInstructions:"" });
  const [dischargeReadiness, setDischargeReadiness] = useState(null);
  const [inpatientResult, setInpatientResult] = useState(null);
  const [savingInpatient, setSavingInpatient] = useState(false);
  const [active, setActive] = useState(() => {
    const r = tokenRole();
    if (r === "DOCTOR") return "doctor-workspace";
    if (r === "NURSE") return "nurse-workspace";
    if (r === "RECEPTIONIST") return "reception-workspace";
    if (r === "LAB_TECHNICIAN") return "laboratory";
    if (r === "PHARMACIST") return "pharmacy";
    if (r === "BILLING_STAFF") return "billing";
    return "appointments";
  });
  const [error, setError] = useState("");
  const [clinical, setClinical] = useState({ appointmentId:"", diagnosis:"", symptoms:"", vitals:"", clinicalNotes:"", medicinesJson:"", instructions:"", followUpDate:"", labTestName:"", labPriority:"NORMAL", labClinicalNote:"" });
  const [clinicalResult, setClinicalResult] = useState(null);
  const [savingClinical, setSavingClinical] = useState(false);
  const [labOrders, setLabOrders] = useState([]);
  const [labTests, setLabTests] = useState([]);
  const [labForm, setLabForm] = useState({ patientId:"", testCode:"", priority:"NORMAL", clinicalNote:"" });
  const [labResult, setLabResult] = useState(null);
  const [labAction, setLabAction] = useState({ orderId: null, mode: "", value: "" });
  const [medicines, setMedicines] = useState([]);
  const [medicineForm, setMedicineForm] = useState({ name: "", strength: "", unit: "TABLET", stock: "50", reorderLevel: "10", unitPrice: "25", supplier: "" });
  const [rescheduleDraft, setRescheduleDraft] = useState({ id: null, appointmentDate: "", appointmentTime: "" });
  const [bills, setBills] = useState([]);
  const [selectedBill, setSelectedBill] = useState(null);
  const [billPayment, setBillPayment] = useState({ amount: "", paymentMethod: "CASH" });
  const [staff, setStaff] = useState([]);
  const [notifications, setNotifications] = useState([]);
  const [ambulances, setAmbulances] = useState([]);
  const [emergencies, setEmergencies] = useState([]);
  const [ambulanceForm, setAmbulanceForm] = useState({registrationNumber:"",type:"BLS",driverName:"",driverPhone:""});
  const [dispatchForm, setDispatchForm] = useState({ambulanceId:"",emergencyId:""});
  const [analytics, setAnalytics] = useState(null);
  const [reportRange, setReportRange] = useState({from:"", to:""});
  const [loadingAnalytics, setLoadingAnalytics] = useState(false);
  const [doctorWorkspace, setDoctorWorkspace] = useState(null);
  const [doctorDate, setDoctorDate] = useState(new Date().toISOString().slice(0,10));
  const [doctorPatient, setDoctorPatient] = useState(null);
  const [nurseWorkspace, setNurseWorkspace] = useState(null);
  const [nurseObservation, setNurseObservation] = useState({admissionId:"",temperature:"",bloodPressure:"",pulse:"",respiratoryRate:"",oxygenSaturation:"",painScore:"",notes:""});
  const [nurseMedication, setNurseMedication] = useState({admissionId:"",medicineName:"",dose:"",route:"ORAL",status:"GIVEN",notes:""});
  const [nurseTask, setNurseTask] = useState({admissionId:"",taskType:"VITALS",description:"",priority:"NORMAL",dueAt:""});
  const [loadingDoctorWorkspace, setLoadingDoctorWorkspace] = useState(false);
  const [staffForm, setStaffForm] = useState({name:"",email:"",password:"pass123",role:"NURSE",phone:"",department:""});
  const [receptionWorkspace, setReceptionWorkspace] = useState(null);
  const [receptionDate, setReceptionDate] = useState(new Date().toISOString().slice(0,10));
  const [receptionPatient, setReceptionPatient] = useState({name:"",age:"",gender:"",bloodGroup:"",phone:"",email:"",condition:""});
  const [receptionAppointment, setReceptionAppointment] = useState({patientId:"",doctorId:"",appointmentDate:new Date().toISOString().slice(0,10),appointmentTime:"",reason:"Consultation"});
  const [availableSlots, setAvailableSlots] = useState([]);
  const [availabilityMeta, setAvailabilityMeta] = useState({ nextAvailableDate: null, weeklyWindows: [] });
  const [loadingSlots, setLoadingSlots] = useState(false);
  const [apptSuccess, setApptSuccess] = useState("");
  const [apptFilter, setApptFilter] = useState({ query: "", scope: "ALL", status: "ALL" });
  const [apptReschedule, setApptReschedule] = useState({ id: null, doctorId: "", date: "", slots: [], time: "", loadingSlots: false });
  const [scheduleForm, setScheduleForm] = useState({ doctorId: "", dayOfWeek: "MONDAY", startTime: "09:00", endTime: "13:00", slotMinutes: "30" });
  const [patientQuery, setPatientQuery] = useState("");
  const [prescriptions, setPrescriptions] = useState([]);
  const [auditLogs, setAuditLogs] = useState([]);
  const [doctorForm, setDoctorForm] = useState({ name: "", department: "General Medicine", qualification: "", consultationFee: "500" });
  const [admitForm, setAdmitForm] = useState({ patientId: "", bedId: "", admissionType: "GENERAL" });
  const isAdmin = tokenRole() === "HOSPITAL_ADMIN";

  const load = async () => {
    try {
      setError("");
      const safe = (path, fallback = []) => api(path).catch(() => fallback);
      const [d, p, a, dr, sc, w, b, ad, lo, lt, md, rx, bl, no, am, em] = await Promise.all([
        safe("/reports/dashboard", null),
        safe("/patients"),
        safe("/appointments"),
        safe("/doctors"),
        safe("/appointments/schedules"),
        safe("/wards"),
        safe("/wards/beds"),
        safe("/wards/admissions"),
        safe("/lab/orders"),
        safe("/lab/tests"),
        safe("/pharmacy/medicines"),
        safe("/prescriptions"),
        safe("/billing"),
        safe("/notifications"),
        safe("/ambulances"),
        safe("/emergencies"),
      ]);
      setDashboard(d); setPatients(p); setAppointments(a); setDoctors(dr); setSchedules(sc); setWards(w); setBeds(b); setAdmissions(ad); setLabOrders(lo); setLabTests(lt); setMedicines(md); setPrescriptions(rx); setBills(bl); setNotifications(no); setAmbulances(am); setEmergencies(em);
      if (isAdmin) {
        const [st, au] = await Promise.all([safe("/staff"), safe("/audit-logs")]);
        setStaff(st);
        setAuditLogs(au);
      }
    } catch (e) { setError(e.message); }
  };
  useEffect(() => { load(); }, []);

  const loadAnalytics = async () => {
    try {
      setLoadingAnalytics(true); setError("");
      const q = reportRange.from || reportRange.to ? `?from=${reportRange.from || reportRange.to}&to=${reportRange.to || reportRange.from}` : "";
      setAnalytics(await api(`/reports/analytics${q}`));
    } catch (e) { setError(e.message); } finally { setLoadingAnalytics(false); }
  };

  const today = useMemo(() => new Date().toISOString().slice(0, 10), []);
  const todayAppointments = appointments.filter((a) => a.appointmentDate === today);

  const loadDoctorWorkspace = async () => {
    try { setLoadingDoctorWorkspace(true); setError(""); const w = await api(`/doctor-workspace?date=${doctorDate}`); setDoctorWorkspace(w); }
    catch(e) { setError(e.message); } finally { setLoadingDoctorWorkspace(false); }
  };
  const openDoctorPatient = async (patientId) => {
    try { setDoctorPatient(await api(`/patients/${patientId}/profile`)); } catch(e) { setError(e.message); }
  };
  useEffect(() => { if (active === "doctor-workspace" && tokenRole() === "DOCTOR") loadDoctorWorkspace(); }, [active, doctorDate]);
  const loadNurseWorkspace = async () => { try { setError(""); setNurseWorkspace(await api("/nurse-workspace")); } catch(e) { setError(e.message); } };
  useEffect(() => { if (active === "nurse-workspace" && tokenRole() === "NURSE") loadNurseWorkspace(); }, [active]);
  const loadReceptionWorkspace = async () => { try { setError(""); setReceptionWorkspace(await api(`/receptionist-workspace?date=${receptionDate}`)); } catch(e) { setError(e.message); } };
  useEffect(() => { if (active === "reception-workspace" && ["RECEPTIONIST","HOSPITAL_ADMIN"].includes(tokenRole())) loadReceptionWorkspace(); }, [active, receptionDate]);
  useEffect(() => {
    if (!receptionAppointment.doctorId || !receptionAppointment.appointmentDate) {
      setAvailableSlots([]);
      setAvailabilityMeta({ nextAvailableDate: null, weeklyWindows: [] });
      return;
    }
    setLoadingSlots(true);
    setReceptionAppointment((prev) => ({ ...prev, appointmentTime: "" }));
    api(`/appointments/doctors/${receptionAppointment.doctorId}/availability?date=${receptionAppointment.appointmentDate}`)
      .then((d) => {
        if (Array.isArray(d)) {
          setAvailableSlots(d);
          setAvailabilityMeta({ nextAvailableDate: null, weeklyWindows: [] });
        } else {
          setAvailableSlots(Array.isArray(d?.slots) ? d.slots : []);
          setAvailabilityMeta({
            nextAvailableDate: d?.nextAvailableDate || null,
            weeklyWindows: Array.isArray(d?.weeklyWindows) ? d.weeklyWindows : [],
          });
        }
      })
      .catch(() => {
        setAvailableSlots([]);
        setAvailabilityMeta({ nextAvailableDate: null, weeklyWindows: [] });
      })
      .finally(() => setLoadingSlots(false));
  }, [receptionAppointment.doctorId, receptionAppointment.appointmentDate]);

  const loadAppointmentRescheduleSlots = async (appt, targetDate) => {
    setApptReschedule({ id: appt.id, doctorId: appt.doctorId, date: targetDate, slots: [], time: "", loadingSlots: true });
    try {
      const d = await api(`/appointments/doctors/${appt.doctorId}/availability?date=${targetDate}`);
      const slotList = Array.isArray(d) ? d : (Array.isArray(d?.slots) ? d.slots : []);
      setApptReschedule((prev) => ({ ...prev, slots: slotList, loadingSlots: false }));
    } catch (e) {
      setError(e.message);
      setApptReschedule((prev) => ({ ...prev, loadingSlots: false }));
    }
  };

  const tabs = [ ...(tokenRole() === "DOCTOR" ? ["doctor-workspace"] : []), ...(tokenRole() === "NURSE" ? ["nurse-workspace"] : []), ...( ["RECEPTIONIST","HOSPITAL_ADMIN"].includes(tokenRole()) ? ["reception-workspace"] : []), "appointments", "overview", "reports", "patients", "clinical", "laboratory", "pharmacy", "billing", "notifications", "doctors", "ambulances", "operations", ...(isAdmin ? ["staff"] : [])];
  return <div className="page-wrap"><div className="shell space-y-6">
    <div className="flex flex-col justify-between gap-4 md:flex-row md:items-end">
      <div><p className="text-xs font-semibold uppercase tracking-[0.2em] text-slate-400">Hospital Management System</p><h2 className="mt-1 text-3xl font-bold text-slate-900">Hospital Operations</h2><p className="mt-1 text-sm text-slate-500">Patients, appointments, doctors, medical workflows and hospital resources in one workspace.</p></div>
      <button onClick={load} className="btn-secondary">Refresh</button>
    </div>
    {error && (
      <div role="alert" className="flex items-center justify-between gap-3 rounded-xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700">
        <span>{error}</span>
        <button type="button" onClick={() => setError("")} className="text-xs font-semibold underline">Dismiss</button>
      </div>
    )}
    <div className="flex gap-2 overflow-x-auto pb-1 sm:flex-wrap" role="tablist" aria-label="HMS modules">
      {tabs.map((t) => (
        <button
          key={t}
          type="button"
          role="tab"
          aria-selected={active === t}
          onClick={() => setActive(t)}
          className={`shrink-0 rounded-xl px-4 py-2 text-sm font-semibold transition ${
            active === t
              ? "bg-[#1F3A5F] text-white shadow-sm"
              : "bg-white text-slate-600 border border-slate-200 hover:bg-slate-100"
          }`}
        >
          {TAB_LABELS[t] || t[0].toUpperCase() + t.slice(1)}
        </button>
      ))}
    </div>
    {active === "doctor-workspace" && <section className="space-y-5">
      <div className="rounded-2xl border border-slate-200 bg-white p-5"><div className="flex flex-col justify-between gap-4 md:flex-row md:items-end"><div><p className="text-xs font-semibold uppercase tracking-wider text-slate-400">Doctor Workspace</p><h3 className="mt-1 text-2xl font-bold">{doctorWorkspace?.doctor?.name || "My Clinical Workspace"}</h3><p className="mt-1 text-sm text-slate-500">Today's schedule, assigned patients and consultation workflow.</p></div><div className="flex gap-2"><input type="date" className="input" value={doctorDate} onChange={e=>setDoctorDate(e.target.value)}/><button className="btn-secondary" onClick={loadDoctorWorkspace}>{loadingDoctorWorkspace?"Loading…":"Refresh"}</button></div></div></div>
      {doctorWorkspace && <div className="grid gap-5 lg:grid-cols-[1.2fr_0.8fr]">
        <div className="rounded-2xl border border-slate-200 bg-white p-5"><div className="flex items-center justify-between"><h3 className="font-bold">Appointments · {doctorWorkspace.date}</h3><span className="rounded-full bg-slate-100 px-3 py-1 text-xs font-bold">{doctorWorkspace.appointments.length} scheduled</span></div><div className="mt-4 space-y-3">{doctorWorkspace.appointments.map(a=><div key={a.id} className="rounded-xl border border-slate-200 p-4"><div className="flex flex-wrap items-center justify-between gap-2"><div><b>#{a.id} · {a.patientName||`Patient #${a.patientId}`}</b><p className="text-sm text-slate-500">{String(a.appointmentTime||"").slice(0,5)} · {a.reason || "Consultation"}</p></div><span className="rounded-full bg-slate-100 px-3 py-1 text-xs font-bold">{a.status}</span></div><div className="mt-3 flex flex-wrap gap-2"><button className="btn-secondary px-3 py-1 text-xs" onClick={()=>openDoctorPatient(a.patientId)}>Open Patient</button><button className="btn-primary px-3 py-1 text-xs" disabled={a.status === "COMPLETED" || a.status === "CANCELLED"} onClick={()=>{setClinical({...clinical,appointmentId:String(a.id)});setActive("clinical");}}>Start Consultation</button></div></div>)}{!doctorWorkspace.appointments.length&&<p className="py-8 text-center text-sm text-slate-500">No appointments for this date.</p>}</div></div>
        <div className="rounded-2xl border border-slate-200 bg-white p-5"><h3 className="font-bold">Doctor Profile</h3><div className="mt-4 space-y-2 text-sm"><p><b>Department:</b> {doctorWorkspace.doctor.department || "—"}</p><p><b>Qualification:</b> {doctorWorkspace.doctor.qualification || "—"}</p><p><b>Experience:</b> {doctorWorkspace.doctor.experienceYears ?? "—"} years</p><p><b>Consultation Fee:</b> ₹{doctorWorkspace.doctor.consultationFee ?? 0}</p><p><b>Specialization:</b> {(doctorWorkspace.doctor.specialization || []).join(", ") || "—"}</p></div><hr className="my-4"/><h4 className="font-semibold">Patient Snapshot</h4>{doctorPatient ? <div className="mt-3 rounded-xl bg-slate-50 p-4"><b>{doctorPatient.patient?.name}</b><p className="text-sm text-slate-500">Age {doctorPatient.patient?.age ?? "—"} · {doctorPatient.patient?.gender || "—"} · {doctorPatient.patient?.bloodGroup || "—"}</p><p className="mt-2 text-sm"><b>Allergies:</b> {doctorPatient.patient?.allergies || "None recorded"}</p><p className="text-sm"><b>Medical history:</b> {doctorPatient.patient?.medicalHistory || "None recorded"}</p><p className="mt-2 text-xs text-slate-500">Records: {doctorPatient.medicalRecords?.length || 0} · Prescriptions: {doctorPatient.prescriptions?.length || 0} · Labs: {doctorPatient.labReports?.length || 0}</p></div> : <p className="mt-3 text-sm text-slate-500">Select Open Patient from an appointment.</p>}</div>
      </div>}
    </section>}
    {active === "nurse-workspace" && <section className="space-y-5">
      <div className="rounded-2xl border border-slate-200 bg-white p-5"><div className="flex items-center justify-between"><div><p className="text-xs font-semibold uppercase tracking-wider text-slate-400">Nursing Workspace</p><h3 className="mt-1 text-2xl font-bold">Ward Clinical Dashboard</h3><p className="mt-1 text-sm text-slate-500">Active patients, observations, medication administration and care tasks.</p></div><button className="btn-secondary" onClick={loadNurseWorkspace}>Refresh</button></div></div>
      <div className="grid gap-4 sm:grid-cols-3"><Card title="Active Patients" value={nurseWorkspace?.totalActive ?? 0}/><Card title="Assigned Nurse" value={nurseWorkspace?.staffId || "—"}/><Card title="Ward Admissions" value={(nurseWorkspace?.activeAdmissions || []).length}/></div>
      <div className="grid gap-5 lg:grid-cols-2">
        <div className="rounded-2xl border border-slate-200 bg-white p-5"><h3 className="font-bold">Record Vitals</h3><div className="mt-4 grid gap-2 sm:grid-cols-2"><select className="input sm:col-span-2" value={nurseObservation.admissionId} onChange={e=>setNurseObservation({...nurseObservation,admissionId:e.target.value})}><option value="">Select admitted patient</option>{(nurseWorkspace?.activeAdmissions||[]).map(a=><option key={a.id} value={a.id}>Admission #{a.id} · Patient #{a.patientId} · Bed #{a.bedId}</option>)}</select><input className="input" placeholder="Temperature" value={nurseObservation.temperature} onChange={e=>setNurseObservation({...nurseObservation,temperature:e.target.value})}/><input className="input" placeholder="Blood pressure" value={nurseObservation.bloodPressure} onChange={e=>setNurseObservation({...nurseObservation,bloodPressure:e.target.value})}/><input className="input" placeholder="Pulse" value={nurseObservation.pulse} onChange={e=>setNurseObservation({...nurseObservation,pulse:e.target.value})}/><input className="input" placeholder="Respiratory rate" value={nurseObservation.respiratoryRate} onChange={e=>setNurseObservation({...nurseObservation,respiratoryRate:e.target.value})}/><input className="input" placeholder="Oxygen saturation" value={nurseObservation.oxygenSaturation} onChange={e=>setNurseObservation({...nurseObservation,oxygenSaturation:e.target.value})}/><input className="input" placeholder="Pain score" value={nurseObservation.painScore} onChange={e=>setNurseObservation({...nurseObservation,painScore:e.target.value})}/><textarea className="input sm:col-span-2" placeholder="Nursing observation / notes" value={nurseObservation.notes} onChange={e=>setNurseObservation({...nurseObservation,notes:e.target.value})}/><button className="btn-primary sm:col-span-2" disabled={!nurseObservation.admissionId} onClick={async()=>{try{await api(`/nurse-workspace/admissions/${nurseObservation.admissionId}/observations`,{method:"POST",body:JSON.stringify(nurseObservation)});setNurseObservation({...nurseObservation,temperature:"",bloodPressure:"",pulse:"",respiratoryRate:"",oxygenSaturation:"",painScore:"",notes:""});}catch(e){setError(e.message)}}}>Record Vitals</button></div></div>
        <div className="rounded-2xl border border-slate-200 bg-white p-5"><h3 className="font-bold">Medication Administration</h3><div className="mt-4 grid gap-2"><select className="input" value={nurseMedication.admissionId} onChange={e=>setNurseMedication({...nurseMedication,admissionId:e.target.value})}><option value="">Select admitted patient</option>{(nurseWorkspace?.activeAdmissions||[]).map(a=><option key={a.id} value={a.id}>Admission #{a.id} · Patient #{a.patientId}</option>)}</select><input className="input" placeholder="Medicine name" value={nurseMedication.medicineName} onChange={e=>setNurseMedication({...nurseMedication,medicineName:e.target.value})}/><input className="input" placeholder="Dose" value={nurseMedication.dose} onChange={e=>setNurseMedication({...nurseMedication,dose:e.target.value})}/><select className="input" value={nurseMedication.route} onChange={e=>setNurseMedication({...nurseMedication,route:e.target.value})}><option>ORAL</option><option>IV</option><option>IM</option><option>SC</option><option>TOPICAL</option><option>OTHER</option></select><textarea className="input" placeholder="Administration notes" value={nurseMedication.notes} onChange={e=>setNurseMedication({...nurseMedication,notes:e.target.value})}/><button className="btn-primary" disabled={!nurseMedication.admissionId||!nurseMedication.medicineName} onClick={async()=>{try{await api(`/nurse-workspace/admissions/${nurseMedication.admissionId}/medications`,{method:"POST",body:JSON.stringify(nurseMedication)});setNurseMedication({...nurseMedication,medicineName:"",dose:"",notes:""});}catch(e){setError(e.message)}}}>Record Administration</button></div></div>
      </div>
      <div className="rounded-2xl border border-slate-200 bg-white p-5"><h3 className="font-bold">Active Inpatients & Care Tasks</h3><div className="mt-4 space-y-3">{(nurseWorkspace?.activeAdmissions||[]).map(a=><div key={a.id} className="rounded-xl bg-slate-50 p-4"><div className="flex flex-wrap items-center justify-between gap-2"><div><b>Admission #{a.id} · Patient #{a.patientId}</b><p className="text-sm text-slate-500">Bed #{a.bedId} · {a.admissionType || "INPATIENT"}</p></div><span className="rounded-full bg-emerald-100 px-3 py-1 text-xs font-bold text-emerald-700">ADMITTED</span></div><div className="mt-3 flex flex-wrap gap-2"><button className="btn-secondary px-3 py-1 text-xs" onClick={()=>setNurseTask({...nurseTask,admissionId:String(a.id)})}>Create Care Task</button><button className="btn-secondary px-3 py-1 text-xs" onClick={()=>setNurseObservation({...nurseObservation,admissionId:String(a.id)})}>Record Vitals</button><button className="btn-secondary px-3 py-1 text-xs" onClick={()=>setNurseMedication({...nurseMedication,admissionId:String(a.id)})}>Administer Medicine</button></div></div>)}{!(nurseWorkspace?.activeAdmissions||[]).length&&<p className="text-sm text-slate-500">No active inpatient admissions.</p>}</div><div className="mt-5 grid gap-2 md:grid-cols-2"><input className="input" placeholder="Task type" value={nurseTask.taskType} onChange={e=>setNurseTask({...nurseTask,taskType:e.target.value})}/><select className="input" value={nurseTask.priority} onChange={e=>setNurseTask({...nurseTask,priority:e.target.value})}><option>NORMAL</option><option>HIGH</option><option>URGENT</option></select><textarea className="input md:col-span-2" placeholder="Care task description" value={nurseTask.description} onChange={e=>setNurseTask({...nurseTask,description:e.target.value})}/><button className="btn-primary md:col-span-2" disabled={!nurseTask.admissionId||!nurseTask.description} onClick={async()=>{try{await api(`/nurse-workspace/admissions/${nurseTask.admissionId}/tasks`,{method:"POST",body:JSON.stringify(nurseTask)});setNurseTask({...nurseTask,description:""});}catch(e){setError(e.message)}}}>Create Care Task</button></div></div>
    </section>}
    {active === "reports" && <section className="space-y-5">
      <div className="rounded-2xl border border-slate-200 bg-white p-5"><div className="flex flex-col justify-between gap-4 md:flex-row md:items-end"><div><h3 className="font-bold">Hospital Analytics</h3><p className="mt-1 text-sm text-slate-500">Operational, clinical, resource and financial reporting for hospital administrators.</p></div><div className="flex flex-wrap gap-2"><input type="date" className="input" value={reportRange.from} onChange={e=>setReportRange({...reportRange,from:e.target.value})}/><input type="date" className="input" value={reportRange.to} onChange={e=>setReportRange({...reportRange,to:e.target.value})}/><button className="btn-primary" onClick={loadAnalytics}>{loadingAnalytics?"Loading…":"Generate Report"}</button>{analytics&&<button className="btn-secondary" onClick={async()=>{const q=reportRange.from||reportRange.to?`?from=${reportRange.from||reportRange.to}&to=${reportRange.to||reportRange.from}`:"";const res=await fetch(`${API}/reports/analytics/export${q}`,{headers:authHeaders()});const blob=await res.blob();const u=URL.createObjectURL(blob);const a=document.createElement("a");a.href=u;a.download="medsutra-report.csv";a.click();URL.revokeObjectURL(u)}}>Export CSV</button>}</div></div></div>
      {analytics&&<><div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">{Object.entries(analytics.summary||{}).filter(([k])=>["patients","doctors","appointments","completedAppointments","emergencies","admissions","activeAdmissions","labOrders","occupiedBeds","availableBeds","lowStockMedicines","availableAmbulances"].includes(k)).map(([k,v])=><Card key={k} title={k.replaceAll(/([A-Z])/g," $1")} value={v}/>)}</div><div className="grid gap-5 lg:grid-cols-2"><div className="rounded-2xl border border-slate-200 bg-white p-5"><h3 className="font-bold">Financial Summary</h3><div className="mt-4 grid gap-3 sm:grid-cols-3"><Card title="Invoiced" value={`₹${analytics.summary.invoiced}`}/><Card title="Paid" value={`₹${analytics.summary.paid}`}/><Card title="Outstanding" value={`₹${analytics.summary.outstanding}`}/></div></div><div className="rounded-2xl border border-slate-200 bg-white p-5"><h3 className="font-bold">Bed & Inventory</h3><p className="mt-3 text-sm">Bed occupancy: <b>{analytics.summary.bedOccupancyRate}%</b></p><p className="text-sm">Low stock medicines: <b>{analytics.summary.lowStockMedicines}</b></p><p className="text-sm">Expired medicines: <b>{analytics.summary.expiredMedicines}</b></p></div></div><div className="rounded-2xl border border-slate-200 bg-white p-5"><h3 className="font-bold">Daily Operations</h3><div className="mt-4 overflow-auto"><table className="w-full text-left text-sm"><thead><tr className="border-b text-xs uppercase text-slate-400"><th className="py-3">Date</th><th>Appointments</th><th>Emergencies</th><th>Admissions</th><th>Labs</th><th>Invoiced</th><th>Paid</th></tr></thead><tbody>{(analytics.daily||[]).map(r=><tr className="border-b last:border-0" key={r.date}><td className="py-3">{r.date}</td><td>{r.appointments}</td><td>{r.emergencies}</td><td>{r.admissions}</td><td>{r.labOrders}</td><td>₹{r.invoiced}</td><td>₹{r.paid}</td></tr>)}</tbody></table></div></div><div className="grid gap-5 lg:grid-cols-2"><div className="rounded-2xl border border-slate-200 bg-white p-5"><h3 className="font-bold">Appointment Status</h3><div className="mt-3 grid grid-cols-2 gap-2">{Object.entries(analytics.appointmentStatuses||{}).map(([k,v])=><div className="rounded-xl bg-slate-50 p-3" key={k}><b>{k}</b><p className="text-sm text-slate-500">{v}</p></div>)}</div></div><div className="rounded-2xl border border-slate-200 bg-white p-5"><h3 className="font-bold">Emergency Status</h3><div className="mt-3 grid grid-cols-2 gap-2">{Object.entries(analytics.emergencyStatuses||{}).map(([k,v])=><div className="rounded-xl bg-slate-50 p-3" key={k}><b>{k}</b><p className="text-sm text-slate-500">{v}</p></div>)}</div></div></div><div className="rounded-2xl border border-slate-200 bg-white p-5"><h3 className="font-bold">Inventory Watchlist</h3><div className="mt-4 overflow-auto"><table className="w-full text-left text-sm"><thead><tr className="border-b text-xs uppercase text-slate-400"><th className="py-3">Medicine</th><th>Stock</th><th>Reorder</th><th>Expiry</th></tr></thead><tbody>{(analytics.inventory||[]).map(m=><tr className="border-b last:border-0" key={m.id}><td className="py-3 font-semibold">{m.name}</td><td>{m.stock}</td><td>{m.reorderLevel}</td><td>{m.expiryDate}</td></tr>)}</tbody></table></div></div></>}
      {!analytics&&!loadingAnalytics&&<div className="rounded-2xl border border-dashed border-slate-300 bg-slate-50 p-10 text-center text-sm text-slate-500">Select a date range and generate the hospital report.</div>}
    </section>}
    {active === "overview" && <>
      <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4"><Card title="Patients" value={dashboard?.patients ?? "—"} /><Card title="Appointments" value={dashboard?.appointments ?? "—"} /><Card title="Emergency Cases" value={dashboard?.emergencies ?? "—"} /><Card title="Today's Appointments" value={todayAppointments.length} /></div>
      <div className="grid gap-5 lg:grid-cols-2"><section className="rounded-2xl border border-slate-200 bg-white p-5"><h3 className="font-bold text-slate-900">Resource availability</h3><div className="mt-4 grid gap-3 sm:grid-cols-2">{(dashboard?.resources || []).map(r => <div key={r.id} className="flex justify-between rounded-xl bg-slate-50 px-4 py-3"><span>{r.name}</span><b>{r.units}</b></div>)}</div></section><section className="rounded-2xl border border-slate-200 bg-white p-5"><h3 className="font-bold text-slate-900">Blood stock</h3><div className="mt-4 grid gap-3 sm:grid-cols-2">{(dashboard?.bloodStock || []).map(b => <div key={b.id} className="flex justify-between rounded-xl bg-slate-50 px-4 py-3"><span>{formatBloodGroup(b.bloodGroup)}</span><b>{b.units} units</b></div>)}</div></section></div>
    </>}
    {active === "reception-workspace" && <section className="space-y-5">
      <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4"><Card title="Appointments" value={receptionWorkspace?.total ?? 0}/><Card title="Checked In" value={receptionWorkspace?.checkedIn ?? 0}/><Card title="Waiting" value={receptionWorkspace?.waiting ?? 0}/><Card title="Date" value={receptionDate}/></div>
      <div className="grid gap-5 lg:grid-cols-[0.9fr_1.1fr]">
        <div className="space-y-5">
          <section className="rounded-2xl border border-slate-200 bg-white p-5"><h3 className="font-bold">Patient Registration</h3><div className="mt-4 grid gap-3"><input className="input" placeholder="Patient name" value={receptionPatient.name} onChange={e=>setReceptionPatient({...receptionPatient,name:e.target.value})}/><div className="grid grid-cols-2 gap-3"><input className="input" type="number" placeholder="Age" value={receptionPatient.age} onChange={e=>setReceptionPatient({...receptionPatient,age:e.target.value})}/><select className="input" value={receptionPatient.gender} onChange={e=>setReceptionPatient({...receptionPatient,gender:e.target.value})}><option value="">Gender</option><option>MALE</option><option>FEMALE</option><option>OTHER</option></select></div><input className="input" placeholder="Phone" value={receptionPatient.phone} onChange={e=>setReceptionPatient({...receptionPatient,phone:e.target.value})}/><input className="input" placeholder="Email" value={receptionPatient.email} onChange={e=>setReceptionPatient({...receptionPatient,email:e.target.value})}/><input className="input" placeholder="Blood group" value={receptionPatient.bloodGroup} onChange={e=>setReceptionPatient({...receptionPatient,bloodGroup:e.target.value})}/><button className="btn-primary" disabled={!receptionPatient.name} onClick={async()=>{try{const p=await api("/receptionist-workspace/patients",{method:"POST",body:JSON.stringify({...receptionPatient,age:receptionPatient.age?Number(receptionPatient.age):null})});setPatients([...patients,p]);setReceptionAppointment({...receptionAppointment,patientId:String(p.id)});setReceptionPatient({name:"",age:"",gender:"",bloodGroup:"",phone:"",email:"",condition:""});}catch(e){setError(e.message)}}}>Register Patient</button></div></section>
          <section className="rounded-2xl border border-slate-200 bg-white p-5"><h3 className="font-bold">Book Appointment</h3>{apptSuccess&&<div className="mt-3 rounded-xl border border-emerald-200 bg-emerald-50 px-3 py-2 text-xs font-medium text-emerald-800">{apptSuccess}</div>}<div className="mt-4 grid gap-3"><select className="input" value={receptionAppointment.patientId} onChange={e=>setReceptionAppointment({...receptionAppointment,patientId:e.target.value})}><option value="">Select patient</option>{patients.map(p=><option key={p.id} value={p.id}>#{p.id} · {p.name}</option>)}</select><select className="input" value={receptionAppointment.doctorId} onChange={e=>setReceptionAppointment({...receptionAppointment,doctorId:e.target.value})}><option value="">Select doctor</option>{doctors.map(d=><option key={d.id} value={d.id}>#{d.id} · {d.name} ({d.department||"OPD"})</option>)}</select><input className="input" type="date" min={today} value={receptionAppointment.appointmentDate} onChange={e=>setReceptionAppointment({...receptionAppointment,appointmentDate:e.target.value})}/><div><p className="mb-1.5 text-xs font-semibold text-slate-500">Available Schedule Slots</p>{!receptionAppointment.doctorId?<p className="text-xs text-slate-400">Select a doctor to load schedule slots.</p>:loadingSlots?<p className="text-xs text-slate-500">Loading slots...</p>:!availableSlots.length?<div className="space-y-1.5"><p className="text-xs text-amber-700">No free slots on {receptionAppointment.appointmentDate}.</p>{availabilityMeta.nextAvailableDate&&<button type="button" onClick={()=>setReceptionAppointment({...receptionAppointment,appointmentDate:availabilityMeta.nextAvailableDate})} className="rounded-lg bg-amber-700 px-2.5 py-1 text-xs font-semibold text-white">Jump to {availabilityMeta.nextAvailableDate}</button>}</div>:<div className="flex flex-wrap gap-1.5">{availableSlots.map(s=><button key={s} type="button" onClick={()=>setReceptionAppointment({...receptionAppointment,appointmentTime:s})} className={`rounded-lg border px-2.5 py-1 text-xs font-semibold ${receptionAppointment.appointmentTime===s?"border-[#1F3A5F] bg-[#1F3A5F] text-white":"border-slate-200 bg-slate-50 text-slate-700 hover:border-[#2A9D8F]"}`}>{String(s).slice(0,5)}</button>)}</div>}</div><input className="input" placeholder="Reason" value={receptionAppointment.reason} onChange={e=>setReceptionAppointment({...receptionAppointment,reason:e.target.value})}/><button type="button" className="btn-primary" disabled={!receptionAppointment.patientId||!receptionAppointment.doctorId||!receptionAppointment.appointmentTime} onClick={async()=>{try{setError("");setApptSuccess("");const created=await api("/appointments",{method:"POST",body:JSON.stringify({...receptionAppointment,patientId:Number(receptionAppointment.patientId),doctorId:Number(receptionAppointment.doctorId)})});setApptSuccess(`Booked #${created.id} for ${created.appointmentDate} at ${String(created.appointmentTime).slice(0,5)}.`);setReceptionAppointment({...receptionAppointment,appointmentTime:""});await load();await loadReceptionWorkspace();}catch(e){setError(e.message)}}}>Book Appointment</button></div></section>
        </div>
        <section className="rounded-2xl border border-slate-200 bg-white p-5"><div className="flex flex-wrap items-center justify-between gap-3"><div><h3 className="font-bold">Appointment Desk & Queue</h3><p className="text-sm text-slate-500">Check in today's patients and manage the waiting queue.</p></div><input className="input max-w-[180px]" type="date" value={receptionDate} onChange={e=>setReceptionDate(e.target.value)}/></div><div className="mt-4 space-y-3">{(receptionWorkspace?.appointments||[]).map(a=><div key={a.id} className="rounded-xl bg-slate-50 p-4"><div className="flex flex-wrap items-center justify-between gap-3"><div><b>#{a.id} · {a.patientName||`Patient #${a.patientId}`}</b><p className="text-sm text-slate-500">{a.doctorName||`Doctor #${a.doctorId}`} · {String(a.appointmentTime||"").slice(0,5)} · {a.reason||"Consultation"}</p></div><span className="rounded-full bg-slate-200 px-3 py-1 text-xs font-bold">{a.status}{a.queueNumber ? ` · Queue ${a.queueNumber}` : ""}</span></div><div className="mt-3 flex flex-wrap gap-2">{a.status !== "CHECKED_IN" && !["COMPLETED","CANCELLED","NO_SHOW"].includes(a.status) && a.appointmentDate===today && <button className="btn-primary px-3 py-1 text-xs" onClick={async()=>{try{await api(`/receptionist-workspace/appointments/${a.id}/check-in`,{method:"POST"});await loadReceptionWorkspace();await load();}catch(e){setError(e.message)}}}>Check In</button>}{!['COMPLETED','CANCELLED','CHECKED_IN','IN_PROGRESS'].includes(a.status)&&<button type="button" className="btn-secondary px-3 py-1 text-xs" onClick={()=>setRescheduleDraft({id:a.id,appointmentDate:a.appointmentDate,appointmentTime:String(a.appointmentTime||"09:00").slice(0,5)})}>Reschedule</button>}{!['COMPLETED','CANCELLED'].includes(a.status)&&<button type="button" className="btn-secondary px-3 py-1 text-xs" onClick={async()=>{try{await api(`/receptionist-workspace/appointments/${a.id}/cancel`,{method:"POST"});await loadReceptionWorkspace();await load();}catch(e){setError(e.message)}}}>Cancel</button>}</div>{rescheduleDraft.id===a.id&&<div className="mt-3 grid gap-2 rounded-xl border border-slate-200 bg-white p-3 sm:grid-cols-3"><input className="input" type="date" value={rescheduleDraft.appointmentDate} onChange={e=>setRescheduleDraft({...rescheduleDraft,appointmentDate:e.target.value})}/><input className="input" type="time" value={rescheduleDraft.appointmentTime} onChange={e=>setRescheduleDraft({...rescheduleDraft,appointmentTime:e.target.value})}/><div className="flex gap-2"><button type="button" className="btn-primary px-3 py-1 text-xs" onClick={async()=>{try{await api(`/receptionist-workspace/appointments/${a.id}/reschedule`,{method:"POST",body:JSON.stringify({appointmentDate:rescheduleDraft.appointmentDate,appointmentTime:rescheduleDraft.appointmentTime})});setRescheduleDraft({id:null,appointmentDate:"",appointmentTime:""});await loadReceptionWorkspace();await load();}catch(e){setError(e.message)}}}>Save</button><button type="button" className="btn-secondary px-3 py-1 text-xs" onClick={()=>setRescheduleDraft({id:null,appointmentDate:"",appointmentTime:""})}>Cancel</button></div></div>}</div>)}{!(receptionWorkspace?.appointments||[]).length&&<p className="py-10 text-center text-sm text-slate-500">No appointments for this date.</p>}</div></section>
      </div>
    </section>}
    {active === "patients" && <section className="space-y-5">
      <div className="rounded-2xl border border-slate-200 bg-white p-5">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <h3 className="font-bold">Patient Registry ({patients.length})</h3>
          <input className="input max-w-xs text-sm" placeholder="Search name, phone, or blood group..." value={patientQuery} onChange={e=>setPatientQuery(e.target.value)}/>
        </div>
        <div className="mt-4 overflow-auto"><table className="w-full text-left text-sm"><thead><tr className="border-b text-xs uppercase text-slate-400"><th className="py-3">Name</th><th>Age</th><th>Blood Group</th><th>Condition</th><th>Phone</th><th>Profile</th></tr></thead><tbody>{patients.filter(p=>!patientQuery.trim()||`${p.name} ${p.phone} ${p.bloodGroup} ${p.condition}`.toLowerCase().includes(patientQuery.trim().toLowerCase())).map(p=><tr className="border-b last:border-0" key={p.id}><td className="py-3 font-semibold">{p.name}</td><td>{p.age}</td><td>{formatBloodGroup(p.bloodGroup)}</td><td>{p.condition}</td><td>{p.phone}</td><td><button className="btn-secondary px-3 py-1 text-xs" onClick={async()=>{try{setLoadingProfile(true);setError("");setPatientProfile(await api(`/patients/${p.id}/profile`)); setClinicalTimeline(await api(`/patients/${p.id}/clinical-timeline`));}catch(e){setError(e.message)}finally{setLoadingProfile(false)}}}>View Profile</button></td></tr>)}</tbody></table></div>{patientProfile&&<div className="mt-5 rounded-2xl border border-slate-200 bg-slate-50 p-5"><div className="flex items-start justify-between gap-3"><div><h4 className="text-lg font-bold">Patient Profile · #{patientProfile.patient.id}</h4><p className="text-sm text-slate-500">Longitudinal clinical record</p></div><button className="btn-secondary" onClick={()=>setPatientProfile(null)}>Close</button></div><div className="mt-4 grid gap-3 sm:grid-cols-2 lg:grid-cols-4"><Card title="Appointments" value={patientProfile.appointments?.length||0}/><Card title="Medical Records" value={patientProfile.medicalRecords?.length||0}/><Card title="Prescriptions" value={patientProfile.prescriptions?.length||0}/><Card title="Admissions" value={patientProfile.admissions?.length||0}/></div><div className="mt-4 grid gap-4 lg:grid-cols-2"><div className="rounded-xl bg-white p-4"><b>Demographics & Safety</b><p className="mt-2 text-sm">{patientProfile.patient.name} · {patientProfile.patient.age||"—"} · {patientProfile.patient.gender||"—"}</p><p className="text-sm">Blood group: {formatBloodGroup(patientProfile.patient.bloodGroup)||"—"}</p><p className="text-sm">Allergies: {patientProfile.patient.allergies||"None recorded"}</p><p className="text-sm">Emergency contact: {patientProfile.patient.emergencyContact||"—"}</p><p className="text-sm">Medical history: {patientProfile.patient.medicalHistory||"None recorded"}</p></div><div className="rounded-xl bg-white p-4"><b>Latest Clinical Activity</b><div className="mt-2 space-y-2 text-sm">{(patientProfile.medicalRecords||[]).slice(0,4).map(r=><div key={r.id} className="rounded-lg bg-slate-50 p-3"><b>{r.diagnosis}</b><p className="text-xs text-slate-500">{r.visitDate} · {r.symptoms||"No symptoms recorded"}</p></div>)}{!(patientProfile.medicalRecords||[]).length&&<p className="text-slate-500">No medical records yet.</p>}</div></div></div><div className="mt-4 rounded-xl bg-white p-4"><div className="flex items-center justify-between gap-3"><div><b>Unified Clinical Timeline</b><p className="text-xs text-slate-500">Chronological clinical, inpatient, laboratory, medication, discharge and billing activity.</p></div><span className="text-xs text-slate-500">{clinicalTimeline.length} events</span></div><div className="mt-3 max-h-96 space-y-2 overflow-auto">{clinicalTimeline.slice(0,25).map((e,i)=><div key={`${e.type}-${e.sourceId}-${i}`} className="rounded-lg bg-slate-50 p-3 text-sm"><div className="flex flex-wrap justify-between gap-2"><b>{e.title}</b><span className="text-xs text-slate-500">{e.timestamp ? new Date(e.timestamp).toLocaleString() : "—"}</span></div><p className="mt-1 text-slate-600">{e.summary || "No details recorded."}</p><div className="mt-1 text-xs text-slate-400">{e.status || e.type}{e.admissionId ? ` · Admission #${e.admissionId}` : ""}</div></div>)}{!clinicalTimeline.length&&<p className="text-sm text-slate-500">No clinical timeline events.</p>}</div></div><div className="mt-4 grid gap-4 lg:grid-cols-3"><div className="rounded-xl bg-white p-4"><b>Lab Reports</b><p className="mt-2 text-sm">{patientProfile.labReports?.length||0} report(s)</p></div><div className="rounded-xl bg-white p-4"><b>Inpatient Notes</b><p className="mt-2 text-sm">{patientProfile.inpatientNotes?.length||0} note(s)</p></div><div className="rounded-xl bg-white p-4"><b>Billing</b><p className="mt-2 text-sm">{patientProfile.bills?.length||0} bill(s)</p></div></div></div>}
      </div>
    </section>}
    {active === "appointments" && (() => {
      const q = apptFilter.query.trim().toLowerCase();
      const filteredAppts = appointments.filter((a) => {
        if (apptFilter.scope === "TODAY" && a.appointmentDate !== today) return false;
        if (apptFilter.scope === "UPCOMING" && (!a.appointmentDate || a.appointmentDate < today)) return false;
        if (apptFilter.status !== "ALL" && a.status !== apptFilter.status) return false;
        if (q) {
          const hay = `#${a.id} ${a.patientName || ""} ${a.doctorName || ""} ${a.reason || ""}`.toLowerCase();
          if (!hay.includes(q)) return false;
        }
        return true;
      });
      return <section className="space-y-5">
        <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
          <Card title="Total Appointments" value={appointments.length} subtitle="All recorded visits"/>
          <Card title="Today's Schedule" value={todayAppointments.length} subtitle={today}/>
          <Card title="Checked In / Queue" value={appointments.filter(a=>["CHECKED_IN","IN_PROGRESS"].includes(a.status)).length} subtitle="Active OPD queue"/>
          <Card title="Pending Confirmation" value={appointments.filter(a=>a.status==="REQUESTED").length} subtitle="Needs desk review"/>
        </div>
        <div className="grid gap-5 lg:grid-cols-[0.95fr_1.05fr]">
          <div className="space-y-5">
            <div className="rounded-2xl border border-slate-200 bg-white p-5">
              <div className="flex items-center justify-between gap-2">
                <h3 className="font-bold text-slate-900">Book Appointment</h3>
                {tabs.includes("reception-workspace") && (
                  <button type="button" onClick={()=>setActive("reception-workspace")} className="text-xs font-semibold text-[#1F3A5F] hover:underline">
                    New patient? Register at Reception
                  </button>
                )}
              </div>
              {apptSuccess && <div className="mt-3 rounded-xl border border-emerald-200 bg-emerald-50 px-3 py-2 text-xs font-medium text-emerald-800">{apptSuccess}</div>}
              <div className="mt-4 grid gap-3">
                <select className="input" value={receptionAppointment.patientId} onChange={e=>setReceptionAppointment({...receptionAppointment,patientId:e.target.value})}>
                  <option value="">Select patient</option>
                  {patients.map(p=><option key={p.id} value={p.id}>#{p.id} · {p.name}{p.phone?` (${p.phone})`:""}</option>)}
                </select>
                <select className="input" value={receptionAppointment.doctorId} onChange={e=>setReceptionAppointment({...receptionAppointment,doctorId:e.target.value})}>
                  <option value="">Select doctor</option>
                  {doctors.map(d=><option key={d.id} value={d.id}>#{d.id} · {d.name} ({d.department||"OPD"} · ₹{d.consultationFee??0})</option>)}
                </select>
                <input className="input" type="date" min={today} value={receptionAppointment.appointmentDate} onChange={e=>setReceptionAppointment({...receptionAppointment,appointmentDate:e.target.value})}/>
                <div>
                  <div className="mb-1.5 flex flex-wrap items-center justify-between gap-2">
                    <p className="text-xs font-semibold text-slate-500">Available Appointment Window Slots</p>
                    {availabilityMeta.weeklyWindows.length > 0 && (
                      <span className="text-[11px] text-slate-400">
                        {availabilityMeta.weeklyWindows.slice(0,3).map(w=>`${w.dayOfWeek?.slice(0,3)} ${String(w.startTime).slice(0,5)}–${String(w.endTime).slice(0,5)}`).join(", ")}
                      </span>
                    )}
                  </div>
                  {!receptionAppointment.doctorId ? (
                    <p className="text-xs text-slate-400">Select a doctor to load schedule slots.</p>
                  ) : loadingSlots ? (
                    <p className="text-xs text-slate-500">Loading slots...</p>
                  ) : !availableSlots.length ? (
                    <div className="rounded-xl border border-amber-200 bg-amber-50/70 p-3 text-xs text-amber-800 space-y-2">
                      <p>No free slots remaining on {receptionAppointment.appointmentDate}.</p>
                      {availabilityMeta.nextAvailableDate && (
                        <button type="button" onClick={()=>setReceptionAppointment({...receptionAppointment, appointmentDate: availabilityMeta.nextAvailableDate})} className="rounded-lg bg-amber-700 px-2.5 py-1 text-xs font-semibold text-white hover:bg-amber-800">
                          Jump to next open date ({availabilityMeta.nextAvailableDate})
                        </button>
                      )}
                    </div>
                  ) : (
                    <div className="flex flex-wrap gap-1.5">
                      {availableSlots.map(s=><button key={s} type="button" onClick={()=>setReceptionAppointment({...receptionAppointment,appointmentTime:s})} className={`rounded-lg border px-2.5 py-1 text-xs font-semibold ${receptionAppointment.appointmentTime===s?"border-[#1F3A5F] bg-[#1F3A5F] text-white":"border-slate-200 bg-slate-50 text-slate-700 hover:border-[#2A9D8F]"}`}>{String(s).slice(0,5)}</button>)}
                    </div>
                  )}
                </div>
                <div className="flex flex-wrap gap-1.5">
                  {["Consultation", "Follow-up Visit", "Lab Report Review", "Urgent OPD"].map(r=>(
                    <button key={r} type="button" onClick={()=>setReceptionAppointment({...receptionAppointment,reason:r})} className={`rounded-full px-2.5 py-0.5 text-[11px] font-medium border ${receptionAppointment.reason===r?"border-[#1F3A5F] bg-[#1F3A5F]/10 text-[#1F3A5F]":"border-slate-200 text-slate-500 hover:bg-slate-50"}`}>{r}</button>
                  ))}
                </div>
                <input className="input" placeholder="Reason" value={receptionAppointment.reason} onChange={e=>setReceptionAppointment({...receptionAppointment,reason:e.target.value})}/>
                <button type="button" className="btn-primary" disabled={!receptionAppointment.patientId||!receptionAppointment.doctorId||!receptionAppointment.appointmentTime} onClick={async()=>{try{setError("");setApptSuccess("");const created=await api("/appointments",{method:"POST",body:JSON.stringify({...receptionAppointment,patientId:Number(receptionAppointment.patientId),doctorId:Number(receptionAppointment.doctorId)})});setApptSuccess(`Booked #${created.id} for ${created.appointmentDate} at ${String(created.appointmentTime).slice(0,5)}.`);setReceptionAppointment({...receptionAppointment,appointmentTime:""});await load();}catch(e){setError(e.message)}}}>Book Appointment</button>
              </div>
            </div>

            <div className="rounded-2xl border border-slate-200 bg-white p-5">
              <h3 className="font-bold text-slate-900">Manage Clinic Windows</h3>
              <p className="mt-1 text-xs text-slate-500">Add or extend a doctor's bookable OPD schedule window.</p>
              <div className="mt-3 grid gap-2.5 sm:grid-cols-2">
                <select className="input sm:col-span-2" value={scheduleForm.doctorId} onChange={e=>setScheduleForm({...scheduleForm,doctorId:e.target.value})}>
                  <option value="">Select doctor</option>
                  {doctors.map(d=><option key={d.id} value={d.id}>#{d.id} · {d.name}</option>)}
                </select>
                <select className="input" value={scheduleForm.dayOfWeek} onChange={e=>setScheduleForm({...scheduleForm,dayOfWeek:e.target.value})}>
                  {["MONDAY","TUESDAY","WEDNESDAY","THURSDAY","FRIDAY","SATURDAY","SUNDAY"].map(day=><option key={day}>{day}</option>)}
                </select>
                <select className="input" value={scheduleForm.slotMinutes} onChange={e=>setScheduleForm({...scheduleForm,slotMinutes:e.target.value})}>
                  <option value="15">15 min slots</option>
                  <option value="20">20 min slots</option>
                  <option value="30">30 min slots</option>
                  <option value="45">45 min slots</option>
                </select>
                <input className="input" type="time" value={scheduleForm.startTime} onChange={e=>setScheduleForm({...scheduleForm,startTime:e.target.value})}/>
                <input className="input" type="time" value={scheduleForm.endTime} onChange={e=>setScheduleForm({...scheduleForm,endTime:e.target.value})}/>
                <button type="button" className="btn-secondary sm:col-span-2" disabled={!scheduleForm.doctorId} onClick={async()=>{try{setError("");setApptSuccess("");await api("/appointments/schedules",{method:"POST",body:JSON.stringify({...scheduleForm,doctorId:Number(scheduleForm.doctorId),slotMinutes:Number(scheduleForm.slotMinutes||30),active:true})});setApptSuccess("Schedule window added successfully.");await load();}catch(e){setError(e.message)}}}>Add Schedule Window</button>
              </div>
            </div>
          </div>

          <div className="rounded-2xl border border-slate-200 bg-white p-5">
            <div className="flex flex-wrap items-center justify-between gap-3">
              <h3 className="font-bold text-slate-900">Appointments & Queue ({filteredAppts.length})</h3>
              <div className="flex flex-wrap gap-2">
                {["ALL","TODAY","UPCOMING"].map(sc=>(
                  <button key={sc} type="button" onClick={()=>setApptFilter({...apptFilter,scope:sc})} className={`rounded-lg px-2.5 py-1 text-xs font-semibold ${apptFilter.scope===sc?"bg-[#1F3A5F] text-white":"bg-slate-100 text-slate-600"}`}>{sc}</button>
                ))}
              </div>
            </div>
            <div className="mt-3 grid gap-2 sm:grid-cols-2">
              <input className="input text-sm" placeholder="Search patient, doctor, or #id..." value={apptFilter.query} onChange={e=>setApptFilter({...apptFilter,query:e.target.value})}/>
              <select className="input text-sm" value={apptFilter.status} onChange={e=>setApptFilter({...apptFilter,status:e.target.value})}>
                {["ALL","REQUESTED","CONFIRMED","CHECKED_IN","IN_PROGRESS","RESCHEDULED","COMPLETED","CANCELLED","NO_SHOW"].map(st=><option key={st} value={st}>{st==="ALL"?"All Statuses":st}</option>)}
              </select>
            </div>
            <div className="mt-4 grid gap-3 max-h-[680px] overflow-y-auto pr-1">
              {filteredAppts.slice(0, 50).map(a=>(
                <div key={a.id} className="rounded-xl border border-slate-200/80 bg-slate-50/70 p-4">
                  <div className="flex flex-col justify-between gap-2 sm:flex-row sm:items-start">
                    <div>
                      <div className="flex flex-wrap items-center gap-2">
                        <b>#{a.id} · {a.patientName||`Patient #${a.patientId}`}</b>
                        <span className="rounded-full bg-white border border-slate-200 px-2.5 py-0.5 text-[11px] font-bold text-slate-700">
                          {a.status}{a.queueNumber ? ` · Queue #${a.queueNumber}` : ""}
                        </span>
                      </div>
                      <p className="mt-0.5 text-xs text-slate-500">{a.doctorName||`Doctor #${a.doctorId}`} · {a.reason || "Consultation"}</p>
                      <p className="mt-0.5 text-xs font-semibold text-slate-700">{a.appointmentDate} · {String(a.appointmentTime||"").slice(0,5)}</p>
                    </div>
                    <div className="flex flex-wrap gap-1.5">
                      {["REQUESTED","RESCHEDULED"].includes(a.status) && <button type="button" className="btn-secondary px-2.5 py-1 text-xs" onClick={async()=>{try{await api(`/appointments/${a.id}/status`,{method:"PATCH",body:JSON.stringify({status:"CONFIRMED"})});await load();}catch(e){setError(e.message)}}}>Confirm</button>}
                      {["REQUESTED","CONFIRMED","RESCHEDULED"].includes(a.status) && a.appointmentDate === today && <button type="button" className="btn-primary px-2.5 py-1 text-xs" onClick={async()=>{try{await api(`/appointments/${a.id}/check-in`,{method:"POST"});await load();}catch(e){setError(e.message)}}}>Check In</button>}
                      {!["COMPLETED","CANCELLED","CHECKED_IN","IN_PROGRESS"].includes(a.status) && <button type="button" className="btn-secondary px-2.5 py-1 text-xs" onClick={()=>loadAppointmentRescheduleSlots(a, a.appointmentDate >= today ? a.appointmentDate : today)}>Reschedule</button>}
                      {["CONFIRMED","CHECKED_IN","IN_PROGRESS","RESCHEDULED"].includes(a.status) && <button type="button" className="btn-secondary px-2.5 py-1 text-xs" onClick={()=>{setClinical({...clinical,appointmentId:String(a.id)});setActive("clinical");}}>Consult</button>}
                      {!["COMPLETED","CANCELLED","NO_SHOW"].includes(a.status) && <button type="button" className="btn-danger px-2.5 py-1 text-xs" onClick={async()=>{try{await api(`/appointments/${a.id}/status`,{method:"PATCH",body:JSON.stringify({status:"CANCELLED"})});await load();}catch(e){setError(e.message)}}}>Cancel</button>}
                    </div>
                  </div>
                  {apptReschedule.id === a.id && (
                    <div className="mt-3 rounded-xl border border-slate-200 bg-white p-3 space-y-2">
                      <div className="flex flex-wrap items-center gap-2">
                        <input className="input max-w-[160px] text-xs" type="date" min={today} value={apptReschedule.date} onChange={e=>loadAppointmentRescheduleSlots(a, e.target.value)}/>
                        <button type="button" className="btn-secondary px-2.5 py-1 text-xs" onClick={()=>setApptReschedule({id:null,doctorId:"",date:"",slots:[],time:"",loadingSlots:false})}>Close</button>
                      </div>
                      {apptReschedule.loadingSlots ? (
                        <p className="text-xs text-slate-500">Loading slots...</p>
                      ) : !apptReschedule.slots.length ? (
                        <p className="text-xs text-amber-700">No slots open on {apptReschedule.date}.</p>
                      ) : (
                        <div className="flex flex-wrap gap-1.5">
                          {apptReschedule.slots.map(s=>(
                            <button key={s} type="button" onClick={async()=>{try{await api(`/appointments/${a.id}/reschedule`,{method:"POST",body:JSON.stringify({appointmentDate:apptReschedule.date,appointmentTime:s})});setApptReschedule({id:null,doctorId:"",date:"",slots:[],time:"",loadingSlots:false});setApptSuccess(`Rescheduled #${a.id} to ${apptReschedule.date} at ${String(s).slice(0,5)}.`);await load();}catch(e){setError(e.message)}}} className="rounded-lg border border-slate-200 bg-slate-50 px-2.5 py-1 text-xs font-semibold hover:border-[#1F3A5F] hover:bg-[#1F3A5F] hover:text-white">{String(s).slice(0,5)}</button>
                          ))}
                        </div>
                      )}
                    </div>
                  )}
                </div>
              ))}
              {!filteredAppts.length && <p className="py-6 text-center text-sm text-slate-500">No appointments match the current filter.</p>}
            </div>
          </div>
        </div>
      </section>;
    })()}
    {active === "clinical" && <section className="grid gap-5 lg:grid-cols-[1.1fr_0.9fr]">
      <div className="rounded-2xl border border-slate-200 bg-white p-5">
        <h3 className="font-bold text-slate-900">Complete Consultation</h3>
        <p className="mt-1 text-sm text-slate-500">Complete an appointment and create the medical record, prescription and optional lab order in one transaction.</p>
        <div className="mt-5 grid gap-3">
          <select className="input" value={clinical.appointmentId} onChange={e=>setClinical({...clinical,appointmentId:e.target.value})}><option value="">Select appointment</option>{appointments.filter(a=>!['COMPLETED','CANCELLED'].includes(a.status)).map(a=><option key={a.id} value={a.id}>#{a.id} · Patient #{a.patientId} · Doctor #{a.doctorId} · {a.appointmentDate} {a.appointmentTime}</option>)}</select>
          <input className="input" placeholder="Diagnosis *" value={clinical.diagnosis} onChange={e=>setClinical({...clinical,diagnosis:e.target.value})}/>
          <input className="input" placeholder="Symptoms" value={clinical.symptoms} onChange={e=>setClinical({...clinical,symptoms:e.target.value})}/>
          <input className="input" placeholder="Vitals (e.g. BP 120/80, SpO2 98%)" value={clinical.vitals} onChange={e=>setClinical({...clinical,vitals:e.target.value})}/>
          <textarea className="input min-h-24" placeholder="Clinical notes" value={clinical.clinicalNotes} onChange={e=>setClinical({...clinical,clinicalNotes:e.target.value})}/>
          <textarea className="input min-h-20" placeholder='Medicines JSON (optional), e.g. [{"medicineId":1,"quantity":10,"dose":"500mg","frequency":"1-0-1","days":5}]' value={clinical.medicinesJson} onChange={e=>setClinical({...clinical,medicinesJson:e.target.value})}/>
          <input className="input" placeholder="Prescription instructions" value={clinical.instructions} onChange={e=>setClinical({...clinical,instructions:e.target.value})}/>
          <input className="input" type="date" value={clinical.followUpDate} onChange={e=>setClinical({...clinical,followUpDate:e.target.value})}/>
          <div className="grid gap-3 md:grid-cols-2"><input className="input" placeholder="Lab test (optional)" value={clinical.labTestName} onChange={e=>setClinical({...clinical,labTestName:e.target.value})}/><select className="input" value={clinical.labPriority} onChange={e=>setClinical({...clinical,labPriority:e.target.value})}><option>NORMAL</option><option>URGENT</option><option>STAT</option></select></div>
          <input className="input" placeholder="Lab clinical note" value={clinical.labClinicalNote} onChange={e=>setClinical({...clinical,labClinicalNote:e.target.value})}/>
          <button className="btn-primary" disabled={savingClinical || !clinical.appointmentId || !clinical.diagnosis} onClick={async()=>{try{setSavingClinical(true);setError("");setClinicalResult(await api(`/clinical/appointments/${clinical.appointmentId}/complete`,{method:"POST",body:JSON.stringify({...clinical,appointmentId:Number(clinical.appointmentId),followUpDate:clinical.followUpDate||null})}));await load();}catch(e){setError(e.message)}finally{setSavingClinical(false)}}}>{savingClinical?"Saving...":"Complete Consultation"}</button>
        </div>
      </div>
      <div className="rounded-2xl border border-slate-200 bg-white p-5"><h3 className="font-bold">Workflow Result</h3>{clinicalResult?<div className="mt-4 space-y-3 text-sm"><div className="rounded-xl bg-emerald-50 p-4 text-emerald-800">Appointment #{clinicalResult.appointment?.id} marked {clinicalResult.appointment?.status}.</div><div className="rounded-xl bg-slate-50 p-4"><b>Medical record</b><p className="mt-1">Diagnosis: {clinicalResult.medicalRecord?.diagnosis}</p></div>{clinicalResult.prescription&&<div className="rounded-xl bg-slate-50 p-4"><b>Prescription</b><p className="mt-1">Created prescription #{clinicalResult.prescription.id}</p></div>}{clinicalResult.labOrder&&<div className="rounded-xl bg-slate-50 p-4"><b>Lab order</b><p className="mt-1">{clinicalResult.labOrder.testName} · {clinicalResult.labOrder.priority}</p></div>}</div>:<p className="mt-4 text-sm text-slate-500">No consultation completed in this session.</p>}</div>
    </section>}
    {active === "laboratory" && <section className="space-y-5">
      <div className="grid gap-4 sm:grid-cols-3"><Card title="Lab Orders" value={labOrders.length}/><Card title="Awaiting Sample" value={labOrders.filter(o=>o.status==="ORDERED").length}/><Card title="Processing" value={labOrders.filter(o=>o.status==="PROCESSING"||o.status==="SAMPLE_COLLECTED").length}/></div>
      <section className="rounded-2xl border border-slate-200 bg-white p-5"><h3 className="font-bold">Create Lab Order</h3><div className="mt-4 grid gap-3 md:grid-cols-2"><select className="input" value={labForm.patientId} onChange={e=>setLabForm({...labForm,patientId:e.target.value})}><option value="">Select patient</option>{patients.map(p=><option key={p.id} value={p.id}>#{p.id} · {p.name}</option>)}</select><select className="input" value={labForm.testCode} onChange={e=>setLabForm({...labForm,testCode:e.target.value})}><option value="">Select test</option>{labTests.map(t=><option key={t.id} value={t.testCode}>{t.testName} · ₹{t.price}</option>)}</select><select className="input" value={labForm.priority} onChange={e=>setLabForm({...labForm,priority:e.target.value})}><option>NORMAL</option><option>URGENT</option><option>STAT</option></select><input className="input" placeholder="Clinical note" value={labForm.clinicalNote} onChange={e=>setLabForm({...labForm,clinicalNote:e.target.value})}/></div><button className="btn-primary mt-3" disabled={!labForm.patientId||!labForm.testCode} onClick={async()=>{try{setError("");const r=await api("/lab/orders",{method:"POST",body:JSON.stringify({patientId:Number(labForm.patientId),testCode:labForm.testCode,priority:labForm.priority,clinicalNote:labForm.clinicalNote})});setLabResult(r);setLabForm({patientId:"",testCode:"",priority:"NORMAL",clinicalNote:""});await load();}catch(e){setError(e.message)}}}>Create Order</button></section>
      <section className="rounded-2xl border border-slate-200 bg-white p-5"><h3 className="font-bold">Laboratory Queue</h3><div className="mt-4 space-y-3">{labOrders.slice(0,30).map(o=><div key={o.id} className="rounded-xl bg-slate-50 p-4"><div className="flex flex-wrap justify-between gap-2"><div><b>#{o.id} · {o.testName}</b><p className="text-xs text-slate-500">Patient #{o.patientId} · {o.priority} · ₹{o.testPrice}</p><p className="text-xs text-slate-400">Status: {o.status} · Sample: {o.sampleStatus}</p></div><div className="flex flex-wrap gap-2">{o.status==="ORDERED"&&<button type="button" className="btn-secondary text-xs" onClick={()=>setLabAction({orderId:o.id,mode:"collect",value:`SMP-${o.id}`})}>Collect Sample</button>}{o.status==="SAMPLE_COLLECTED"&&<button type="button" className="btn-secondary text-xs" onClick={async()=>{try{await api(`/lab/orders/${o.id}/process?processedBy=Lab%20Staff`,{method:"POST"});await load();}catch(e){setError(e.message)}}}>Start Processing</button>}{["PROCESSING","SAMPLE_COLLECTED"].includes(o.status)&&<button type="button" className="btn-primary text-xs" onClick={()=>setLabAction({orderId:o.id,mode:"report",value:""})}>Finalize Result</button>}</div></div>{labAction.orderId===o.id&&<div className="mt-3 flex flex-col gap-2 rounded-xl border border-slate-200 bg-white p-3 sm:flex-row"><input className="input" placeholder={labAction.mode==="collect"?"Sample ID":"Result summary"} value={labAction.value} onChange={e=>setLabAction({...labAction,value:e.target.value})}/><div className="flex gap-2"><button type="button" className="btn-primary text-xs" disabled={!labAction.value.trim()} onClick={async()=>{try{if(labAction.mode==="collect"){await api(`/lab/orders/${o.id}/collect`,{method:"POST",body:JSON.stringify({sampleId:labAction.value.trim(),specimenType:o.specimenType,collectedBy:"Lab Staff"})});}else{await api(`/lab/orders/${o.id}/report`,{method:"POST",body:JSON.stringify({resultSummary:labAction.value.trim(),reportText:labAction.value.trim()})});}setLabAction({orderId:null,mode:"",value:""});await load();}catch(e){setError(e.message)}}}>Submit</button><button type="button" className="btn-secondary text-xs" onClick={()=>setLabAction({orderId:null,mode:"",value:""})}>Cancel</button></div></div>}</div>)}{!labOrders.length&&<p className="text-sm text-slate-500">No lab orders.</p>}</div></section>
    </section>}
    {active === "pharmacy" && <section className="space-y-5">
      <div className="grid gap-4 sm:grid-cols-3"><Card title="Medicines" value={medicines.length}/><Card title="Low Stock" value={medicines.filter(m=>(m.stock??0)<=(m.reorderLevel??10)).length}/><Card title="Expiring (30d)" value={medicines.filter(m=>m.expiryDate && (new Date(m.expiryDate)-new Date())/(1000*60*60*24)<=30).length}/></div>
      <div className="grid gap-5 lg:grid-cols-[0.9fr_1.1fr]">
        <div className="rounded-2xl border border-slate-200 bg-white p-5">
          <h3 className="font-bold">Add Medicine</h3>
          <div className="mt-4 grid gap-3">
            <input className="input" placeholder="Medicine name *" value={medicineForm.name} onChange={e=>setMedicineForm({...medicineForm,name:e.target.value})}/>
            <div className="grid grid-cols-2 gap-3"><input className="input" placeholder="Strength (e.g. 500mg)" value={medicineForm.strength} onChange={e=>setMedicineForm({...medicineForm,strength:e.target.value})}/><input className="input" placeholder="Unit (TABLET/VIAL)" value={medicineForm.unit} onChange={e=>setMedicineForm({...medicineForm,unit:e.target.value})}/></div>
            <div className="grid grid-cols-3 gap-3"><input className="input" type="number" min="0" placeholder="Stock" value={medicineForm.stock} onChange={e=>setMedicineForm({...medicineForm,stock:e.target.value})}/><input className="input" type="number" min="0" placeholder="Reorder" value={medicineForm.reorderLevel} onChange={e=>setMedicineForm({...medicineForm,reorderLevel:e.target.value})}/><input className="input" type="number" min="0" step="0.01" placeholder="Price ₹" value={medicineForm.unitPrice} onChange={e=>setMedicineForm({...medicineForm,unitPrice:e.target.value})}/></div>
            <input className="input" placeholder="Supplier" value={medicineForm.supplier} onChange={e=>setMedicineForm({...medicineForm,supplier:e.target.value})}/>
            <button type="button" className="btn-primary" disabled={!medicineForm.name.trim()} onClick={async()=>{try{await api("/pharmacy/medicines",{method:"POST",body:JSON.stringify({...medicineForm,stock:Number(medicineForm.stock||0),reorderLevel:Number(medicineForm.reorderLevel||10),unitPrice:Number(medicineForm.unitPrice||0)})});setMedicineForm({name:"",strength:"",unit:"TABLET",stock:"50",reorderLevel:"10",unitPrice:"25",supplier:""});await load();}catch(e){setError(e.message)}}}>Add Medicine</button>
          </div>
        </div>
        <div className="rounded-2xl border border-slate-200 bg-white p-5">
          <div className="flex items-center justify-between"><h3 className="font-bold">Pharmacy Catalog</h3><button type="button" className="btn-secondary text-xs" onClick={load}>Refresh</button></div>
          <div className="mt-4 space-y-2.5">{medicines.map(m=><div key={m.id} className="flex flex-wrap items-center justify-between gap-3 rounded-xl bg-slate-50 p-3.5 text-sm"><div><b>{m.name}</b> {m.strength?<span className="text-slate-500">({m.strength})</span>:null}<p className="text-xs text-slate-500">{m.unit||"UNIT"} · ₹{m.unitPrice??0} · Reorder ≤ {m.reorderLevel??10}</p></div><div className="flex items-center gap-2"><span className={`rounded-full px-2.5 py-0.5 text-xs font-bold ${(m.stock??0)<=(m.reorderLevel??10)?"bg-rose-100 text-rose-700":"bg-emerald-100 text-emerald-700"}`}>Stock: {m.stock??0}</span><button type="button" className="btn-secondary px-2.5 py-1 text-xs" onClick={async()=>{try{await api(`/pharmacy/medicines/${m.id}/stock`,{method:"PATCH",body:JSON.stringify({stock:Math.max(0,(m.stock??0)-5)})});await load();}catch(e){setError(e.message)}}}>-5</button><button type="button" className="btn-primary px-2.5 py-1 text-xs" onClick={async()=>{try{await api(`/pharmacy/medicines/${m.id}/stock`,{method:"PATCH",body:JSON.stringify({stock:(m.stock??0)+10})});await load();}catch(e){setError(e.message)}}}>+10</button></div></div>)}{!medicines.length&&<p className="py-6 text-center text-sm text-slate-500">No medicines added yet.</p>}</div>
        </div>
      </div>
      <div className="rounded-2xl border border-slate-200 bg-white p-5">
        <h3 className="font-bold">Recent Prescriptions ({prescriptions.length})</h3>
        <div className="mt-3 grid gap-2 sm:grid-cols-2 lg:grid-cols-3">
          {prescriptions.slice(0, 12).map(rx=><div key={rx.id} className="rounded-xl bg-slate-50 p-3 text-sm"><b>Prescription #{rx.id} · Patient #{rx.patientId}</b><p className="text-xs text-slate-500">{rx.instructions || "Standard instructions"}</p><p className="mt-1 text-xs text-slate-400">Status: {rx.dispenseStatus || rx.status || "ISSUED"}</p></div>)}
          {!prescriptions.length&&<p className="text-sm text-slate-500">No prescriptions recorded yet.</p>}
        </div>
      </div>
    </section>}
    {active === "billing" && <section className="space-y-5">
      <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4"><Card title="Invoices" value={bills.length}/><Card title="Pending" value={bills.filter(b=>b.paymentStatus==="PENDING").length}/><Card title="Partially Paid" value={bills.filter(b=>b.paymentStatus==="PARTIALLY_PAID").length}/><Card title="Paid" value={bills.filter(b=>b.paymentStatus==="PAID").length}/></div>
      <div className="grid gap-5 lg:grid-cols-[1.1fr_0.9fr]">
        <section className="rounded-2xl border border-slate-200 bg-white p-5"><h3 className="font-bold">Invoice Register</h3><div className="mt-4 space-y-3">{bills.slice(0,30).map(b=><button key={b.id} onClick={async()=>{try{setSelectedBill(await api(`/billing/${b.id}`));}catch(e){setError(e.message)}}} className="w-full rounded-xl bg-slate-50 p-4 text-left hover:bg-slate-100"><div className="flex justify-between gap-3"><b>{b.invoiceNumber || `Invoice #${b.id}`}</b><span className="text-xs font-semibold">{b.paymentStatus}</span></div><p className="mt-1 text-sm text-slate-500">Patient #{b.patientId} · {b.createdAt ? new Date(b.createdAt).toLocaleDateString() : "—"}</p><p className="mt-1 font-semibold">₹{b.total ?? 0} · Due ₹{b.balanceDue ?? 0}</p></button>)}{!bills.length&&<p className="text-sm text-slate-500">No invoices yet.</p>}</div></section>
        <section className="rounded-2xl border border-slate-200 bg-white p-5">{selectedBill ? <><div className="flex justify-between gap-3"><div><h3 className="font-bold">{selectedBill.bill.invoiceNumber || `Invoice #${selectedBill.bill.id}`}</h3><p className="text-sm text-slate-500">Patient #{selectedBill.bill.patientId}</p></div><button className="btn-secondary" onClick={()=>setSelectedBill(null)}>Close</button></div><div className="mt-4 grid grid-cols-2 gap-3"><Card title="Subtotal" value={`₹${selectedBill.bill.subtotal ?? 0}`}/><Card title="Tax" value={`₹${selectedBill.bill.taxAmount ?? 0}`}/><Card title="Paid" value={`₹${selectedBill.bill.paidAmount ?? 0}`}/><Card title="Balance" value={`₹${selectedBill.bill.balanceDue ?? 0}`}/></div><div className="mt-4"><b>Line Items</b><div className="mt-2 space-y-2">{(selectedBill.items||[]).map(i=><div key={i.id} className="flex justify-between rounded-lg bg-slate-50 p-3 text-sm"><span>{i.description}</span><b>₹{i.amount}</b></div>)}</div></div><div className="mt-4"><b>Payments</b><div className="mt-2 space-y-2">{(selectedBill.payments||[]).map(p=><div key={p.id} className="flex justify-between rounded-lg bg-slate-50 p-3 text-sm"><span>{p.paymentMethod || "Payment"}</span><b>₹{p.amount}</b></div>)}{!(selectedBill.payments||[]).length&&<p className="text-sm text-slate-500">No payments recorded.</p>}</div></div><div className="mt-5 grid gap-2"><input className="input" type="number" min="0.01" step="0.01" placeholder="Payment amount" value={billPayment.amount} onChange={e=>setBillPayment({...billPayment,amount:e.target.value})}/><select className="input" value={billPayment.paymentMethod} onChange={e=>setBillPayment({...billPayment,paymentMethod:e.target.value})}><option>CASH</option><option>UPI</option><option>CARD</option><option>BANK_TRANSFER</option><option>INSURANCE</option></select><button type="button" className="btn-primary" disabled={!Number(billPayment.amount)} onClick={async()=>{const amount=Number(billPayment.amount);const paymentMethod=billPayment.paymentMethod;if(!amount)return;try{await api(`/billing/${selectedBill.bill.id}/payments`,{method:"POST",body:JSON.stringify({amount,paymentMethod})});setBillPayment({...billPayment,amount:""});setSelectedBill(await api(`/billing/${selectedBill.bill.id}`));await load();}catch(e){setError(e.message)}}}>Record Payment</button></div></> : <div><h3 className="font-bold">Invoice Details</h3><p className="mt-2 text-sm text-slate-500">Select an invoice to view line items, payments, discounts, taxes and outstanding balance.</p></div>}</section>
      </div>
    </section>}
    {active === "notifications" && <section className="space-y-5">
      <div className="grid gap-4 sm:grid-cols-3"><Card title="Total Notifications" value={notifications.length}/><Card title="Unread" value={notifications.filter(n=>!n.readAt).length}/><Card title="High Priority" value={notifications.filter(n=>n.priority === "HIGH" && !n.readAt).length}/></div>
      <section className="rounded-2xl border border-slate-200 bg-white p-5"><div className="flex items-center justify-between"><div><h3 className="font-bold">Hospital Event Center</h3><p className="mt-1 text-sm text-slate-500">Role-targeted operational notifications.</p></div><button className="btn-secondary" onClick={load}>Refresh</button></div><div className="mt-4 space-y-3">{notifications.slice(0,50).map(n=><div key={n.id} className={`rounded-xl p-4 ${n.priority === "HIGH" ? "bg-rose-50" : "bg-slate-50"}`}><div className="flex flex-wrap items-start justify-between gap-3"><div><div className="flex items-center gap-2"><b>{n.title}</b>{n.priority === "HIGH" && <span className="rounded-full bg-rose-100 px-2 py-1 text-[10px] font-bold text-rose-700">HIGH</span>}</div><p className="mt-1 text-sm text-slate-600">{n.message}</p><p className="mt-2 text-xs text-slate-400">{n.type} · {n.createdAt ? new Date(n.createdAt).toLocaleString() : "—"}</p></div>{!n.readAt && <button className="btn-secondary px-3 py-1 text-xs" onClick={async()=>{try{await api(`/notifications/${n.id}/read`,{method:"PATCH"});setNotifications(notifications.map(x=>x.id===n.id?{...x,readAt:new Date().toISOString()}:x));}catch(e){setError(e.message)}}}>Mark read</button>}</div></div>)}{!notifications.length&&<p className="text-sm text-slate-500">No notifications.</p>}</div></section>
    </section>}
    {active === "staff" && isAdmin && <section className="space-y-5">
      <div className="grid gap-5 lg:grid-cols-[0.9fr_1.1fr]">
        <div className="rounded-2xl border border-slate-200 bg-white p-5"><h3 className="font-bold">Add Hospital Staff</h3><p className="mt-1 text-sm text-slate-500">Create a role-scoped account for an operational team member.</p><div className="mt-4 grid gap-3"><input className="input" placeholder="Full name" value={staffForm.name} onChange={e=>setStaffForm({...staffForm,name:e.target.value})}/><input className="input" type="email" placeholder="Email" value={staffForm.email} onChange={e=>setStaffForm({...staffForm,email:e.target.value})}/><input className="input" type="password" placeholder="Temporary password" value={staffForm.password} onChange={e=>setStaffForm({...staffForm,password:e.target.value})}/><select className="input" value={staffForm.role} onChange={e=>setStaffForm({...staffForm,role:e.target.value})}>{["DOCTOR","NURSE","RECEPTIONIST","LAB_TECHNICIAN","PHARMACIST","BILLING_STAFF","EMERGENCY_COORDINATOR","BLOOD_BANK_STAFF"].map(r=><option key={r}>{r}</option>)}</select><input className="input" placeholder="Department" value={staffForm.department} onChange={e=>setStaffForm({...staffForm,department:e.target.value})}/><input className="input" placeholder="Phone" value={staffForm.phone} onChange={e=>setStaffForm({...staffForm,phone:e.target.value})}/><button className="btn-primary" disabled={!staffForm.name||!staffForm.email||!staffForm.password} onClick={async()=>{try{await api("/staff",{method:"POST",body:JSON.stringify(staffForm)});setStaffForm({...staffForm,name:"",email:"",phone:"",department:""});await load();}catch(e){setError(e.message)}}}>Create Staff Account</button></div></div>
        <div className="rounded-2xl border border-slate-200 bg-white p-5"><h3 className="font-bold">Staff Directory</h3><div className="mt-4 space-y-3">{staff.map(s=><div key={s.id} className="flex flex-col justify-between gap-3 rounded-xl bg-slate-50 p-4 md:flex-row md:items-center"><div><b>{s.name}</b><p className="text-sm text-slate-500">{s.email} · {s.department || "—"}</p></div><div className="flex items-center gap-2"><span className="rounded-full bg-slate-200 px-3 py-1 text-xs font-semibold">{s.role}</span><span className={`text-xs font-semibold ${s.active ? "text-emerald-700" : "text-rose-700"}`}>{s.active ? "ACTIVE" : "INACTIVE"}</span><button className="btn-secondary px-3 py-1 text-xs" onClick={async()=>{try{const r=await api(`/staff/${s.id}`,{method:"PATCH",body:JSON.stringify({active:!s.active})});setStaff(staff.map(x=>x.id===s.id?r:x));}catch(e){setError(e.message)}}}>{s.active ? "Deactivate" : "Activate"}</button></div></div>)}{!staff.length&&<p className="text-sm text-slate-500">No staff accounts yet.</p>}</div></div>
      </div>
      <div className="rounded-2xl border border-slate-200 bg-white p-5">
        <h3 className="font-bold">Hospital Audit Logs ({auditLogs.length})</h3>
        <div className="mt-3 max-h-64 space-y-2 overflow-y-auto">{auditLogs.slice(0,25).map(l=><div key={l.id} className="flex flex-wrap justify-between gap-2 rounded-xl bg-slate-50 px-3 py-2 text-xs"><span><b>{l.action}</b> · {l.details || l.entityType}</span><span className="text-slate-400">{l.createdAt ? new Date(l.createdAt).toLocaleString() : "—"}</span></div>)}{!auditLogs.length&&<p className="text-xs text-slate-500">No audit entries yet.</p>}</div>
      </div>
    </section>}
    {active === "doctors" && <section className="space-y-5">
      <div className="rounded-2xl border border-slate-200 bg-white p-5">
        <h3 className="font-bold">Doctors & Availability ({doctors.length})</h3>
        <div className="mt-3 grid gap-2 sm:grid-cols-5 rounded-xl border border-slate-200 bg-slate-50/70 p-3">
          <input className="input text-sm sm:col-span-2" placeholder="Add doctor: Full name *" value={doctorForm.name} onChange={e=>setDoctorForm({...doctorForm,name:e.target.value})}/>
          <input className="input text-sm" placeholder="Department" value={doctorForm.department} onChange={e=>setDoctorForm({...doctorForm,department:e.target.value})}/>
          <input className="input text-sm" type="number" min="0" placeholder="Fee ₹" value={doctorForm.consultationFee} onChange={e=>setDoctorForm({...doctorForm,consultationFee:e.target.value})}/>
          <button type="button" className="btn-primary text-xs" disabled={!doctorForm.name.trim()} onClick={async()=>{try{setError("");await api("/doctors",{method:"POST",body:JSON.stringify({name:doctorForm.name.trim(),department:doctorForm.department.trim()||"General Medicine",specialization:[doctorForm.department.trim()||"General Medicine"],consultationFee:Number(doctorForm.consultationFee||500),status:"ACTIVE"})});setDoctorForm({name:"",department:"General Medicine",qualification:"",consultationFee:"500"});await load();}catch(e){setError(e.message)}}}>+ Add Doctor</button>
        </div>
        <div className="mt-4 grid gap-3 sm:grid-cols-2 lg:grid-cols-3">{doctors.map(d=><div key={d.id} className="rounded-xl border border-slate-200 p-4"><b>{d.name}</b><p className="mt-1 text-sm text-slate-500">{d.department || "General"} · ₹{d.consultationFee??0}</p><p className="mt-2 text-xs text-slate-400">{(d.specialization || []).join(", ")}</p></div>)}</div>
      </div>
      <div className="rounded-2xl border border-slate-200 bg-white p-5"><h3 className="font-bold">Doctor schedules</h3><div className="mt-4 grid gap-2 md:grid-cols-2 lg:grid-cols-3">{schedules.map(s=><div key={s.id} className="flex items-center justify-between gap-2 rounded-xl bg-slate-50 p-3 text-sm"><div><b>{doctors.find(d=>d.id===s.doctorId)?.name||`Doctor #${s.doctorId}`}</b><p className="text-slate-500">{s.dayOfWeek} · {String(s.startTime||"").slice(0,5)}–{String(s.endTime||"").slice(0,5)}</p><p className="text-xs text-slate-400">{s.slotMinutes || 30}-minute slots · {s.active===false?"PAUSED":"ACTIVE"}</p></div><button type="button" className="btn-secondary px-2.5 py-1 text-xs" onClick={async()=>{try{await api(`/appointments/schedules/${s.id}`,{method:"PATCH",body:JSON.stringify({active:s.active===false})});await load();}catch(e){setError(e.message)}}}>{s.active===false?"Activate":"Pause"}</button></div>)}</div></div>
    </section>}
    {active === "ambulances" && <section className="space-y-5">
      <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
        <Card title="Total Ambulances" value={ambulances.length}/>
        <Card title="Available" value={ambulances.filter(x=>x.status==="AVAILABLE").length}/>
        <Card title="Active Dispatches" value={ambulances.filter(x=>x.status!=="AVAILABLE").length}/>
        <Card title="Hospital Arrived" value={ambulances.filter(x=>x.status==="HOSPITAL_ARRIVED").length}/>
      </div>
      <div className="grid gap-5 lg:grid-cols-[0.9fr_1.1fr]">
        <div className="rounded-2xl border border-slate-200 bg-white p-5">
          <h3 className="font-bold">Register Ambulance</h3>
          <div className="mt-4 grid gap-3">
            <input className="input" placeholder="Registration number" value={ambulanceForm.registrationNumber} onChange={e=>setAmbulanceForm({...ambulanceForm,registrationNumber:e.target.value})}/>
            <select className="input" value={ambulanceForm.type} onChange={e=>setAmbulanceForm({...ambulanceForm,type:e.target.value})}><option>BLS</option><option>ALS</option><option>ICU</option><option>TRANSPORT</option></select>
            <input className="input" placeholder="Driver name" value={ambulanceForm.driverName} onChange={e=>setAmbulanceForm({...ambulanceForm,driverName:e.target.value})}/>
            <input className="input" placeholder="Driver phone" value={ambulanceForm.driverPhone} onChange={e=>setAmbulanceForm({...ambulanceForm,driverPhone:e.target.value})}/>
            <button className="btn-primary" disabled={!ambulanceForm.registrationNumber||!ambulanceForm.driverName} onClick={async()=>{try{await api("/ambulances",{method:"POST",body:JSON.stringify(ambulanceForm)});setAmbulanceForm({registrationNumber:"",type:"BLS",driverName:"",driverPhone:""});await load();}catch(e){setError(e.message)}}}>Register Ambulance</button>
          </div>
          <hr className="my-5"/>
          <h3 className="font-bold">Dispatch to Emergency</h3>
          <div className="mt-4 grid gap-3">
            <select className="input" value={dispatchForm.ambulanceId} onChange={e=>setDispatchForm({...dispatchForm,ambulanceId:e.target.value})}><option value="">Select available ambulance</option>{ambulances.filter(x=>x.status==="AVAILABLE").map(x=><option key={x.id} value={x.id}>#{x.id} · {x.registrationNumber} · {x.type}</option>)}</select>
            <select className="input" value={dispatchForm.emergencyId} onChange={e=>setDispatchForm({...dispatchForm,emergencyId:e.target.value})}><option value="">Select accepted emergency</option>{emergencies.filter(x=>x.status==="ACCEPTED").map(x=><option key={x.id} value={x.id}>Emergency #{x.id} · {x.priority}</option>)}</select>
            <button className="btn-primary" disabled={!dispatchForm.ambulanceId||!dispatchForm.emergencyId} onClick={async()=>{try{await api(`/ambulances/${dispatchForm.ambulanceId}/dispatch`,{method:"POST",body:JSON.stringify({emergencyId:Number(dispatchForm.emergencyId)})});setDispatchForm({ambulanceId:"",emergencyId:""});await load();}catch(e){setError(e.message)}}}>Dispatch Ambulance</button>
          </div>
        </div>
        <div className="rounded-2xl border border-slate-200 bg-white p-5"><h3 className="font-bold">Ambulance Fleet</h3><div className="mt-4 space-y-3">{ambulances.map(am=><div key={am.id} className="rounded-xl bg-slate-50 p-4"><div className="flex flex-wrap items-center justify-between gap-2"><div><b>#{am.id} · {am.registrationNumber}</b><p className="text-sm text-slate-500">{am.type||"AMBULANCE"} · Driver: {am.driverName||"—"} · {am.driverPhone||"—"}</p></div><span className="rounded-full bg-slate-200 px-3 py-1 text-xs font-bold">{am.status}</span></div><p className="mt-2 text-xs text-slate-400">Emergency: {am.emergencyId ? `#${am.emergencyId}` : "None"} · Dispatch: {am.dispatchedAt ? new Date(am.dispatchedAt).toLocaleString() : "—"}</p><div className="mt-3 flex flex-wrap gap-2">{({DISPATCHED:"EN_ROUTE",EN_ROUTE:"ARRIVED",ARRIVED:"PATIENT_PICKED_UP",PATIENT_PICKED_UP:"HOSPITAL_ARRIVED",HOSPITAL_ARRIVED:"AVAILABLE"}[am.status]) && <button className="btn-secondary px-3 py-1 text-xs" onClick={async()=>{try{await api(`/ambulances/${am.id}/status`,{method:"PATCH",body:JSON.stringify({status:{DISPATCHED:"EN_ROUTE",EN_ROUTE:"ARRIVED",ARRIVED:"PATIENT_PICKED_UP",PATIENT_PICKED_UP:"HOSPITAL_ARRIVED",HOSPITAL_ARRIVED:"AVAILABLE"}[am.status]})});await load();}catch(e){setError(e.message)}}}>Mark {{DISPATCHED:"EN_ROUTE",EN_ROUTE:"ARRIVED",ARRIVED:"PATIENT_PICKED_UP",PATIENT_PICKED_UP:"HOSPITAL_ARRIVED",HOSPITAL_ARRIVED:"AVAILABLE"}[am.status]}</button>}</div></div>)}{!ambulances.length&&<p className="text-sm text-slate-500">No ambulances registered.</p>}</div></div>
      </div>
    </section>}
    {active === "operations" && <section className="space-y-5">
      <div className="grid gap-5 md:grid-cols-4"><div className="rounded-2xl border border-slate-200 bg-white p-5"><p className="text-xs uppercase tracking-wider text-slate-400">Wards</p><p className="mt-2 text-3xl font-bold">{wards.length}</p></div><div className="rounded-2xl border border-slate-200 bg-white p-5"><p className="text-xs uppercase tracking-wider text-slate-400">Beds</p><p className="mt-2 text-3xl font-bold">{beds.length}</p></div><div className="rounded-2xl border border-slate-200 bg-white p-5"><p className="text-xs uppercase tracking-wider text-slate-400">Available Beds</p><p className="mt-2 text-3xl font-bold">{beds.filter(b => b.status === "AVAILABLE").length}</p></div><div className="rounded-2xl border border-slate-200 bg-white p-5"><p className="text-xs uppercase tracking-wider text-slate-400">Active Admissions</p><p className="mt-2 text-3xl font-bold">{admissions.filter(a => a.status === "ADMITTED").length}</p></div></div>
      <section className="grid gap-5 lg:grid-cols-[1fr_1.1fr]">
        <div className="rounded-2xl border border-slate-200 bg-white p-5">
          <h3 className="font-bold">Admit Patient</h3>
          <div className="mt-3 mb-5 grid gap-2.5 sm:grid-cols-2 rounded-xl border border-slate-200 bg-slate-50/70 p-3">
            <select className="input text-sm" value={admitForm.patientId} onChange={e=>setAdmitForm({...admitForm,patientId:e.target.value})}><option value="">Select patient *</option>{patients.map(p=><option key={p.id} value={p.id}>#{p.id} · {p.name}</option>)}</select>
            <select className="input text-sm" value={admitForm.bedId} onChange={e=>setAdmitForm({...admitForm,bedId:e.target.value})}><option value="">Select available bed *</option>{beds.filter(b=>b.status==="AVAILABLE").map(b=><option key={b.id} value={b.id}>{b.bedNumber} · {wards.find(w=>w.id===b.wardId)?.name||`Ward #${b.wardId}`}</option>)}</select>
            <select className="input text-sm" value={admitForm.admissionType} onChange={e=>setAdmitForm({...admitForm,admissionType:e.target.value})}><option>GENERAL</option><option>ICU</option><option>EMERGENCY</option></select>
            <button type="button" className="btn-primary text-xs" disabled={!admitForm.patientId||!admitForm.bedId} onClick={async()=>{try{setError("");await api("/wards/admissions",{method:"POST",body:JSON.stringify({patientId:Number(admitForm.patientId),bedId:Number(admitForm.bedId),admissionType:admitForm.admissionType})});setAdmitForm({patientId:"",bedId:"",admissionType:"GENERAL"});await load();}catch(e){setError(e.message)}}}>Admit to Bed</button>
          </div>
          <h3 className="font-bold">Inpatient Management</h3><p className="mt-1 text-sm text-slate-500">Track active admissions, add progress notes, and discharge patients with automatic room billing.</p><div className="mt-4 grid gap-3"><select className="input" value={inpatient.admissionId} onChange={async e=>{const admissionId=e.target.value;setInpatient({...inpatient,admissionId});setDischargeReadiness(null);if(admissionId){try{setDischargeReadiness(await api(`/inpatient/admissions/${admissionId}/discharge-readiness`));}catch(err){setError(err.message)}}}}><option value="">Select active admission</option>{admissions.filter(a=>a.status === "ADMITTED").map(a=><option key={a.id} value={a.id}>Admission #{a.id} · Patient #{a.patientId} · Bed #{a.bedId}</option>)}</select>{dischargeReadiness&&<div className={`rounded-xl p-3 text-sm ${dischargeReadiness.ready?"bg-emerald-50 text-emerald-800":"bg-amber-50 text-amber-800"}`}><b>{dischargeReadiness.ready?"Ready for discharge":"Discharge blocked"}</b>{dischargeReadiness.blockers?.length>0&&<ul className="mt-1 list-disc pl-5">{dischargeReadiness.blockers.map(x=><li key={x}>{x}</li>)}</ul>}<div className="mt-1">Outstanding balance: ₹{dischargeReadiness.outstandingBalance||0}</div></div>}<textarea className="input min-h-20" placeholder="Progress note" value={inpatient.note} onChange={e=>setInpatient({...inpatient,note:e.target.value})}/><button className="btn-primary" disabled={savingInpatient||!inpatient.admissionId||!inpatient.note.trim()} onClick={async()=>{try{setSavingInpatient(true);setError("");await api(`/inpatient/admissions/${inpatient.admissionId}/notes`,{method:"POST",body:JSON.stringify({note:inpatient.note,noteType:inpatient.noteType})});setInpatient({...inpatient,note:""});await load();}catch(e){setError(e.message)}finally{setSavingInpatient(false)}}}>Add Progress Note</button><hr className="my-2"/><input className="input" placeholder="Diagnosis at discharge" value={inpatient.diagnosis} onChange={e=>setInpatient({...inpatient,diagnosis:e.target.value})}/><textarea className="input min-h-20" placeholder="Discharge summary *" value={inpatient.dischargeSummary} onChange={e=>setInpatient({...inpatient,dischargeSummary:e.target.value})}/><textarea className="input min-h-20" placeholder="Treatment summary" value={inpatient.treatmentSummary} onChange={e=>setInpatient({...inpatient,treatmentSummary:e.target.value})}/><select className="input" value={inpatient.conditionAtDischarge} onChange={e=>setInpatient({...inpatient,conditionAtDischarge:e.target.value})}><option>STABLE</option><option>IMPROVED</option><option>CRITICAL</option><option>REFERRED</option></select><textarea className="input min-h-16" placeholder="Follow-up instructions" value={inpatient.followUpInstructions} onChange={e=>setInpatient({...inpatient,followUpInstructions:e.target.value})}/><button className="btn-primary" disabled={savingInpatient||!inpatient.admissionId||!inpatient.dischargeSummary.trim()||dischargeReadiness?.ready===false} onClick={async()=>{try{setSavingInpatient(true);setError("");const r=await api(`/inpatient/admissions/${inpatient.admissionId}/discharge`,{method:"POST",body:JSON.stringify({dischargeSummary:inpatient.dischargeSummary,diagnosis:inpatient.diagnosis,treatmentSummary:inpatient.treatmentSummary,conditionAtDischarge:inpatient.conditionAtDischarge,followUpInstructions:inpatient.followUpInstructions})});setInpatientResult(r);setDischargeReadiness(null);await load();}catch(e){setError(e.message)}finally{setSavingInpatient(false)}}}>Discharge Patient</button></div></div>
        <div className="rounded-2xl border border-slate-200 bg-white p-5"><h3 className="font-bold">Admission Register</h3><div className="mt-4 grid gap-3">{admissions.slice(0,30).map(a=><div key={a.id} className="rounded-xl bg-slate-50 p-4"><div className="flex justify-between gap-3"><b>Admission #{a.id}</b><span className="text-xs font-semibold">{a.status}</span></div><p className="mt-1 text-sm text-slate-600">Patient #{a.patientId} · Bed #{a.bedId} · {a.admissionType || "GENERAL"}</p><p className="text-xs text-slate-400">Admitted {a.admittedAt ? new Date(a.admittedAt).toLocaleString() : "—"}</p></div>)}</div>{inpatientResult&&<div className="mt-4 rounded-xl bg-emerald-50 p-4 text-sm text-emerald-800"><b>Discharge completed.</b><p>{inpatientResult.inpatientDays} inpatient day(s) · Room charge ₹{inpatientResult.roomCharge}</p><p>Bill #{inpatientResult.bill?.id} · Total ₹{inpatientResult.bill?.total} · {inpatientResult.bill?.paymentStatus}</p><p>Discharge document {inpatientResult.dischargeDocument?.documentNumber} · Financial status {inpatientResult.dischargeDocument?.financialStatus} · Outstanding ₹{inpatientResult.dischargeDocument?.outstandingBalance||0}</p></div>}</div>
      </section><section className="grid gap-5 md:grid-cols-2"><a href="/hospital/operations" className="rounded-2xl border border-slate-200 bg-white p-5 hover:border-slate-400"><b>Resources & Blood</b><p className="mt-1 text-sm text-slate-500">Manage beds, oxygen, ventilators and blood stock.</p></a><div className="rounded-2xl border border-slate-200 bg-white p-5"><b>Expanded HMS APIs</b><p className="mt-1 text-sm text-slate-500">Appointments, clinical workflows, inpatient care, laboratory, pharmacy, billing and hospital resources are available through the Spring Boot backend.</p></div></section></section>}
  </div></div>;
}

