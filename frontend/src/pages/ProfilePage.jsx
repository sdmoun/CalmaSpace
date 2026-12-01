import { useEffect, useState } from "react";
import apiClient from "../api/client";
import Navbar from "../components/Navbar";
import { useAuth } from "../context/AuthContext";

export default function ProfilePage() {
  const { syncProfile } = useAuth();
  const [profile, setProfile] = useState(null);
  const [form, setForm] = useState(null);
  const [errors, setErrors] = useState({});
  const [message, setMessage] = useState("");
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);

  useEffect(() => {
    apiClient.get("/me").then(({ data }) => {
      setProfile(data);
      setForm(data);
      setLoading(false);
    });
  }, []);

  const handleChange = (field) => (e) => {
    setForm({ ...form, [field]: e.target.value });
  };

  const handleCancel = () => {
    setForm(profile);
    setErrors({});
    setMessage("");
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setErrors({});
    setMessage("");
    setSaving(true);
    try {
      const { data } = await apiClient.put("/me", form);
      syncProfile(data);
      setProfile(data);
      setForm(data);
      setMessage("Profil mis a jour avec succes.");
    } catch (err) {
      if (err.response?.status === 400 && err.response.data.fields) {
        setErrors(err.response.data.fields);
      } else {
        setMessage(err.response?.data?.error || "Erreur lors de la mise a jour.");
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
        <h1>Mon profil</h1>
        <p className="subtitle">Profil actuel : {profile.profilType || "Non defini"}</p>
        {message && <p className="info">{message}</p>}
        <form onSubmit={handleSubmit} className="profile-form">
          <label>
            Nom
            <input value={form.nom} onChange={handleChange("nom")} />
            {errors.nom && <span className="error">{errors.nom}</span>}
          </label>
          <label>
            Prenom
            <input value={form.prenom} onChange={handleChange("prenom")} />
            {errors.prenom && <span className="error">{errors.prenom}</span>}
          </label>
          <label>
            Email
            <input value={form.email} onChange={handleChange("email")} />
            {errors.email && <span className="error">{errors.email}</span>}
          </label>
          <label>
            Telephone
            <input value={form.telephone || ""} onChange={handleChange("telephone")} />
          </label>
          <label>
            Profil
            <select
              value={form.profilType || "Standard"}
              onChange={handleChange("profilType")}
            >
              <option value="Standard">Standard</option>
              <option value="Premium">Premium</option>
            </select>
          </label>
          <div className="form-actions">
            <button type="submit" disabled={saving}>
              {saving ? "Enregistrement..." : "Enregistrer"}
            </button>
            <button type="button" onClick={handleCancel} disabled={saving}>
              Annuler
            </button>
          </div>
        </form>
      </div>
    </>
  );
}
