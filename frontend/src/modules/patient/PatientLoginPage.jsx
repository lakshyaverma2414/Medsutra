import React, { useEffect, useState } from "react";
import { Link, useNavigate } from "react-router-dom";
import { Eye, EyeOff, Heart } from "lucide-react";
import { apiRequest } from "../../utils/apiClient";

export default function PatientLoginPage() {
  const nav = useNavigate();
  const [mode, setMode] = useState("login");
  const [hospitals, setHospitals] = useState([]);
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [reg, setReg] = useState({
    hospitalId: "",
    name: "",
    phone: "",
    age: "",
    gender: "",
    bloodGroup: "",
  });
  const [showPassword, setShowPassword] = useState(false);
  const [error, setError] = useState("");
  const [loading, setLoading] = useState(false);

  useEffect(() => {
    if (mode !== "register" || hospitals.length) return;
    apiRequest("/auth/hospitals")
      .then((list) => {
        const rows = Array.isArray(list) ? list : [];
        setHospitals(rows);
        if (rows.length && !reg.hospitalId) {
          setReg((prev) => ({ ...prev, hospitalId: String(rows[0].id) }));
        }
      })
      .catch(() => undefined);
  }, [mode, hospitals.length, reg.hospitalId]);

  const submit = async (e) => {
    e.preventDefault();
    setError("");
    setLoading(true);
    try {
      const d =
        mode === "register"
          ? await apiRequest("/auth/patient/register", {
              method: "POST",
              body: JSON.stringify({
                hospitalId: Number(reg.hospitalId),
                name: reg.name.trim(),
                email: email.trim(),
                phone: reg.phone.trim(),
                password,
                age: reg.age ? Number(reg.age) : null,
                gender: reg.gender || null,
                bloodGroup: reg.bloodGroup || null,
              }),
            })
          : await apiRequest("/auth/patient/login", {
              method: "POST",
              body: JSON.stringify({ email: email.trim(), password }),
            });
      localStorage.setItem("token", d.token);
      localStorage.setItem("patient", JSON.stringify(d.patient));
      nav(mode === "register" ? "/patient/appointments" : "/patient/portal");
    } catch (err) {
      setError(err.message || "Authentication failed");
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="auth-screen">
      <div className="mx-auto flex min-h-[calc(100vh-4rem)] max-w-md items-center px-4">
        <div className="auth-card w-full">
          <div className="mb-5 text-center">
            <Link to="/" className="inline-flex items-center gap-2 text-3xl font-bold text-[#1F3A5F]">
              <Heart className="h-7 w-7 text-[#C0392B]" />
              MedSutra
            </Link>
            <h1 className="mt-4 text-2xl font-bold">
              {mode === "register" ? "Patient Registration" : "Patient Login"}
            </h1>
            <p className="mt-1 text-sm text-slate-500">
              {mode === "register"
                ? "Create your patient account to book appointments online"
                : "Access your appointments, records, reports and bills"}
            </p>
          </div>

          <div className="mb-5 grid grid-cols-2 gap-2 rounded-2xl bg-slate-100 p-1" role="tablist" aria-label="Patient auth mode">
            <button
              type="button"
              role="tab"
              aria-selected={mode === "login"}
              onClick={() => { setMode("login"); setError(""); }}
              className={`rounded-xl py-2 text-xs font-semibold transition ${
                mode === "login" ? "bg-[#1F3A5F] text-white shadow-sm" : "text-slate-600"
              }`}
            >
              Sign In
            </button>
            <button
              type="button"
              role="tab"
              aria-selected={mode === "register"}
              onClick={() => { setMode("register"); setError(""); }}
              className={`rounded-xl py-2 text-xs font-semibold transition ${
                mode === "register" ? "bg-[#1F3A5F] text-white shadow-sm" : "text-slate-600"
              }`}
            >
              New Patient
            </button>
          </div>

          {error && (
            <div role="alert" className="status-banner status-banner--error mb-4">
              {error}
            </div>
          )}

          <form onSubmit={submit} className="space-y-4">
            {mode === "register" && (
              <>
                <div>
                  <label htmlFor="patient-hospital" className="label-ui">Hospital</label>
                  <select
                    id="patient-hospital"
                    className="input-ui"
                    value={reg.hospitalId}
                    onChange={(e) => setReg({ ...reg, hospitalId: e.target.value })}
                    required
                  >
                    <option value="">Select hospital</option>
                    {hospitals.map((h) => (
                      <option key={h.id} value={h.id}>{h.name}</option>
                    ))}
                  </select>
                </div>
                <div>
                  <label htmlFor="patient-name" className="label-ui">Full Name</label>
                  <input
                    id="patient-name"
                    className="input-ui"
                    value={reg.name}
                    onChange={(e) => setReg({ ...reg, name: e.target.value })}
                    required
                    placeholder="Your full name"
                  />
                </div>
                <div className="grid grid-cols-2 gap-3">
                  <div>
                    <label htmlFor="patient-phone" className="label-ui">Phone</label>
                    <input
                      id="patient-phone"
                      className="input-ui"
                      value={reg.phone}
                      onChange={(e) => setReg({ ...reg, phone: e.target.value })}
                      required
                      placeholder="9876543210"
                    />
                  </div>
                  <div>
                    <label htmlFor="patient-age" className="label-ui">Age</label>
                    <input
                      id="patient-age"
                      className="input-ui"
                      type="number"
                      min="0"
                      max="130"
                      value={reg.age}
                      onChange={(e) => setReg({ ...reg, age: e.target.value })}
                      placeholder="Age"
                    />
                  </div>
                </div>
              </>
            )}

            <div>
              <label htmlFor="patient-email" className="label-ui">Email</label>
              <input
                id="patient-email"
                className="input-ui"
                type="email"
                autoComplete="email"
                value={email}
                onChange={(e) => setEmail(e.target.value)}
                required
                placeholder="patient11@medsutra.local"
              />
            </div>

            <div>
              <label htmlFor="patient-password" className="label-ui">Password</label>
              <div className="relative">
                <input
                  id="patient-password"
                  className="input-ui pr-11"
                  type={showPassword ? "text" : "password"}
                  autoComplete={mode === "register" ? "new-password" : "current-password"}
                  minLength={6}
                  value={password}
                  onChange={(e) => setPassword(e.target.value)}
                  required
                  placeholder={mode === "register" ? "Min 6 characters" : "Enter your password"}
                />
                <button
                  type="button"
                  onClick={() => setShowPassword((v) => !v)}
                  className="absolute right-3 top-1/2 -translate-y-1/2 rounded-lg p-1 text-slate-400 hover:text-slate-700"
                  aria-label={showPassword ? "Hide password" : "Show password"}
                >
                  {showPassword ? <EyeOff className="h-4 w-4" /> : <Eye className="h-4 w-4" />}
                </button>
              </div>
            </div>

            <button className="btn-primary w-full py-3" disabled={loading}>
              {loading
                ? mode === "register"
                  ? "Creating account..."
                  : "Signing in..."
                : mode === "register"
                  ? "Create Account & Book"
                  : "Sign in"}
            </button>
          </form>

          <div className="mt-6 flex items-center justify-between text-sm text-slate-500">
            <Link to="/login" className="font-medium text-slate-600 hover:text-[#1F3A5F]">
              All Login Options
            </Link>
            <Link to="/" className="font-semibold text-[#1F3A5F] hover:underline">
              ← Back to MedSutra
            </Link>
          </div>
        </div>
      </div>
    </div>
  );
}
