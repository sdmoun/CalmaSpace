import { useEffect, useState } from "react";
import apiClient from "../api/client";
import Navbar from "../components/Navbar";

export default function ParametresPage() {
  const [form, setForm] = useState(null);
  const [errors, setErrors] = useState({});
  const [message, setMessage] = useState("");
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);

  useEffect(() => {
    apiClient.get("/parametres").then(({ data }) => {
      setForm(data);
      setLoading(false);
    });
  }, []);

  const handleChange = (field) => (e) => {
    setForm({ ...form, [field]: e.target.value });
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setErrors({});
    setMessage("");
    setSaving(true);
    try {
      const { data } = await apiClient.put("/parametres", {
        heureOuverture: form.heureOuverture,
        heureFermeture: form.heureFermeture,
        dureeMaxMinutes: Number(form.dureeMaxMinutes),
        battementMinutes: Number(form.battementMinutes),
      });
      setForm(data);
      setMessage("Paramètres enregistrés avec succès.");
    } catch (err) {
      if (err.response?.status === 400 && err.response.data.fields) {
        setErrors(err.response.data.fields);
      } else {
        setMessage(err.response?.data?.error || "Erreur lors de l'enregistrement.");
      }
    } finally {
      setSaving(false);
    }
  };

  if (loading || !form) {
    return (
      <>
        <Navbar />
        <div className="page"><p>Chargement...</p></div>
      </>
    );
  }

  return (
    <>
      <Navbar />
      <div className="page">
        <h1>Paramètres d'exploitation</h1>
        <p className="subtitle">
          Ces règles s'appliquent automatiquement à toutes les réservations créées ou modifiées
          après leur enregistrement. Les réservations déjà confirmées ne sont pas affectées.
        </p>
        {message && <p className="info" role="status">{message}</p>}
        <form onSubmit={handleSubmit} className="profile-form">
          <label>
            Heure d'ouverture
            <input
              type="time"
              value={form.heureOuverture?.slice(0, 5) || ""}
              onChange={handleChange("heureOuverture")}
            />
            {errors.heureOuverture && <span className="error">{errors.heureOuverture}</span>}
          </label>
          <label>
            Heure de fermeture
            <input
              type="time"
              value={form.heureFermeture?.slice(0, 5) || ""}
              onChange={handleChange("heureFermeture")}
            />
            {errors.heureFermeture && <span className="error">{errors.heureFermeture}</span>}
          </label>
          <label>
            Durée maximale d'une réservation (minutes, 0 = aucune limite)
            <input
              type="number"
              min="0"
              step="1"
              value={form.dureeMaxMinutes}
              onChange={handleChange("dureeMaxMinutes")}
            />
            {errors.dureeMaxMinutes && <span className="error">{errors.dureeMaxMinutes}</span>}
          </label>
          <label>
            Temps de battement entre deux réservations (minutes)
            <input
              type="number"
              min="0"
              step="1"
              value={form.battementMinutes}
              onChange={handleChange("battementMinutes")}
            />
            {errors.battementMinutes && <span className="error">{errors.battementMinutes}</span>}
          </label>
          <div className="form-actions">
            <button type="submit" disabled={saving}>
              {saving ? "Enregistrement..." : "Enregistrer"}
            </button>
          </div>
        </form>
      </div>
    </>
  );
}
