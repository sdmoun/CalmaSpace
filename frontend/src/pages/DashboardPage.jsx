import { Link } from "react-router-dom";
import Navbar from "../components/Navbar";
import { useAuth } from "../context/AuthContext";

const ROLE_DESCRIPTIONS = {
  CLIENT: "Vous pouvez rechercher des salles disponibles et gerer votre profil.",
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
        {(auth.role === "CLIENT" || auth.role === "GERANT") && (
          <p>
            <Link to="/recherche-salles">Rechercher une salle disponible</Link>
          </p>
        )}
        {(auth.role === "AGENT_SUIVI" || auth.role === "GERANT") && (
          <p>
            <Link to="/suivi">Acceder au suivi des reservations</Link>
          </p>
        )}
        {(auth.role === "AGENT_PAIEMENT" || auth.role === "GERANT") && (
          <p>
            <Link to="/paiements">Acceder aux paiements</Link>
          </p>
        )}
        {auth.role === "GERANT" && (
          <p>
            <Link to="/agents">Gerer les comptes agents</Link>
          </p>
        )}
        <p>
          <Link to="/profil">Acceder a mon profil</Link>
        </p>
      </div>
    </>
  );
}
