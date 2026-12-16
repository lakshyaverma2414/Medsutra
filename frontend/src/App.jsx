import React, { Suspense, lazy } from "react";
import {
  BrowserRouter as Router,
  Navigate,
  Route,
  Routes,
} from "react-router-dom";
import HospitalShell from "./components/HospitalShell";

const HospitalLandingPage = lazy(() => import("./modules/hospital/landing/LandingPage"));
const LoginPage = lazy(() => import("./modules/hospital/auth/LoginPage"));
const RegisterPage = lazy(() => import("./modules/hospital/auth/RegisterPage"));
const OnboardingPage = lazy(() => import("./modules/hospital/onboarding/OnboardingPage"));
const DashboardPage = lazy(() => import("./modules/hospital/dashboard/DashboardPage"));
const UserEmergenciesPage = lazy(() => import("./modules/hospital/dashboard/UserEmergenciesPage"));
const OperationsPage = lazy(() => import("./modules/hospital/dashboard/OperationsPage"));
const BloodTransfersPage = lazy(() => import("./modules/hospital/blood-transfers/BloodTransfersPage"));
const BloodBankPage = lazy(() => import("./modules/hospital/blood-bank/BloodBankPage"));
const ControlLoginPage = lazy(() => import("./modules/control/auth/ControlLoginPage"));
const ControlDashboardPage = lazy(() => import("./modules/control/dashboard/ControlDashboardPage"));
const ControlDashboardApiPage = lazy(() => import("./modules/control/dashboard/ControlDashboardApiPage"));
const EmergenciesPage = lazy(() => import("./modules/hospital/emergencies/EmergenciesPage"));
const PatientTransfersPage = lazy(() => import("./modules/hospital/patient-transfers/PatientTransfersPage"));
const DoctorsPage = lazy(() => import("./modules/hospital/doctors/DoctorsPage"));
const HospitalManagementPage = lazy(() => import("./modules/hospital/management/HospitalManagementPage"));
const PatientLoginPage = lazy(() => import("./modules/patient/PatientLoginPage"));
const PatientPortalPage = lazy(() => import("./modules/patient/PatientPortalPage"));
const PatientAppointmentPage = lazy(() => import("./modules/patient/PatientAppointmentPage"));
const PatientBillingPage = lazy(() => import("./modules/patient/PatientBillingPage"));
const ClinicalTimelinePage = lazy(() => import("./modules/patient/ClinicalTimelinePage"));

const PublicLandingPage = lazy(() =>
  import("../other-modules/src/app/modules/public/pages/landing-page").then((m) => ({ default: m.LandingPage }))
);
const EmergencyForm = lazy(() =>
  import("../other-modules/src/app/modules/public/pages/emergency-form").then((m) => ({ default: m.EmergencyForm }))
);
const EmergencyHome = lazy(() =>
  import("../other-modules/src/app/modules/public/pages/emergency-home").then((m) => ({ default: m.EmergencyHome }))
);
const AmbulanceTracking = lazy(() =>
  import("../other-modules/src/app/modules/public/pages/ambulance-tracking").then((m) => ({ default: m.AmbulanceTracking }))
);
const BloodDonation = lazy(() =>
  import("../other-modules/src/app/modules/public/pages/blood-donation").then((m) => ({ default: m.BloodDonation }))
);
const PublicLogin = lazy(() =>
  import("../other-modules/src/app/modules/public/pages/login").then((m) => ({ default: m.Login }))
);
const PublicSignUp = lazy(() =>
  import("../other-modules/src/app/modules/public/pages/signup").then((m) => ({ default: m.SignUp }))
);
const EmergencyHospitals = lazy(() =>
  import("../other-modules/src/app/modules/user/pages/emergency-hospitals").then((m) => ({ default: m.EmergencyHospitals }))
);
const MedicalChat = lazy(() =>
  import("../other-modules/src/app/modules/user/pages/medical-chat").then((m) => ({ default: m.MedicalChat }))
);
const DonateBlood = lazy(() =>
  import("../other-modules/src/app/modules/user/pages/donate-blood").then((m) => ({ default: m.DonateBlood }))
);
const AmbulanceServices = lazy(() =>
  import("../other-modules/src/app/modules/user/pages/ambulance-services").then((m) => ({ default: m.AmbulanceServices }))
);

const RouteFallback = () => (
  <div className="flex min-h-screen items-center justify-center bg-[#f5f7fa] p-6" role="status" aria-live="polite">
    <div className="flex items-center gap-3 rounded-2xl border border-slate-200 bg-white px-5 py-3.5 shadow-sm">
      <span className="h-4 w-4 animate-spin rounded-full border-2 border-[#1F3A5F] border-t-transparent" />
      <span className="text-sm font-medium text-slate-700">Loading MedSutra...</span>
    </div>
  </div>
);

const ProtectedRoute = ({ children, redirectTo = "/hospital/login" }) => {
  const token = localStorage.getItem("token");

  if (!token) {
    return <Navigate to={redirectTo} replace />;
  }

  return children;
};

