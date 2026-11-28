import { Link } from "react-router-dom";
import Navbar from "../components/Navbar";
import { useAuth } from "../context/AuthContext";

const ROLE_DESCRIPTIONS = {
  CLIENT: "Vous pouvez consulter et modifier votre profil.",
  AGENT_SUIVI: "Vous pouvez suivre les reservations en cours.",
  AGENT_PAIEMENT: "Vous pouvez enregistrer les paiements.",
  GERANT: "Vous avez acces a toutes les fonctions de gestion.",
};

export default function DashboardPage() {
  const { auth } = useAuth();

  return (
    <>
      <Navbar />
      <div className="page">
        <h1>Bienvenue, {auth.prenom}</h1>
        <p>{ROLE_DESCRIPTIONS[auth.role]}</p>
        <p>
          <Link to="/profil">Acceder a mon profil</Link>
        </p>
      </div>
    </>
  );
}
