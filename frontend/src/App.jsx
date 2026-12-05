import { Navigate, Route, Routes } from "react-router-dom";
import { AuthProvider } from "./context/AuthContext";
import ProtectedRoute from "./routes/ProtectedRoute";
import LoginPage from "./pages/LoginPage";
import RegisterPage from "./pages/RegisterPage";
import DashboardPage from "./pages/DashboardPage";
import ProfilePage from "./pages/ProfilePage";
import AccessDeniedPage from "./pages/AccessDeniedPage";
import SallesPage from "./pages/SallesPage";
import ModifierSallePage from "./pages/ModifierSallePage";
import AjouterSallePage from "./pages/AjouterSallePage";
import RechercheSallesPage from "./pages/RechercheSallesPage";
import SalleDetailsPage from "./pages/SalleDetailsPage";
import AgentsPage from "./pages/AgentsPage";
import TarifsPage from "./pages/TarifsPage";
import ParametresPage from "./pages/ParametresPage";
import SuiviPage from "./pages/SuiviPage";
import PaiementsPage from "./pages/PaiementsPage";
import ClientsPage from "./pages/ClientsPage";
import MesReservationsPage from "./pages/MesReservationsPage";
import MesPaiementsPage from "./pages/MesPaiementsPage";
import OccupationSallePage from "./pages/OccupationSallePage";
import ForgotPasswordPage from "./pages/ForgotPasswordPage";
import ResetPasswordPage from "./pages/ResetPasswordPage";

export default function App() {
  return (
    <AuthProvider>
      <Routes>
        <Route path="/login" element={<LoginPage />} />
        <Route path="/mot-de-passe-oublie" element={<ForgotPasswordPage />} />
        <Route path="/reinitialiser-mot-de-passe" element={<ResetPasswordPage />} />
        <Route path="/inscription" element={<RegisterPage />} />
        <Route path="/acces-refuse" element={<AccessDeniedPage />} />

        <Route path="/" element={<ProtectedRoute><DashboardPage /></ProtectedRoute>} />
        <Route path="/profil" element={<ProtectedRoute><ProfilePage /></ProtectedRoute>} />

        <Route
          path="/recherche-salles"
          element={
            <ProtectedRoute allowedRoles={["CLIENT", "AGENT_SUIVI", "GERANT"]}>
              <RechercheSallesPage />
            </ProtectedRoute>
          }
        />

        <Route
          path="/occupation-salles"
          element={
            <ProtectedRoute allowedRoles={["CLIENT", "AGENT_SUIVI", "GERANT"]}>
              <OccupationSallePage />
            </ProtectedRoute>
          }
        />

        <Route
          path="/salles/:id/details"
          element={
            <ProtectedRoute allowedRoles={["CLIENT"]}>
              <SalleDetailsPage />
            </ProtectedRoute>
          }
        />

        <Route
          path="/mes-reservations"
          element={
            <ProtectedRoute allowedRoles={["CLIENT"]}>
              <MesReservationsPage />
            </ProtectedRoute>
          }
        />
        {/* US6.6 : historique des paiements et reçus du client */}
        <Route
          path="/mes-paiements"
          element={
            <ProtectedRoute allowedRoles={["CLIENT"]}>
              <MesPaiementsPage />
            </ProtectedRoute>
          }
        />

        <Route
          path="/salles"
          element={
            <ProtectedRoute allowedRoles={["GERANT"]}>
              <SallesPage />
            </ProtectedRoute>
          }
        />
        <Route
          path="/salles/nouvelle"
          element={
            <ProtectedRoute allowedRoles={["GERANT"]}>
              <AjouterSallePage />
            </ProtectedRoute>
          }
        />
        <Route
          path="/salles/:id/modifier"
          element={
            <ProtectedRoute allowedRoles={["GERANT"]}>
              <ModifierSallePage />
            </ProtectedRoute>
          }
        />
        <Route
          path="/agents"
          element={
            <ProtectedRoute allowedRoles={["GERANT"]}>
              <AgentsPage />
            </ProtectedRoute>
          }
        />
        <Route path="/clients" element={<ProtectedRoute allowedRoles={["GERANT"]}><ClientsPage /></ProtectedRoute>} />
        <Route
          path="/tarifs"
          element={
            <ProtectedRoute allowedRoles={["GERANT", "AGENT_PAIEMENT"]}>
              <TarifsPage />
            </ProtectedRoute>
          }
        />
        <Route
          path="/suivi"
          element={
            <ProtectedRoute allowedRoles={["AGENT_SUIVI", "GERANT"]}>
              <SuiviPage />
            </ProtectedRoute>
          }
        />
        <Route
          path="/paiements"
          element={
            <ProtectedRoute allowedRoles={["AGENT_PAIEMENT", "GERANT"]}>
              <PaiementsPage />
            </ProtectedRoute>
          }
        />
        <Route
          path="/parametres"
          element={
            <ProtectedRoute allowedRoles={["GERANT"]}>
              <ParametresPage />
            </ProtectedRoute>
          }
        />

        <Route path="*" element={<Navigate to="/" replace />} />
      </Routes>
    </AuthProvider>
  );
}
