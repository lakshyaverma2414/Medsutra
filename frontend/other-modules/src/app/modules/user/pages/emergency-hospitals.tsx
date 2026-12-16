import { useCallback, useEffect, useMemo, useState } from "react";
import { Link } from "react-router";
import {
  Heart,
  MapPin,
  Phone,
  Bed,
  Ambulance,
  Clock,
  Search,
  Wind,
  Activity,
  Navigation,
  RefreshCw,
} from "lucide-react";
import { motion } from "motion/react";
import { MobileMenu } from "../../../shared/components/mobile-menu";
import { BackButton } from "../../../shared/components/back-button";

const API_BASE_URL =
  import.meta.env.VITE_API_BASE_URL || "http://localhost:3000";

type EmergencyHospitalItem = {
  id: number;
  name: string;
  phone?: string;
  email?: string;
  address?: string;
  lat?: number | null;
  lng?: number | null;
  distanceKm?: number | null;
  etaMinutes?: number | null;
  status: string;
  icuBeds: number;
  ventilators: number;
  oxygenCylinders: number;
  generalBeds: number;
  availableAmbulances: number;
  ambulances: number;
  bloodUnits: number;
  doctorCount: number;
  specializations: string[];
};

const SPECIALTY_FILTERS = [
  "All",
  "Cardiology",
  "Neurology",
  "Orthopedics",
  "Pulmonology",
  "Pediatrics",
  "Gynecology",
];

const STATUS_CLASSES: Record<string, string> = {
  Available: "bg-emerald-100 text-emerald-800 border-emerald-200",
  Limited: "bg-amber-100 text-amber-800 border-amber-200",
  Full: "bg-red-100 text-red-800 border-red-200",
};

