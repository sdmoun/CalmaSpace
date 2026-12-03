import { Navigate } from "react-router-dom";
import { useAuth } from "../context/AuthContext";

const ROLE_HOME = {
  CLIENT: "/recherche-salles",
  AGENT_SUIVI: "/suivi",
  AGENT_PAIEMENT: "/paiements",
  GERANT: "/salles",
};

export default function DashboardPage() {
  const { auth } = useAuth();
  return <Navigate to={ROLE_HOME[auth?.role] || "/login"} replace />;
}
