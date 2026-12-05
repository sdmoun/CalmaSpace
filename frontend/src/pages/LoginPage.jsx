import { useState } from "react";
import { Navigate, useLocation, useNavigate } from "react-router-dom";
import { useAuth } from "../context/AuthContext";
import { Link } from "react-router-dom";

const ROLE_HOME = {
  CLIENT: "/recherche-salles",
  AGENT_SUIVI: "/suivi",
  AGENT_PAIEMENT: "/paiements",
  GERANT: "/salles",
};

export default function LoginPage() {
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [error, setError] = useState("");
  const [loading, setLoading] = useState(false);
  const { auth, isAuthenticated, login } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();

  if (isAuthenticated) {
    return <Navigate to={ROLE_HOME[auth?.role] || "/"} replace />;
  }

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError("");

    const emailNettoye = email.trim();
    if (!emailNettoye || !password) {
      setError("Veuillez saisir votre email et votre mot de passe.");
      return;
    }

    setLoading(true);
    try {
      const session = await login(emailNettoye, password);
      const fromPath = location.state?.from?.pathname;
      const roleTarget = ROLE_HOME[session.role] || "/";
      const redirectTo =
        fromPath && fromPath !== "/" && fromPath !== "/login" ? fromPath : roleTarget;
      navigate(redirectTo, { replace: true });
    } catch (err) {
      if (err.response?.status === 401) {
        setError(err.response?.data?.error || "Email ou mot de passe incorrect");
      } else if (err.response?.data?.error === "Compte désactivé") {
        setError(err.response?.data?.message || "Votre compte est désactivé. Veuillez contacter le gérant.");
      } else if (err.response?.status === 400) {
        setError("Email ou mot de passe incorrect");
      } else {
        setError(err.response?.data?.error || "Connexion impossible");
      }
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="auth-page">
      <form onSubmit={handleSubmit} className="auth-form" noValidate>
        <h1>CalmaSpace</h1>
        <p className="subtitle">Gestion des salles</p>
        {error && (
          <p className="error" role="alert">
            {error}
          </p>
        )}
        <label>
          Email
          <input
            type="email"
            value={email}
            onChange={(e) => setEmail(e.target.value)}
            required
            autoFocus
          />
        </label>
        <label>
          Mot de passe
          <input
            type="password"
            value={password}
            onChange={(e) => setPassword(e.target.value)}
            required
          />
        </label>
        <p className="auth-switch"><Link to="/mot-de-passe-oublie">Mot de passe oublié ?</Link></p>
        <button type="submit" disabled={loading}>
          {loading ? "Connexion..." : "Se connecter"}
        </button>
        <p className="auth-switch">
          Pas encore de compte ? <Link to="/inscription">Créer un compte client</Link>
        </p>
      </form>
    </div>
  );
}