export function EmergencyHospitals() {
  const [hospitals, setHospitals] = useState<EmergencyHospitalItem[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [search, setSearch] = useState("");
  const [specialty, setSpecialty] = useState("All");
  const [sortBy, setSortBy] = useState<"nearest" | "icu" | "ambulances">("nearest");
  const [onlyReadyAmbulance, setOnlyReadyAmbulance] = useState(false);
  const [coords, setCoords] = useState<{ lat: number; lng: number }>({
    lat: 22.7196,
    lng: 75.8577,
  });
  const [gpsActive, setGpsActive] = useState(false);

  const loadHospitals = useCallback(async (lat: number, lng: number) => {
    setLoading(true);
    setError("");
    try {
      const res = await fetch(
        `${API_BASE_URL}/user/hospitals?lat=${encodeURIComponent(lat)}&lng=${encodeURIComponent(lng)}`,
      );
      const data = await res.json().catch(() => []);
      if (!res.ok) {
        throw new Error(data?.message || "Failed to load hospitals.");
      }
      setHospitals(Array.isArray(data) ? data : []);
    } catch (err) {
      setError(
        err instanceof Error ? err.message : "Unable to load emergency hospitals.",
      );
    } finally {
      setLoading(false);
    }
  }, []);

  const detectLocation = useCallback(() => {
    if (!("geolocation" in navigator)) {
      void loadHospitals(coords.lat, coords.lng);
      return;
    }
    navigator.geolocation.getCurrentPosition(
      (pos) => {
        const next = {
          lat: Number(pos.coords.latitude.toFixed(6)),
          lng: Number(pos.coords.longitude.toFixed(6)),
        };
        setCoords(next);
        setGpsActive(true);
        void loadHospitals(next.lat, next.lng);
      },
      () => {
        setGpsActive(false);
        void loadHospitals(coords.lat, coords.lng);
      },
      { enableHighAccuracy: true, timeout: 6000, maximumAge: 60000 },
    );
  }, [coords.lat, coords.lng, loadHospitals]);

  useEffect(() => {
    detectLocation();
  }, []);

  const filteredHospitals = useMemo(() => {
    const query = search.trim().toLowerCase();
    const list = hospitals.filter((h) => {
      if (onlyReadyAmbulance && h.availableAmbulances <= 0) return false;
      if (specialty !== "All") {
        const matchesSpec = (h.specializations || []).some((s) =>
          s.toLowerCase().includes(specialty.toLowerCase()),
        );
        if (!matchesSpec) return false;
      }
      if (query) {
        const hay = `${h.name} ${h.address || ""} ${(h.specializations || []).join(" ")}`.toLowerCase();
        if (!hay.includes(query)) return false;
      }
      return true;
    });

    return [...list].sort((a, b) => {
      if (sortBy === "icu") return b.icuBeds - a.icuBeds;
      if (sortBy === "ambulances") return b.availableAmbulances - a.availableAmbulances;
      const d1 = a.distanceKm ?? Number.MAX_SAFE_INTEGER;
      const d2 = b.distanceKm ?? Number.MAX_SAFE_INTEGER;
      return d1 - d2;
    });
  }, [hospitals, onlyReadyAmbulance, search, sortBy, specialty]);

  return (
    <div className="min-h-screen bg-[#F5F7FA]">
      <header className="bg-white border-b border-border px-4 py-4 sticky top-0 z-40 shadow-sm">
        <div className="max-w-7xl mx-auto flex items-center justify-between gap-3">
          <div className="flex items-center gap-3">
            <MobileMenu userType="user" />
            <BackButton />
            <Link to="/" className="flex items-center gap-2">
              <Heart className="w-6 h-6 text-[#C0392B]" />
              <span
                className="text-lg"
                style={{ fontFamily: "Poppins, sans-serif", fontWeight: 700 }}
              >
                MedSutra
              </span>
            </Link>
          </div>
          <div className="flex items-center gap-2">
            <button
              type="button"
              onClick={() => void loadHospitals(coords.lat, coords.lng)}
              className="inline-flex items-center gap-1.5 rounded-lg border border-border bg-white px-3 py-1.5 text-xs font-semibold text-foreground/80 hover:bg-slate-50 transition"
            >
              <RefreshCw className="w-3.5 h-3.5" />
              Refresh
            </button>
            <Link
              to="/emergency/form"
              className="rounded-lg bg-[#C0392B] px-3.5 py-1.5 text-xs font-semibold text-white hover:bg-[#A33327] transition"
            >
              AI Triage SOS
            </Link>
          </div>
        </div>
      </header>

      <main className="py-6 px-4">
        <div className="max-w-7xl mx-auto space-y-6">
          <div className="flex flex-wrap items-end justify-between gap-4">
            <div>
              <h1
                className="text-2xl sm:text-3xl mb-1 text-[#1F3A5F]"
                style={{ fontFamily: "Poppins, sans-serif", fontWeight: 700 }}
              >
                Emergency Hospitals Directory
              </h1>
              <p className="text-sm text-foreground/70">
                Live ICU beds, ventilators, oxygen, ambulances & specialist availability{" "}
                {gpsActive ? "using your GPS location" : "(default Indore coordinates)"}
              </p>
            </div>
            <button
              type="button"
              onClick={detectLocation}
              className="inline-flex items-center gap-1.5 rounded-xl border border-[#1F3A5F]/20 bg-white px-3.5 py-2 text-xs font-semibold text-[#1F3A5F] hover:bg-[#1F3A5F]/5 transition"
            >
              <MapPin className="w-3.5 h-3.5" />
              {gpsActive ? "GPS Active — Update" : "Use My GPS Location"}
            </button>
          </div>

          {/* Emergency SOS Banner */}
          <div className="bg-gradient-to-r from-[#C0392B] to-[#A33327] text-white rounded-2xl p-5 sm:p-6 shadow-lg">
            <div className="flex flex-col sm:flex-row sm:items-center gap-4">
              <div className="w-12 h-12 bg-white/20 rounded-xl flex items-center justify-center shrink-0">
                <Ambulance className="w-6 h-6" />
              </div>
              <div className="flex-1">
                <h2
                  className="text-xl mb-1"
                  style={{ fontFamily: "Poppins, sans-serif", fontWeight: 600 }}
                >
                  Need Immediate Emergency Dispatch?
                </h2>
                <p className="text-white/90 text-sm">
                  Submit patient symptoms and details for AI-triaged ambulance routing, or call 112 / 102.
                </p>
              </div>
              <Link
                to="/emergency/form"
                className="inline-flex items-center justify-center px-6 py-3 bg-white text-[#C0392B] rounded-xl hover:bg-white/90 transition text-sm shrink-0"
                style={{ fontFamily: "Poppins, sans-serif", fontWeight: 600 }}
              >
                Request Emergency SOS
              </Link>
            </div>
          </div>

          {/* Filters */}
          <div className="bg-white rounded-2xl border border-slate-200 p-4 shadow-sm space-y-3">
            <div className="grid gap-3 md:grid-cols-[1fr_auto_auto]">
              <div className="relative">
                <Search className="w-4 h-4 text-slate-400 absolute left-3.5 top-3" />
                <input
                  type="text"
                  value={search}
                  onChange={(e) => setSearch(e.target.value)}
                  placeholder="Search hospital name, area, or specialty..."
                  className="w-full rounded-xl border border-slate-200 bg-slate-50/50 pl-10 pr-4 py-2 text-sm focus:border-[#1F3A5F] focus:bg-white focus:outline-none"
                />
              </div>

              <select
                value={sortBy}
                onChange={(e) =>
                  setSortBy(e.target.value as "nearest" | "icu" | "ambulances")
                }
                className="rounded-xl border border-slate-200 bg-white px-3.5 py-2 text-sm font-medium text-slate-700 focus:border-[#1F3A5F] focus:outline-none"
              >
                <option value="nearest">Sort: Nearest Distance</option>
                <option value="icu">Sort: Most ICU Beds</option>
                <option value="ambulances">Sort: Most Ready Ambulances</option>
              </select>

              <label className="inline-flex items-center gap-2 rounded-xl border border-slate-200 px-3.5 py-2 text-xs font-semibold text-slate-700 cursor-pointer select-none">
                <input
                  type="checkbox"
                  checked={onlyReadyAmbulance}
                  onChange={(e) => setOnlyReadyAmbulance(e.target.checked)}
                  className="rounded border-slate-300 text-[#1F3A5F]"
                />
                Ready Ambulances Only
              </label>
            </div>

            <div className="flex flex-wrap gap-2">
              {SPECIALTY_FILTERS.map((spec) => (
                <button
                  key={spec}
                  type="button"
                  onClick={() => setSpecialty(spec)}
                  className={`rounded-full px-3 py-1 text-xs font-semibold transition ${
                    specialty === spec
                      ? "bg-[#1F3A5F] text-white"
                      : "bg-slate-100 text-slate-700 hover:bg-slate-200"
                  }`}
                >
                  {spec}
                </button>
              ))}
            </div>
          </div>

          {error && (
            <div className="rounded-2xl border border-red-200 bg-red-50 p-4 text-sm text-red-700">
              {error}
            </div>
          )}

          {loading ? (
            <div className="grid gap-4 md:grid-cols-2">
              {[1, 2, 3, 4].map((n) => (
                <div
                  key={n}
                  className="h-60 animate-pulse rounded-2xl bg-white p-6 shadow-sm"
                />
              ))}
            </div>
          ) : filteredHospitals.length === 0 ? (
            <div className="rounded-2xl border border-dashed border-slate-300 bg-white p-10 text-center text-sm text-slate-500">
              No hospitals match the selected filters.
            </div>
          ) : (
            <div className="grid gap-5 md:grid-cols-2">
              {filteredHospitals.map((hospital, index) => (
                <motion.div
                  key={hospital.id}
                  initial={{ opacity: 0, y: 14 }}
                  animate={{ opacity: 1, y: 0 }}
                  transition={{ delay: Math.min(index * 0.04, 0.25) }}
                  className="bg-white rounded-2xl border border-slate-200 shadow-sm p-6 hover:shadow-md transition flex flex-col justify-between"
                >
                  <div>
                    <div className="flex items-start justify-between gap-3 mb-3">
                      <div className="min-w-0">
                        <h3
                          className="text-lg sm:text-xl text-slate-900 mb-1"
                          style={{
                            fontFamily: "Poppins, sans-serif",
                            fontWeight: 600,
                          }}
                        >
                          {hospital.name}
                        </h3>
                        <div className="flex flex-wrap items-center gap-3 text-xs text-slate-500">
                          {hospital.distanceKm != null && (
                            <span className="flex items-center gap-1 font-medium text-slate-700">
                              <MapPin className="w-3.5 h-3.5 text-[#C0392B]" />
                              {hospital.distanceKm.toFixed(1)} km away
                            </span>
                          )}
                          {hospital.etaMinutes != null && (
                            <span className="flex items-center gap-1">
                              <Clock className="w-3.5 h-3.5" />
                              ETA ~{hospital.etaMinutes} mins
                            </span>
                          )}
                          <span>{hospital.doctorCount} doctors</span>
                        </div>
                      </div>
                      <span
                        className={`shrink-0 border px-3 py-1 rounded-full text-xs font-semibold ${
                          STATUS_CLASSES[hospital.status] ||
                          "bg-slate-100 text-slate-700 border-slate-200"
                        }`}
                      >
                        {hospital.status}
                      </span>
                    </div>

                    <p className="text-xs text-slate-600 mb-3">
                      {hospital.address || "Address unavailable"}
                    </p>

                    {hospital.specializations &&
                      hospital.specializations.length > 0 && (
                        <div className="flex flex-wrap gap-1.5 mb-4">
                          {hospital.specializations.slice(0, 6).map((spec) => (
                            <span
                              key={spec}
                              className="rounded-md bg-slate-100 px-2 py-0.5 text-[11px] font-medium text-slate-700"
                            >
                              {spec}
                            </span>
                          ))}
                        </div>
                      )}

                    <div className="grid grid-cols-4 gap-2 mb-4">
                      <div className="p-2.5 bg-[#F5F7FA] rounded-xl text-center">
                        <Bed className="w-4 h-4 text-[#1F3A5F] mx-auto mb-1" />
                        <div className="text-base font-bold text-slate-900">
                          {hospital.icuBeds}
                        </div>
                        <div className="text-[11px] text-slate-500">ICU Beds</div>
                      </div>
                      <div className="p-2.5 bg-[#F5F7FA] rounded-xl text-center">
                        <Activity className="w-4 h-4 text-[#C0392B] mx-auto mb-1" />
                        <div className="text-base font-bold text-slate-900">
                          {hospital.ventilators}
                        </div>
                        <div className="text-[11px] text-slate-500">Ventilators</div>
                      </div>
                      <div className="p-2.5 bg-[#F5F7FA] rounded-xl text-center">
                        <Wind className="w-4 h-4 text-sky-600 mx-auto mb-1" />
                        <div className="text-base font-bold text-slate-900">
                          {hospital.oxygenCylinders}
                        </div>
                        <div className="text-[11px] text-slate-500">Oxygen</div>
                      </div>
                      <div className="p-2.5 bg-[#F5F7FA] rounded-xl text-center">
                        <Ambulance className="w-4 h-4 text-[#2A9D8F] mx-auto mb-1" />
                        <div className="text-base font-bold text-slate-900">
                          {hospital.availableAmbulances}/{hospital.ambulances}
                        </div>
                        <div className="text-[11px] text-slate-500">Ambulances</div>
                      </div>
                    </div>
                  </div>

                  <div className="flex flex-wrap gap-2.5">
                    <a
                      href={`tel:${hospital.phone || "112"}`}
                      className="flex-1 min-w-[120px] py-2.5 px-3 bg-[#C0392B] text-white rounded-xl hover:bg-[#A33327] transition flex items-center justify-center gap-1.5 text-xs font-semibold"
                    >
                      <Phone className="w-4 h-4" />
                      Call {hospital.phone || "Emergency"}
                    </a>
                    {hospital.lat != null && hospital.lng != null && (
                      <a
                        href={`https://www.google.com/maps/dir/?api=1&destination=${hospital.lat},${hospital.lng}`}
                        target="_blank"
                        rel="noopener noreferrer"
                        className="flex-1 min-w-[120px] py-2.5 px-3 border border-[#1F3A5F] text-[#1F3A5F] rounded-xl hover:bg-[#1F3A5F]/10 transition flex items-center justify-center gap-1.5 text-xs font-semibold"
                      >
                        <Navigation className="w-4 h-4" />
                        Directions
                      </a>
                    )}
                    <Link
                      to="/patient/appointments"
                      className="py-2.5 px-3 border border-slate-200 text-slate-700 rounded-xl hover:bg-slate-50 transition flex items-center justify-center text-xs font-semibold"
                    >
                      Book OPD
                    </Link>
                  </div>
                </motion.div>
              ))}
            </div>
          )}
        </div>
      </main>
    </div>
  );
}
