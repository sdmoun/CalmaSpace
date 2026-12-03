import { useState } from "react";
import { Link } from "react-router-dom";
import apiClient from "../api/client";

const PROFILS = [
  ["ETUDIANT", "Étudiant"],
  ["ELEVE_SECONDAIRE", "Élève du secondaire"],
  ["DEVELOPPEUR", "Développeur"],
  ["ENTREPRENEUR", "Entrepreneur"],
];

export default function RegisterPage() {
  const [form, setForm] = useState({ nom: "", prenom: "", email: "", telephone: "", password: "", profilType: "" });
  const [error, setError] = useState("");
  const [success, setSuccess] = useState(false);
  const [loading, setLoading] = useState(false);

  const update = (event) => setForm({ ...form, [event.target.name]: event.target.value });

  async function handleSubmit(event) {
    event.preventDefault();
    setError("");
    setLoading(true);
    try {
      await apiClient.post("/auth/register", {
        nom: form.nom.trim(), prenom: form.prenom.trim(), email: form.email.trim(),
        telephone: form.telephone.trim() || null, password: form.password, profilType: form.profilType,
      });
      setSuccess(true);
    } catch (err) {
      if (err.response?.status === 409) setError("Cette adresse e-mail est déjà utilisée.");
      else if (err.response?.status === 400) {
        const fieldErrors = Object.values(err.response.data?.fields || {});
        setError(fieldErrors[0] || "Vérifiez les informations saisies.");
      } else setError("Inscription impossible. Vérifiez la connexion au serveur et réessayez.");
    } finally {
      setLoading(false);
    }
  }

  return (
    <div className="auth-page">
      <form onSubmit={handleSubmit} className="auth-form" noValidate>
        <h1>Créer un compte client</h1>
        <p className="subtitle">Remplissez les informations pour vous inscrire.</p>
        {error && <p className="error" role="alert">{error}</p>}
        {success ? (
          <div role="status">
            <p>Votre compte a été créé. Vous pouvez maintenant vous connecter.</p>
            <Link to="/login">Aller à la connexion</Link>
          </div>
        ) : (
          <>
            <label>Nom<input name="nom" value={form.nom} onChange={update} required maxLength={100} /></label>
            <label>Prénom<input name="prenom" value={form.prenom} onChange={update} required maxLength={100} /></label>
            <label>Email<input name="email" type="email" value={form.email} onChange={update} required maxLength={255} /></label>
            <label>Téléphone (facultatif)<input name="telephone" type="tel" value={form.telephone} onChange={update} maxLength={30} /></label>
            <label>Type de profil
              <select name="profilType" value={form.profilType} onChange={update} required>
                <option value="">Choisir un profil</option>
                {PROFILS.map(([value, label]) => <option key={value} value={value}>{label}</option>)}
              </select>
            </label>
            <label>Mot de passe<input name="password" type="password" value={form.password} onChange={update} required minLength={6} autoComplete="new-password" /></label>
            <button type="submit" disabled={loading}>{loading ? "Création..." : "Créer mon compte"}</button>
            <p className="auth-switch">Déjà un compte ? <Link to="/login">Se connecter</Link></p>
          </>
        )}
      </form>
    </div>
  );
}