const App = () => {
  const withHospitalShell = (element) => (
    <ProtectedRoute>
      <HospitalShell>{element}</HospitalShell>
    </ProtectedRoute>
  );

  return (
    <Router>
      <Suspense fallback={<RouteFallback />}>
        <Routes>
        <Route path="/" element={<PublicLandingPage />} />
        <Route path="/emergency" element={<EmergencyHome />} />
        <Route path="/emergency/form" element={<EmergencyForm />} />
        <Route
          path="/emergency/tracking/:requestId"
          element={<AmbulanceTracking />}
        />
        <Route path="/blood-donation" element={<BloodDonation />} />
        <Route path="/login" element={<PublicLogin />} />
        <Route path="/patient/login" element={<PatientLoginPage />} />
        <Route path="/patient/portal" element={<PatientPortalPage />} />
        <Route path="/patient/appointments" element={<PatientAppointmentPage />} />
        <Route path="/patient/billing" element={<PatientBillingPage />} />
        <Route path="/patient/timeline" element={<ClinicalTimelinePage />} />
        <Route path="/signup" element={<PublicSignUp />} />

        <Route path="/user/medical-chat" element={<MedicalChat />} />
        <Route path="/user/donate-blood" element={<DonateBlood />} />
        <Route
          path="/user/emergency-hospitals"
          element={<EmergencyHospitals />}
        />
        <Route
          path="/user/ambulance-services"
          element={<AmbulanceServices />}
        />

        <Route path="/hospital" element={<HospitalLandingPage />} />
        <Route path="/hospital/login" element={<LoginPage />} />
        <Route path="/hospital/register" element={<RegisterPage />} />
        <Route
          path="/hospital/onboarding"
          element={
            <ProtectedRoute>
              <OnboardingPage />
            </ProtectedRoute>
          }
        />
        <Route
          path="/hospital/dashboard"
          element={withHospitalShell(<DashboardPage />)}
        />
        <Route
          path="/hospital/user-emergencies"
          element={withHospitalShell(<UserEmergenciesPage />)}
        />
        <Route
          path="/hospital/management"
          element={withHospitalShell(<HospitalManagementPage />)}
        />
        <Route
          path="/hospital/operations"
          element={withHospitalShell(<OperationsPage />)}
        />
        <Route
          path="/hospital/doctors"
          element={withHospitalShell(<DoctorsPage />)}
        />
        <Route
          path="/hospital/blood-transfers"
          element={withHospitalShell(<BloodTransfersPage />)}
        />
        <Route
          path="/hospital/blood-bank"
          element={withHospitalShell(<BloodBankPage />)}
        />
        <Route
          path="/hospital/patient-transfers"
          element={withHospitalShell(<PatientTransfersPage />)}
        />
        <Route
          path="/hospital/emergencies"
          element={withHospitalShell(<EmergenciesPage />)}
        />

        <Route path="/dashboard/user" element={<Navigate to="/" replace />} />
        <Route
          path="/emergency-hospitals"
          element={<Navigate to="/user/emergency-hospitals" replace />}
        />
        <Route
          path="/medical-chat"
          element={<Navigate to="/user/medical-chat" replace />}
        />
        <Route
          path="/donate-blood"
          element={<Navigate to="/user/donate-blood" replace />}
        />
        <Route
          path="/ambulance-services"
          element={<Navigate to="/user/ambulance-services" replace />}
        />

        <Route
          path="/login/hospital"
          element={<Navigate to="/hospital/login" replace />}
        />
        <Route
          path="/signup/hospital"
          element={<Navigate to="/hospital/register" replace />}
        />
        <Route
          path="/register"
          element={<Navigate to="/hospital/register" replace />}
        />
        <Route
          path="/onboarding"
          element={<Navigate to="/hospital/onboarding" replace />}
        />
        <Route
          path="/dashboard"
          element={<Navigate to="/hospital/dashboard" replace />}
        />
        <Route
          path="/dashboard/hospital"
          element={<Navigate to="/hospital/dashboard" replace />}
        />
        <Route
          path="/operations"
          element={<Navigate to="/hospital/operations" replace />}
        />
        <Route
          path="/doctors"
          element={<Navigate to="/hospital/doctors" replace />}
        />
        <Route
          path="/blood-transfers"
          element={<Navigate to="/hospital/blood-transfers" replace />}
        />
        <Route
          path="/blood-bank"
          element={<Navigate to="/hospital/blood-bank" replace />}
        />
        <Route
          path="/patient-transfers"
          element={<Navigate to="/hospital/patient-transfers" replace />}
        />
        <Route
          path="/emergencies"
          element={<Navigate to="/hospital/emergencies" replace />}
        />

        <Route path="/login/control" element={<ControlLoginPage />} />
        <Route
          path="/dashboard/control-room"
          element={
            <ProtectedRoute redirectTo="/login/control">
              <ControlDashboardPage />
            </ProtectedRoute>
          }
        />
        <Route
          path="/dashboard/control-room-api"
          element={
            <ProtectedRoute redirectTo="/login/control">
              <ControlDashboardApiPage />
            </ProtectedRoute>
          }
        />

        <Route path="*" element={<Navigate to="/" replace />} />
        </Routes>
      </Suspense>
    </Router>
  );
};

export default App;
