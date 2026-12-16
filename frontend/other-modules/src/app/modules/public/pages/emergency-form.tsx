import { useCallback, useEffect, useState } from "react";
import { Link, useNavigate } from "react-router";
import {
  Heart,
  ArrowLeft,
  MapPin,
  CheckCircle2,
  User,
  FileText,
  Activity,
  AlertTriangle,
  Sparkles,
} from "lucide-react";
import { motion, AnimatePresence } from "motion/react";

const API_BASE_URL =
  import.meta.env.VITE_API_BASE_URL || "http://localhost:3000";

type LatLng = { lat: number; lng: number };

type TriageHospital = {
  id?: number;
  name: string;
  phone?: string;
  address?: string;
  distanceKm?: number;
  availableAmbulances?: number;
  icuBeds?: number;
};

type TriageResult = {
  severity: "low" | "moderate" | "critical" | string;
  specialization: string;
  summary?: string;
  routingReason?: string;
  estimatedUrgencyScore?: number;
  patientContextUsed?: boolean;
  redFlags?: string[];
  firstAidSteps?: string[];
  stabilizationHospital?: TriageHospital | null;
  transferHospital?: TriageHospital | null;
  recommendedHospital?: TriageHospital | null;
};

type TrackingSeed = {
  emergencyType: string;
  description: string;
  patientAge: number;
  userLat: number;
  userLng: number;
  createdAt: string;
  triage?: TriageResult | null;
  createRequestPending?: boolean;
  submitPayload?: Record<string, unknown>;
};

const TRACKING_SEED_STORAGE_PREFIX = "emergency-tracking-seed:";

const EMERGENCY_TYPES = [
  { id: "chest-pain", label: "Chest pain", icon: "💔" },
  { id: "bleeding", label: "Severe bleeding", icon: "🩸" },
  { id: "breathing", label: "Difficulty breathing", icon: "💨" },
  { id: "stroke", label: "Stroke symptoms", icon: "🧠" },
  { id: "accident", label: "Accident / trauma", icon: "🚗" },
  { id: "unconscious", label: "Unconsciousness", icon: "😵" },
  { id: "fever", label: "High fever", icon: "🌡️" },
  { id: "allergic", label: "Severe allergic reaction", icon: "⚠️" },
];

const BLOOD_GROUPS = ["", "O+", "O-", "A+", "A-", "B+", "B-", "AB+", "AB-"];

const SEVERITY_BADGE: Record<string, string> = {
  critical: "bg-red-100 text-red-800 border-red-200",
  moderate: "bg-amber-100 text-amber-800 border-amber-200",
  low: "bg-emerald-100 text-emerald-800 border-emerald-200",
};

function hasValidCoords(coords: LatLng | null | undefined) {
  return Boolean(
    coords && Number.isFinite(coords.lat) && Number.isFinite(coords.lng),
  );
}

function parseCoordsFromInput(raw: string) {
  const parts = raw
    .split(",")
    .map((part) => Number(part.trim()))
    .filter((value) => Number.isFinite(value));

  if (parts.length !== 2) return null;
  return { lat: parts[0], lng: parts[1] };
}

