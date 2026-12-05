import { useState } from "react";
import { Link } from "react-router-dom";
import apiClient from "../api/client";

export default function ForgotPasswordPage() {
  const [email, setEmail] = useState("");
  const [message, setMessage] = useState("");
  const [error, setError] = useState("");
  const [loading, setLoading] = useState(false);

  async function handleSubmit(event) {
    event.preventDefault();
    setMessage("");
    setError("");
    setLoading(true);
    try {
      const { data } = await apiClient.post("/auth/forgot-password", { email: email.trim() });
      setMessage(data.message);
    } catch (requestError) {
      setError(requestError.response?.data?.fields?.email || "Demande impossible. Réessayez plus tard.");
    } finally {
      setLoading(false);
    }
  }

  return (
    <div className="auth-page">
      <form onSubmit={handleSubmit} className="auth-form" noValidate>
        <h1>Mot de passe oublié</h1>
        <p className="subtitle">Saisissez l’adresse email associée à votre compte.</p>
        {message && <p role="status">{message}</p>}
        {error && <p className="error" role="alert">{error}</p>}
        <label>Email<input type="email" value={email} onChange={(event) => setEmail(event.target.value)} required autoComplete="email" /></label>
        <button type="submit" disabled={loading}>{loading ? "Envoi..." : "Envoyer le lien"}</button>
        <p className="auth-switch"><Link to="/login">Retour à la connexion</Link></p>
      </form>
    </div>
  );
}
