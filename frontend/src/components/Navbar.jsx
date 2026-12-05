import { Link, useLocation, useNavigate } from "react-router-dom";
import { useAuth } from "../context/AuthContext";
import {
  BrandMark,
  IconCalendar,
  IconClipboard,
  IconCreditCard,
  IconGrid,
  IconLogout,
  IconSearch,
  IconSettings,
  IconTag,
  IconUser,
  IconUsers,
} from "./icons";

const ROLE_LINKS = {
  CLIENT: [
    { to: "/recherche-salles", label: "Rechercher une salle", icon: IconSearch },
    { to: "/occupation-salles", label: "Occupation des salles", icon: IconGrid },
    { to: "/mes-reservations", label: "Mes réservations", icon: IconCalendar },
    { to: "/mes-paiements", label: "Mes paiements", icon: IconCreditCard },
    { to: "/profil", label: "Mon profil", icon: IconUser },
  ],
  AGENT_SUIVI: [
    { to: "/recherche-salles", label: "Rechercher une salle", icon: IconSearch },
    { to: "/occupation-salles", label: "Occupation des salles", icon: IconGrid },
    { to: "/suivi", label: "Suivi des reservations", icon: IconClipboard },
    { to: "/profil", label: "Mon profil", icon: IconUser },
  ],
  AGENT_PAIEMENT: [
    { to: "/paiements", label: "Paiements", icon: IconCreditCard },
    { to: "/tarifs", label: "Tarifs", icon: IconTag },
    { to: "/profil", label: "Mon profil", icon: IconUser },
  ],
  GERANT: [
    { to: "/recherche-salles", label: "Rechercher une salle", icon: IconSearch },
    { to: "/salles", label: "Salles", icon: IconGrid },
    { to: "/agents", label: "Agents", icon: IconUsers },
    { to: "/clients", label: "Clients", icon: IconUsers },
    { to: "/tarifs", label: "Tarifs", icon: IconTag },
    { to: "/suivi", label: "Suivi", icon: IconClipboard },
    { to: "/paiements", label: "Paiements", icon: IconCreditCard },
    { to: "/parametres", label: "Paramètres", icon: IconSettings },
    { to: "/profil", label: "Mon profil", icon: IconUser },
  ],
};

const ROLE_LABELS = {
  CLIENT: "Client",
  AGENT_SUIVI: "Agent de suivi",
  AGENT_PAIEMENT: "Agent de paiement",
  GERANT: "Gérant",
};

function initiales(prenom, nom) {
  const a = prenom?.trim()?.[0] || "";
  const b = nom?.trim()?.[0] || "";
  return (a + b).toUpperCase() || "?";
}

export default function Navbar() {
  const { auth, logout } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();

  const handleLogout = () => {
    logout();
    navigate("/login", { replace: true });
  };

  const links = ROLE_LINKS[auth.role] || [];

  return (
    <nav className="navbar">
      <Link to="/" className="navbar-brand">
        <BrandMark className="navbar-brand-mark" />
        <span>CalmaSpace</span>
      </Link>

      <div className="navbar-links">
        {links.map((link) => {
          const Icon = link.icon;
          const isActive = location.pathname === link.to || location.pathname.startsWith(`${link.to}/`);
          return (
            <Link
              key={link.to}
              to={link.to}
              className={`navbar-link${isActive ? " active" : ""}`}
              aria-current={isActive ? "page" : undefined}
            >
              <Icon className="navbar-link-icon" />
              <span>{link.label}</span>
            </Link>
          );
        })}
      </div>

      <div className="navbar-user">
        <div className="navbar-user-avatar" aria-hidden="true">{initiales(auth.prenom, auth.nom)}</div>
        <div className="navbar-user-info">
          <span className="navbar-user-name">{auth.prenom} {auth.nom}</span>
          <span className="navbar-user-role">{ROLE_LABELS[auth.role] || auth.role}</span>
        </div>
        <button
          type="button"
          className="navbar-logout"
          onClick={handleLogout}
          aria-label="Deconnexion"
          title="Deconnexion"
        >
          <IconLogout />
        </button>
      </div>
    </nav>
  );
}