export function EmergencyForm() {
  const navigate = useNavigate();
  const [selectedType, setSelectedType] = useState("chest-pain");
  const [userCoords, setUserCoords] = useState<LatLng | null>({
    lat: 22.7196,
    lng: 75.8577,
  });
  const [locationLoading, setLocationLoading] = useState(false);
  const [locationError, setLocationError] = useState("");
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [submitError, setSubmitError] = useState("");
  const [loadingMessage, setLoadingMessage] = useState("");
  const [showVitals, setShowVitals] = useState(false);

  const [triageLoading, setTriageLoading] = useState(false);
  const [triageError, setTriageError] = useState("");
  const [triageResult, setTriageResult] = useState<TriageResult | null>(null);

  const [formData, setFormData] = useState({
    patientName: "",
    patientAge: "58",
    patientGender: "",
    bloodGroup: "",
    allergies: "",
    medicalHistory: "",
    consciousness: "alert",
    breathingStatus: "labored",
    spo2: "",
    heartRate: "",
    systolicBp: "",
    description:
      "Patient has severe chest pain and shortness of breath for 10 minutes.",
    location: "22.7196, 75.8577",
  });

  // Auto-fill from signed-in patient profile when available
  useEffect(() => {
    const token = localStorage.getItem("token");
    if (!token) return;
    fetch(`${API_BASE_URL}/patient-portal/profile`, {
      headers: { Authorization: `Bearer ${token}` },
    })
      .then((res) => (res.ok ? res.json() : null))
      .then((profile) => {
        const p = profile?.patient;
        if (!p) return;
        setFormData((prev) => ({
          ...prev,
          patientName: prev.patientName || p.name || "",
          patientAge:
            p.age != null ? String(p.age) : prev.patientAge,
          patientGender: prev.patientGender || p.gender || "",
          bloodGroup: prev.bloodGroup || p.bloodGroup || "",
          allergies: prev.allergies || p.allergies || "",
          medicalHistory:
            prev.medicalHistory || p.medicalHistory || p.condition || "",
        }));
      })
      .catch(() => undefined);
  }, []);

  const captureCurrentLocation = useCallback((): Promise<LatLng> => {
    return new Promise((resolve, reject) => {
      if (!("geolocation" in navigator)) {
        setLocationError("GPS not supported on this device.");
        reject(new Error("GPS not supported"));
        return;
      }
      setLocationLoading(true);
      setLocationError("");
      navigator.geolocation.getCurrentPosition(
        (pos) => {
          const lat = Number(pos.coords.latitude.toFixed(6));
          const lng = Number(pos.coords.longitude.toFixed(6));
          setUserCoords({ lat, lng });
          setFormData((p) => ({ ...p, location: `${lat}, ${lng}` }));
          setLocationLoading(false);
          resolve({ lat, lng });
        },
        () => {
          setLocationError(
            "Location permission denied. Using entered coordinates or edit manually.",
          );
          setLocationLoading(false);
          reject(new Error("Location denied"));
        },
        { enableHighAccuracy: true, timeout: 8000, maximumAge: 0 },
      );
    });
  }, []);

  useEffect(() => {
    captureCurrentLocation().catch(() => undefined);
  }, [captureCurrentLocation]);

  const buildPayload = (coords: LatLng) => ({
    emergencyType: selectedType,
    description: formData.description.trim(),
    patientAge: Number(formData.patientAge || 35),
    patientName: formData.patientName.trim() || undefined,
    patientGender: formData.patientGender || undefined,
    bloodGroup: formData.bloodGroup || undefined,
    allergies: formData.allergies.trim() || undefined,
    medicalHistory: formData.medicalHistory.trim() || undefined,
    consciousness: formData.consciousness || undefined,
    breathingStatus: formData.breathingStatus || undefined,
    spo2: formData.spo2 ? Number(formData.spo2) : undefined,
    heartRate: formData.heartRate ? Number(formData.heartRate) : undefined,
    systolicBp: formData.systolicBp ? Number(formData.systolicBp) : undefined,
    userLat: coords.lat,
    userLng: coords.lng,
  });

  const handleRunTriage = async () => {
    setTriageError("");
    const coords =
      parseCoordsFromInput(formData.location) ||
      userCoords || { lat: 22.7196, lng: 75.8577 };
    setTriageLoading(true);
    try {
      const token = localStorage.getItem("token");
      const headers: Record<string, string> = {
        "Content-Type": "application/json",
      };
      if (token) headers.Authorization = `Bearer ${token}`;

      const res = await fetch(`${API_BASE_URL}/ai/triage`, {
        method: "POST",
        headers,
        body: JSON.stringify(buildPayload(coords)),
      });
      const data = await res.json().catch(() => ({}));
      if (!res.ok) {
        throw new Error(data?.message || "Unable to run AI triage.");
      }
      setTriageResult(data);
    } catch (err) {
      setTriageError(
        err instanceof Error ? err.message : "AI triage preview failed.",
      );
    } finally {
      setTriageLoading(false);
    }
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!selectedType) {
      setSubmitError("Please select an emergency type to continue.");
      return;
    }

    setSubmitError("");
    setIsSubmitting(true);
    setLoadingMessage("Running AI patient triage & locating hospital...");

    try {
      let coords = parseCoordsFromInput(formData.location || "") || userCoords;
      if (!coords) {
        coords = await captureCurrentLocation().catch(() => null);
      }

      if (!coords || !hasValidCoords(coords)) {
        throw new Error(
          "Unable to detect valid coordinates. Please enter latitude, longitude.",
        );
      }

      setUserCoords(coords);
      const id = `PENDING-${Date.now().toString(36).toUpperCase()}`;
      const submitPayload = buildPayload(coords);

      const trackingSeed: TrackingSeed = {
        emergencyType: selectedType,
        description: formData.description,
        patientAge: Number(formData.patientAge || 35),
        userLat: coords.lat,
        userLng: coords.lng,
        createdAt: new Date().toISOString(),
        triage: triageResult,
        createRequestPending: true,
        submitPayload,
      };

      try {
        window.sessionStorage.setItem(
          `${TRACKING_SEED_STORAGE_PREFIX}${id}`,
          JSON.stringify(trackingSeed),
        );
      } catch {
        // ignore storage failures
      }

      navigate(`/emergency/tracking/${id}`, {
        state: { trackingSeed },
      });
    } catch (err) {
      setSubmitError(
        err instanceof Error
          ? err.message
          : "Unable to reach emergency services. Please try again or call 112.",
      );
    } finally {
      setIsSubmitting(false);
      setLoadingMessage("");
    }
  };

  return (
    <div className="min-h-screen bg-[#F5F7FA]">
      <header className="bg-white border-b border-border px-6 py-4 shadow-sm">
        <div className="max-w-3xl mx-auto flex items-center justify-between">
          <Link
            to="/emergency"
            className="flex items-center gap-2 text-foreground/70 hover:text-foreground transition"
          >
            <ArrowLeft className="w-5 h-5" />
            Back to Emergency Options
          </Link>
          <div className="flex items-center gap-2">
            <Heart className="w-6 h-6 text-[#C0392B]" />
            <span
              className="text-xl"
              style={{ fontFamily: "Poppins, sans-serif", fontWeight: 700 }}
            >
              MedSutra
            </span>
          </div>
        </div>
      </header>

      <main className="py-8 px-4 sm:px-6">
        <div className="max-w-3xl mx-auto bg-white rounded-2xl shadow-lg p-6 sm:p-8">
          <div className="mb-6">
            <h1
              className="text-2xl text-[#1F3A5F] mb-1"
              style={{ fontFamily: "Poppins, sans-serif", fontWeight: 700 }}
            >
              AI-Triaged Emergency Dispatch
            </h1>
            <p className="text-foreground/60 text-sm">
              Enter symptoms and patient details so AI Triage prioritizes severity, department, and best-matched ambulance & hospital.
            </p>
          </div>

          <form onSubmit={handleSubmit} className="space-y-6">
            <div>
              <label
                className="block text-sm font-semibold text-foreground/80 mb-3"
                style={{ fontFamily: "Poppins, sans-serif" }}
              >
                Emergency Type <span className="text-[#C0392B]">*</span>
              </label>
              <div className="grid grid-cols-2 sm:grid-cols-4 gap-3">
                {EMERGENCY_TYPES.map((t) => (
                  <motion.button
                    key={t.id}
                    type="button"
                    onClick={() => {
                      setSelectedType(t.id);
                      setTriageResult(null);
                    }}
                    whileHover={{ scale: 1.03 }}
                    whileTap={{ scale: 0.97 }}
                    className={`p-3 rounded-xl border-2 transition-all text-left flex flex-col items-center gap-1 cursor-pointer ${
                      selectedType === t.id
                        ? "border-[#C0392B] bg-red-50 shadow-sm"
                        : "border-border hover:border-[#C0392B]/50 hover:bg-red-50/50"
                    }`}
                  >
                    <span className="text-2xl leading-none">{t.icon}</span>
                    <span
                      className={`text-xs text-center leading-tight mt-1 ${
                        selectedType === t.id
                          ? "text-[#C0392B] font-semibold"
                          : "text-foreground/70"
                      }`}
                    >
                      {t.label}
                    </span>
                    {selectedType === t.id ? (
                      <div className="w-4 h-4 bg-[#C0392B] rounded-full flex items-center justify-center mt-1">
                        <CheckCircle2 className="w-3 h-3 text-white" />
                      </div>
                    ) : null}
                  </motion.button>
                ))}
              </div>
            </div>

            <AnimatePresence>
              {selectedType ? (
                <motion.div
                  key="fields"
                  initial={{ opacity: 0, y: 12 }}
                  animate={{ opacity: 1, y: 0 }}
                  className="space-y-5"
                >
                  <div>
                    <label className="flex items-center gap-2 text-sm font-semibold text-foreground/80 mb-2">
                      <FileText className="w-4 h-4" />
                      Symptoms / Description <span className="text-[#C0392B]">*</span>
                    </label>
                    <textarea
                      required
                      value={formData.description}
                      onChange={(e) =>
                        setFormData((p) => ({ ...p, description: e.target.value }))
                      }
                      placeholder="Describe symptoms, onset time, and severity..."
                      rows={3}
                      className="w-full px-4 py-3 border border-border rounded-xl bg-white focus:outline-none focus:ring-2 focus:ring-[#1F3A5F]/30 text-sm resize-none"
                    />
                  </div>

                  {/* Patient Details for AI Triage */}
                  <div className="rounded-2xl border border-slate-200 bg-slate-50/70 p-4 space-y-4">
                    <div className="flex items-center justify-between">
                      <span className="flex items-center gap-2 text-sm font-semibold text-[#1F3A5F]">
                        <User className="w-4 h-4" />
                        Patient Clinical Profile (Improves AI Triage)
                      </span>
                      <button
                        type="button"
                        onClick={() => setShowVitals((v) => !v)}
                        className="text-xs font-semibold text-[#1F3A5F] hover:underline"
                      >
                        {showVitals ? "Hide Vitals" : "+ Add Vitals (SpO2 / HR / BP)"}
                      </button>
                    </div>

                    <div className="grid grid-cols-1 sm:grid-cols-4 gap-3">
                      <div className="sm:col-span-2">
                        <label className="block text-xs font-medium text-slate-600 mb-1">
                          Patient Name
                        </label>
                        <input
                          type="text"
                          value={formData.patientName}
                          onChange={(e) =>
                            setFormData((p) => ({ ...p, patientName: e.target.value }))
                          }
                          placeholder="Optional full name"
                          className="w-full px-3 py-2 border border-border rounded-lg bg-white text-sm"
                        />
                      </div>
                      <div>
                        <label className="block text-xs font-medium text-slate-600 mb-1">
                          Age <span className="text-[#C0392B]">*</span>
                        </label>
                        <input
                          type="number"
                          required
                          min="0"
                          max="130"
                          value={formData.patientAge}
                          onChange={(e) =>
                            setFormData((p) => ({ ...p, patientAge: e.target.value }))
                          }
                          className="w-full px-3 py-2 border border-border rounded-lg bg-white text-sm"
                        />
                      </div>
                      <div>
                        <label className="block text-xs font-medium text-slate-600 mb-1">
                          Gender
                        </label>
                        <select
                          value={formData.patientGender}
                          onChange={(e) =>
                            setFormData((p) => ({ ...p, patientGender: e.target.value }))
                          }
                          className="w-full px-3 py-2 border border-border rounded-lg bg-white text-sm"
                        >
                          <option value="">Select</option>
                          <option value="MALE">Male</option>
                          <option value="FEMALE">Female</option>
                          <option value="OTHER">Other</option>
                        </select>
                      </div>
                    </div>

                    <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
                      <div>
                        <label className="block text-xs font-medium text-slate-600 mb-1">
                          Blood Group
                        </label>
                        <select
                          value={formData.bloodGroup}
                          onChange={(e) =>
                            setFormData((p) => ({ ...p, bloodGroup: e.target.value }))
                          }
                          className="w-full px-3 py-2 border border-border rounded-lg bg-white text-sm"
                        >
                          <option value="">Unknown</option>
                          {BLOOD_GROUPS.filter(Boolean).map((bg) => (
                            <option key={bg} value={bg}>
                              {bg}
                            </option>
                          ))}
                        </select>
                      </div>
                      <div>
                        <label className="block text-xs font-medium text-slate-600 mb-1">
                          Consciousness
                        </label>
                        <select
                          value={formData.consciousness}
                          onChange={(e) =>
                            setFormData((p) => ({ ...p, consciousness: e.target.value }))
                          }
                          className="w-full px-3 py-2 border border-border rounded-lg bg-white text-sm"
                        >
                          <option value="alert">Alert / Responsive</option>
                          <option value="drowsy">Drowsy / Confused</option>
                          <option value="unresponsive">Unresponsive</option>
                        </select>
                      </div>
                      <div>
                        <label className="block text-xs font-medium text-slate-600 mb-1">
                          Breathing Status
                        </label>
                        <select
                          value={formData.breathingStatus}
                          onChange={(e) =>
                            setFormData((p) => ({ ...p, breathingStatus: e.target.value }))
                          }
                          className="w-full px-3 py-2 border border-border rounded-lg bg-white text-sm"
                        >
                          <option value="normal">Normal</option>
                          <option value="labored">Labored / Short of breath</option>
                          <option value="not_breathing">Not breathing</option>
                        </select>
                      </div>
                    </div>

                    <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                      <div>
                        <label className="block text-xs font-medium text-slate-600 mb-1">
                          Known Allergies
                        </label>
                        <input
                          type="text"
                          value={formData.allergies}
                          onChange={(e) =>
                            setFormData((p) => ({ ...p, allergies: e.target.value }))
                          }
                          placeholder="e.g., Penicillin, Sulfa drugs, Peanuts"
                          className="w-full px-3 py-2 border border-border rounded-lg bg-white text-sm"
                        />
                      </div>
                      <div>
                        <label className="block text-xs font-medium text-slate-600 mb-1">
                          Medical History / Conditions
                        </label>
                        <input
                          type="text"
                          value={formData.medicalHistory}
                          onChange={(e) =>
                            setFormData((p) => ({
                              ...p,
                              medicalHistory: e.target.value,
                            }))
                          }
                          placeholder="e.g., Hypertension, Diabetes, Asthma, CAD"
                          className="w-full px-3 py-2 border border-border rounded-lg bg-white text-sm"
                        />
                      </div>
                    </div>

                    {showVitals && (
                      <div className="grid grid-cols-3 gap-3 pt-1">
                        <div>
                          <label className="block text-xs font-medium text-slate-600 mb-1">
                            SpO2 (%)
                          </label>
                          <input
                            type="number"
                            min="40"
                            max="100"
                            value={formData.spo2}
                            onChange={(e) =>
                              setFormData((p) => ({ ...p, spo2: e.target.value }))
                            }
                            placeholder="98"
                            className="w-full px-3 py-2 border border-border rounded-lg bg-white text-sm"
                          />
                        </div>
                        <div>
                          <label className="block text-xs font-medium text-slate-600 mb-1">
                            Heart Rate (bpm)
                          </label>
                          <input
                            type="number"
                            min="20"
                            max="260"
                            value={formData.heartRate}
                            onChange={(e) =>
                              setFormData((p) => ({ ...p, heartRate: e.target.value }))
                            }
                            placeholder="88"
                            className="w-full px-3 py-2 border border-border rounded-lg bg-white text-sm"
                          />
                        </div>
                        <div>
                          <label className="block text-xs font-medium text-slate-600 mb-1">
                            Systolic BP
                          </label>
                          <input
                            type="number"
                            min="40"
                            max="300"
                            value={formData.systolicBp}
                            onChange={(e) =>
                              setFormData((p) => ({ ...p, systolicBp: e.target.value }))
                            }
                            placeholder="120"
                            className="w-full px-3 py-2 border border-border rounded-lg bg-white text-sm"
                          />
                        </div>
                      </div>
                    )}
                  </div>

                  <div>
                    <label className="flex items-center gap-2 text-sm font-semibold text-foreground/80 mb-2">
                      <MapPin className="w-4 h-4" />
                      Location Coordinates (lat, lng)
                    </label>
                    <input
                      type="text"
                      value={formData.location}
                      onChange={(e) =>
                        setFormData((p) => ({ ...p, location: e.target.value }))
                      }
                      placeholder="22.7196, 75.8577"
                      className="w-full px-4 py-2.5 border border-border rounded-xl bg-white text-sm"
                    />
                    <div className="mt-1.5 flex items-center justify-between">
                      <button
                        type="button"
                        onClick={() => captureCurrentLocation().catch(() => undefined)}
                        className="text-xs text-[#1F3A5F] font-semibold hover:underline"
                        disabled={locationLoading}
                      >
                        {locationLoading ? "Detecting GPS..." : "Use current GPS location"}
                      </button>
                      {locationError && (
                        <span className="text-xs text-amber-700">{locationError}</span>
                      )}
                    </div>
                  </div>

                  {/* AI Triage Preview Card */}
                  <div className="rounded-2xl border border-slate-200 bg-white p-4 space-y-3">
                    <div className="flex flex-wrap items-center justify-between gap-2">
                      <div className="flex items-center gap-2 text-sm font-semibold text-[#1F3A5F]">
                        <Activity className="w-4 h-4 text-[#C0392B]" />
                        AI Patient Triage Assessment
                      </div>
                      <button
                        type="button"
                        onClick={handleRunTriage}
                        disabled={triageLoading}
                        className="inline-flex items-center gap-1.5 rounded-lg border border-[#1F3A5F] px-3 py-1.5 text-xs font-semibold text-[#1F3A5F] hover:bg-[#1F3A5F] hover:text-white transition disabled:opacity-50"
                      >
                        <Sparkles className="w-3.5 h-3.5" />
                        {triageLoading ? "Analyzing..." : "Preview AI Triage"}
                      </button>
                    </div>

                    {triageError && (
                      <p className="text-xs text-red-600">{triageError}</p>
                    )}

                    {triageResult && (
                      <div className="space-y-3 pt-1 text-xs">
                        <div className="flex flex-wrap items-center gap-2">
                          <span
                            className={`rounded-full border px-2.5 py-0.5 font-bold uppercase ${
                              SEVERITY_BADGE[triageResult.severity] ||
                              "bg-slate-100 text-slate-800"
                            }`}
                          >
                            {triageResult.severity} Priority
                          </span>
                          <span className="rounded-full bg-slate-100 px-2.5 py-0.5 font-semibold text-slate-700 capitalize">
                            Dept: {triageResult.specialization}
                          </span>
                          {triageResult.estimatedUrgencyScore != null && (
                            <span className="rounded-full bg-slate-100 px-2.5 py-0.5 font-semibold text-slate-700">
                              Urgency: {triageResult.estimatedUrgencyScore}/100
                            </span>
                          )}
                        </div>

                        {triageResult.summary && (
                          <p className="text-slate-700 leading-relaxed">
                            {triageResult.summary}
                          </p>
                        )}

                        {triageResult.redFlags && triageResult.redFlags.length > 0 && (
                          <div className="rounded-xl border border-red-200 bg-red-50 p-2.5 text-red-800 space-y-1">
                            <p className="font-semibold flex items-center gap-1">
                              <AlertTriangle className="w-3.5 h-3.5" /> Clinical Alerts
                            </p>
                            {triageResult.redFlags.map((flag, i) => (
                              <p key={i}>• {flag}</p>
                            ))}
                          </div>
                        )}

                        {(triageResult.stabilizationHospital ||
                          triageResult.recommendedHospital) && (
                          <div className="rounded-xl border border-slate-200 bg-slate-50 p-3 space-y-1">
                            <p className="font-semibold text-slate-900">
                              AI-Recommended Hospital:{" "}
                              {
                                (
                                  triageResult.stabilizationHospital ||
                                  triageResult.recommendedHospital
                                )?.name
                              }
                            </p>
                            {triageResult.routingReason && (
                              <p className="text-slate-600">
                                {triageResult.routingReason}
                              </p>
                            )}
                            {triageResult.transferHospital &&
                              triageResult.transferHospital.name !==
                                triageResult.stabilizationHospital?.name && (
                                <p className="text-slate-600">
                                  Specialty Transfer Center:{" "}
                                  <b>{triageResult.transferHospital.name}</b>
                                </p>
                              )}
                          </div>
                        )}

                        {triageResult.firstAidSteps &&
                          triageResult.firstAidSteps.length > 0 && (
                            <div className="space-y-1">
                              <p className="font-semibold text-slate-800">
                                Immediate Pre-Hospital Steps:
                              </p>
                              {triageResult.firstAidSteps.map((step, i) => (
                                <p key={i} className="text-slate-600">
                                  {i + 1}. {step}
                                </p>
                              ))}
                            </div>
                          )}
                      </div>
                    )}
                  </div>

                  <motion.button
                    type="submit"
                    disabled={isSubmitting || locationLoading}
                    whileHover={!isSubmitting ? { scale: 1.01 } : undefined}
                    whileTap={!isSubmitting ? { scale: 0.98 } : undefined}
                    className="w-full py-4 bg-[#C0392B] text-white rounded-xl hover:bg-[#A93226] transition-colors shadow-md disabled:opacity-60 disabled:cursor-not-allowed"
                    style={{ fontFamily: "Poppins, sans-serif", fontWeight: 600 }}
                  >
                    {isSubmitting
                      ? loadingMessage || "Dispatching..."
                      : "Request AI-Triaged Emergency Ambulance"}
                  </motion.button>
                </motion.div>
              ) : null}
            </AnimatePresence>

            {submitError && (
              <div className="p-4 bg-red-50 border border-red-200 rounded-xl">
                <p className="text-sm text-[#C0392B]">{submitError}</p>
              </div>
            )}
          </form>
        </div>
      </main>
    </div>
  );
}
