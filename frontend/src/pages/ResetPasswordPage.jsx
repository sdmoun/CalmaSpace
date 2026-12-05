import { useState } from "react";
import { Link, useSearchParams } from "react-router-dom";
import apiClient from "../api/client";

export default function ResetPasswordPage() {
  const [searchParams] = useSearchParams();
  const [password, setPassword] = useState("");
  const [confirmation, setConfirmation] = useState("");
  const [message, setMessage] = useState("");
  const [error, setError] = useState("");
  const [loading, setLoading] = useState(false);
  const token = searchParams.get("token") || "";

  async function handleSubmit(event) {
    event.preventDefault();
    setError("");
    setMessage("");
    if (password !== confirmation) {
      setError("Les deux mots de passe ne correspondent pas.");
      return;
    }
    setLoading(true);
    try {
      const { data } = await apiClient.post("/auth/reset-password", { token, newPassword: password });
      setMessage(data.message);
    } catch (requestError) {
      const fields = requestError.response?.data?.fields || {};
      setError(fields.newPassword || requestError.response?.data?.error || "Lien invalide ou expiré. Demandez un nouveau lien.");
    } finally {
      setLoading(false);
    }
  }

  return (
    <div className="auth-page">
      <form onSubmit={handleSubmit} className="auth-form" noValidate>
        <h1>Nouveau mot de passe</h1>
        <p className="subtitle">Choisissez un mot de passe d’au moins 8 caractères.</p>
        {message ? <><p role="status">{message}</p><Link to="/login">Aller à la connexion</Link></> : <>
          {error && <p className="error" role="alert">{error}</p>}
          {!token && <p className="error" role="alert">Le lien est manquant. Demandez une nouvelle réinitialisation.</p>}
          <label>Nouveau mot de passe<input type="password" value={password} onChange={(event) => setPassword(event.target.value)} required minLength={8} autoComplete="new-password" /></label>
          <label>Confirmer le mot de passe<input type="password" value={confirmation} onChange={(event) => setConfirmation(event.target.value)} required minLength={8} autoComplete="new-password" /></label>
          <button type="submit" disabled={loading || !token}>{loading ? "Enregistrement..." : "Changer le mot de passe"}</button>
        </>}
        {!message && <p className="auth-switch"><Link to="/login">Retour à la connexion</Link></p>}
      </form>
    </div>
  );
}
