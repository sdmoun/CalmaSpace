import { Link, useNavigate } from "react-router-dom";
import { useAuth } from "../context/AuthContext";

const ROLE_LINKS = {
  CLIENT: [
    { to: "/recherche-salles", label: "Rechercher une salle" },
    { to: "/occupation-salles", label: "Occupation des salles" },
    { to: "/mes-reservations", label: "Mes réservations" },
    { to: "/mes-paiements", label: "Mes paiements" },
    { to: "/profil", label: "Mon profil" },
  ],
  AGENT_SUIVI: [
    { to: "/recherche-salles", label: "Rechercher une salle" },
    { to: "/occupation-salles", label: "Occupation des salles" },
    { to: "/suivi", label: "Suivi des reservations" },
    { to: "/profil", label: "Mon profil" },
  ],
  AGENT_PAIEMENT: [
    { to: "/paiements", label: "Paiements" },
    { to: "/tarifs", label: "Tarifs" },
    { to: "/profil", label: "Mon profil" },
  ],
  GERANT: [
    { to: "/recherche-salles", label: "Rechercher une salle" },
    { to: "/salles", label: "Salles" },
    { to: "/agents", label: "Agents" },
    { to: "/clients", label: "Clients" },
    { to: "/tarifs", label: "Tarifs" },
    { to: "/suivi", label: "Suivi" },
    { to: "/paiements", label: "Paiements" },
    { to: "/parametres", label: "Paramètres" },
    { to: "/profil", label: "Mon profil" },
  ],
};

export default function Navbar() {
  const { auth, logout } = useAuth();
  const navigate = useNavigate();

  const handleLogout = () => {
    logout();
    navigate("/login", { replace: true });
  };

  const links = ROLE_LINKS[auth.role] || [];

  return (
    <nav className="navbar">
      <Link to="/" className="navbar-brand">CalmaSpace</Link>
      <div className="navbar-links">
        {links.map((link) => (
          <Link key={link.to} to={link.to}>{link.label}</Link>
        ))}
      </div>
      <div className="navbar-user">
        <span>{auth.prenom} {auth.nom} &middot; {auth.role}</span>
        <button onClick={handleLogout}>Deconnexion</button>
      </div>
    </nav>
  );
}
