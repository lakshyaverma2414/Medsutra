import React, {
  useCallback,
  useEffect,
  useMemo,
  useRef,
  useState,
} from "react";
import { Link, useLocation, useNavigate } from "react-router-dom";
import { AlertTriangle, BellRing, Clock3, LogOut, MapPin, Menu, X } from "lucide-react";
import { fetchHospitalEmergencies } from "../modules/hospital/dashboard/dashboard.api";
import { useApiPolling } from "../hooks/useApiPolling";
import { getTokenPayload } from "../utils/apiClient";

const NAV_ITEMS = [
  { href: "/hospital/dashboard", label: "Dashboard" },
  { href: "/hospital/operations", label: "Operations" },
  { href: "/hospital/management", label: "HMS" },
  { href: "/hospital/doctors", label: "Doctors" },
  { href: "/hospital/blood-transfers", label: "Blood Network" },
  { href: "/hospital/blood-bank", label: "Blood Bank" },
  { href: "/hospital/patient-transfers", label: "Transfers" },
  { href: "/hospital/emergencies", label: "Emergencies" },
];

const HospitalShell = ({ children }) => {
  const location = useLocation();
  const navigate = useNavigate();
  const notificationsActive =
    location.pathname === "/hospital/user-emergencies";
  const [alertEmergency, setAlertEmergency] = useState(null);
  const [isAlertOpen, setIsAlertOpen] = useState(false);
  const [pendingAlertCount, setPendingAlertCount] = useState(0);
  const [mobileMenuOpen, setMobileMenuOpen] = useState(false);
  const acknowledgedIdsRef = useRef(new Set());
  const hospitalNotifiedIdsRef = useRef(new Set());

  const roleLabel = useMemo(() => {
    const role = getTokenPayload()?.role || "HOSPITAL_ADMIN";
    return String(role).replaceAll("_", " ");
  }, []);

  const formatTime = useCallback((value) => {
    const date = new Date(value);
    if (Number.isNaN(date.getTime())) return "Just now";
    return date.toLocaleString([], {
      month: "short",
      day: "2-digit",
      hour: "2-digit",
      minute: "2-digit",
    });
  }, []);

  const scanHospitalNotifiedEmergencies = useCallback(async () => {
    try {
      const activeEmergencies = await fetchHospitalEmergencies({ active: true });
      const queue = (Array.isArray(activeEmergencies) ? activeEmergencies : [])
        .filter((item) => item?.emergencyStatus === "hospital_notified")
        .sort(
          (a, b) =>
            new Date(b.createdAt || 0).getTime() -
            new Date(a.createdAt || 0).getTime(),
        );

      setPendingAlertCount(queue.length);
      hospitalNotifiedIdsRef.current = new Set(
        queue.map((item) => String(item.id)),
      );

      const nextEmergency = queue.find(
        (item) => !acknowledgedIdsRef.current.has(String(item.id)),
      );

      if (!nextEmergency) return;

      if (
        isAlertOpen &&
        String(alertEmergency?.id) === String(nextEmergency.id)
      ) {
        return;
      }

      if (!isAlertOpen) {
        setAlertEmergency(nextEmergency);
        setIsAlertOpen(true);
      }
    } catch {
      // Polling hook handles backoff on transient failures.
    }
  }, [alertEmergency?.id, isAlertOpen]);

  useEffect(() => {
    scanHospitalNotifiedEmergencies();
  }, [scanHospitalNotifiedEmergencies]);

  useApiPolling(scanHospitalNotifiedEmergencies, {
    enabled: true,
    intervalMs: 4000,
  });

  useEffect(() => {
    setMobileMenuOpen(false);
  }, [location.pathname]);

  const acknowledgeCurrentAlert = useCallback(() => {
    hospitalNotifiedIdsRef.current.forEach((emergencyId) => {
      acknowledgedIdsRef.current.add(emergencyId);
    });
    setIsAlertOpen(false);
  }, []);

  useEffect(() => {
    if (!isAlertOpen && !mobileMenuOpen) return undefined;
    const onKeyDown = (event) => {
      if (event.key === "Escape") {
        if (isAlertOpen) acknowledgeCurrentAlert();
        if (mobileMenuOpen) setMobileMenuOpen(false);
      }
    };
    window.addEventListener("keydown", onKeyDown);
    return () => window.removeEventListener("keydown", onKeyDown);
  }, [isAlertOpen, mobileMenuOpen, acknowledgeCurrentAlert]);

  const handleLogout = useCallback(() => {
    localStorage.removeItem("token");
    navigate("/hospital/login", { replace: true });
  }, [navigate]);

  const emergencyLocation = useMemo(() => {
    if (!alertEmergency) return "Unknown";
    const lat = Number(alertEmergency.userLat);
    const lng = Number(alertEmergency.userLng);
    if (!Number.isFinite(lat) || !Number.isFinite(lng)) return "Unknown";
    return `${lat.toFixed(5)}, ${lng.toFixed(5)}`;
  }, [alertEmergency]);

  return (
    <div className="app-shell">
      <a
        href="#hospital-main"
        className="sr-only focus:not-sr-only focus:fixed focus:left-4 focus:top-4 focus:z-50 focus:rounded-xl focus:bg-white focus:px-4 focus:py-2 focus:text-sm focus:font-semibold focus:text-slate-900 focus:shadow-lg"
      >
        Skip to content
      </a>

      <header className="app-shell__header">
        <div className="app-shell__inner">
          <div className="flex items-center gap-2.5">
            <button
              type="button"
              onClick={() => setMobileMenuOpen(true)}
              className="inline-flex h-10 w-10 items-center justify-center rounded-xl border border-white/15 bg-white/10 text-white lg:hidden"
              aria-label="Open navigation menu"
              aria-expanded={mobileMenuOpen}
            >
              <Menu className="h-5 w-5" />
            </button>

            <Link to="/hospital/dashboard" className="app-shell__brand">
              <span className="app-shell__brand-mark" aria-hidden="true">+</span>
              <div className="app-shell__brand-copy">
                <h1>MedSutra</h1>
                <p>Hospital Command Center</p>
              </div>
            </Link>
          </div>

          <nav className="app-shell__nav hidden lg:flex" aria-label="Hospital navigation">
            {NAV_ITEMS.map((item) => {
              const active = location.pathname === item.href;
              return (
                <Link
                  key={item.href}
                  to={item.href}
                  aria-current={active ? "page" : undefined}
                  className={`app-shell__nav-link ${active ? "app-shell__nav-link--active" : ""}`}
                >
                  {item.label}
                </Link>
              );
            })}
          </nav>

          <div className="app-shell__actions">
            <span className="hidden rounded-full border border-white/15 bg-white/10 px-3 py-1 text-[11px] font-semibold uppercase tracking-wider text-white/85 xl:inline-flex">
              {roleLabel}
            </span>
            <Link
              to="/hospital/user-emergencies"
              aria-label={`Incoming emergencies (${pendingAlertCount} active)`}
              className={`app-shell__alert-cta ${notificationsActive ? "app-shell__alert-cta--active" : ""}`}
            >
              <span className="app-shell__alert-icon-wrap">
                <BellRing className="h-4 w-4" />
              </span>
              <span className="hidden text-xs font-semibold sm:inline">Queue</span>
              {pendingAlertCount > 0 && (
                <span className="rounded-full bg-white px-2 py-0.5 text-[11px] font-bold text-[#c93f2f]">
                  {pendingAlertCount}
                </span>
              )}
            </Link>
            <button
              type="button"
              className="inline-flex items-center gap-1.5 rounded-xl border border-white/20 bg-white/10 px-3.5 py-2.5 text-sm font-semibold text-white transition hover:bg-white/20"
              onClick={handleLogout}
            >
              <LogOut className="h-4 w-4" />
              <span className="hidden sm:inline">Log Out</span>
            </button>
          </div>
        </div>
      </header>

      {mobileMenuOpen && (
        <div
          className="fixed inset-0 z-50 lg:hidden"
          role="dialog"
          aria-modal="true"
          aria-label="Hospital navigation drawer"
        >
          <div
            className="fixed inset-0 bg-slate-950/60 backdrop-blur-xs"
            onClick={() => setMobileMenuOpen(false)}
          />
          <div className="fixed inset-y-0 left-0 flex w-72 max-w-[85vw] flex-col bg-[#1F3A5F] p-5 text-white shadow-2xl">
            <div className="flex items-center justify-between border-b border-white/15 pb-4">
              <div>
                <p className="text-lg font-bold">MedSutra</p>
                <p className="text-[11px] uppercase tracking-widest text-white/70">{roleLabel}</p>
              </div>
              <button
                type="button"
                onClick={() => setMobileMenuOpen(false)}
                className="rounded-lg p-2 text-white/80 hover:bg-white/10"
                aria-label="Close navigation menu"
              >
                <X className="h-5 w-5" />
              </button>
            </div>
            <nav className="mt-4 flex flex-1 flex-col gap-1.5 overflow-y-auto" aria-label="Mobile hospital navigation">
              {NAV_ITEMS.map((item) => {
                const active = location.pathname === item.href;
                return (
                  <Link
                    key={item.href}
                    to={item.href}
                    aria-current={active ? "page" : undefined}
                    className={`rounded-xl px-3.5 py-2.5 text-sm font-medium transition ${
                      active
                        ? "bg-[#2A9D8F] text-white"
                        : "text-white/85 hover:bg-white/10"
                    }`}
                  >
                    {item.label}
                  </Link>
                );
              })}
            </nav>
          </div>
        </div>
      )}

      <main id="hospital-main" className="app-shell__main">
        <div className="app-shell__frame">{children}</div>
      </main>

      {isAlertOpen && alertEmergency ? (
        <div
          className="fixed inset-0 z-120 flex items-center justify-center bg-slate-950/60 px-4 backdrop-blur-sm"
          role="dialog"
          aria-modal="true"
          aria-labelledby="incoming-emergency-title"
        >
          <div className="w-full max-w-xl rounded-3xl border border-rose-200 bg-white shadow-[0_38px_90px_-30px_rgba(15,23,42,0.62)]">
            <div className="flex items-center justify-between rounded-t-3xl border-b border-rose-100 bg-linear-to-r from-rose-600 to-orange-500 px-5 py-4 text-white">
              <div className="flex items-center gap-2.5">
                <span className="rounded-xl bg-white/15 p-2">
                  <AlertTriangle className="h-5 w-5" />
                </span>
                <div>
                  <p className="text-[11px] font-semibold uppercase tracking-[0.2em] text-white/80">
                    Critical incoming emergency
                  </p>
                  <h3 id="incoming-emergency-title" className="text-base font-bold">
                    Hospital Notified
                  </h3>
                </div>
              </div>
              <span className="rounded-full bg-white/18 px-2.5 py-1 text-xs font-semibold">
                Active
              </span>
            </div>

            <div className="space-y-4 px-5 py-5">
              <div>
                <p className="text-lg font-bold text-slate-900">
                  {alertEmergency.emergencyType || "Emergency"}
                </p>
                <p className="mt-1 text-sm text-slate-600">
                  {alertEmergency.description || "No description provided"}
                </p>
              </div>

              <div className="grid gap-3 sm:grid-cols-2">
                <div className="rounded-2xl border border-slate-200 bg-slate-50 px-3.5 py-3 text-sm text-slate-700">
                  <p className="mb-1 text-[11px] font-semibold uppercase tracking-[0.2em] text-slate-400">
                    Reported
                  </p>
                  <div className="flex items-center gap-2 font-medium">
                    <Clock3 className="h-4 w-4 text-slate-500" />
                    {formatTime(alertEmergency.createdAt)}
                  </div>
                </div>
                <div className="rounded-2xl border border-slate-200 bg-slate-50 px-3.5 py-3 text-sm text-slate-700">
                  <p className="mb-1 text-[11px] font-semibold uppercase tracking-[0.2em] text-slate-400">
                    Patient location
                  </p>
                  <div className="flex items-center gap-2 font-medium">
                    <MapPin className="h-4 w-4 text-slate-500" />
                    {emergencyLocation}
                  </div>
                </div>
              </div>

              <div className="flex flex-wrap items-center justify-end gap-2">
                <button
                  type="button"
                  onClick={acknowledgeCurrentAlert}
                  className="btn-secondary"
                >
                  Dismiss
                </button>
                <Link
                  to="/hospital/user-emergencies"
                  onClick={acknowledgeCurrentAlert}
                  className="btn-primary"
                >
                  Open Emergency Queue
                </Link>
              </div>
            </div>
          </div>
        </div>
      ) : null}
    </div>
  );
};

export default HospitalShell;
