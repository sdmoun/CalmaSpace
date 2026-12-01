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

  const [passwordForm, setPasswordForm] = useState({
    currentPassword: "",
    newPassword: "",
    confirmNewPassword: "",
  });
  const [passwordErrors, setPasswordErrors] = useState({});
  const [passwordMessage, setPasswordMessage] = useState("");
  const [changingPassword, setChangingPassword] = useState(false);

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

  const handlePasswordChange = (field) => (e) => {
    setPasswordForm({ ...passwordForm, [field]: e.target.value });
  };

  const handlePasswordSubmit = async (e) => {
    e.preventDefault();
    setPasswordErrors({});
    setPasswordMessage("");

    if (passwordForm.newPassword !== passwordForm.confirmNewPassword) {
      setPasswordErrors({ confirmNewPassword: "Les mots de passe ne correspondent pas" });
      return;
    }

    setChangingPassword(true);
    try {
      await apiClient.put("/me/password", {
        currentPassword: passwordForm.currentPassword,
        newPassword: passwordForm.newPassword,
      });
      setPasswordForm({ currentPassword: "", newPassword: "", confirmNewPassword: "" });
      setPasswordMessage("Mot de passe mis a jour avec succes.");
    } catch (err) {
      if (err.response?.status === 400 && err.response.data.fields) {
        setPasswordErrors(err.response.data.fields);
      } else {
        setPasswordMessage(err.response?.data?.error || "Erreur lors du changement de mot de passe.");
      }
    } finally {
      setChangingPassword(false);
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

        <h2>Changer le mot de passe</h2>
        {passwordMessage && <p className="info">{passwordMessage}</p>}
        <form onSubmit={handlePasswordSubmit} className="profile-form">
          <label>
            Mot de passe actuel
            <input
              type="password"
              value={passwordForm.currentPassword}
              onChange={handlePasswordChange("currentPassword")}
            />
            {passwordErrors.currentPassword && <span className="error">{passwordErrors.currentPassword}</span>}
          </label>
          <label>
            Nouveau mot de passe
            <input
              type="password"
              value={passwordForm.newPassword}
              onChange={handlePasswordChange("newPassword")}
            />
            {passwordErrors.newPassword && <span className="error">{passwordErrors.newPassword}</span>}
          </label>
          <label>
            Confirmer le nouveau mot de passe
            <input
              type="password"
              value={passwordForm.confirmNewPassword}
              onChange={handlePasswordChange("confirmNewPassword")}
            />
            {passwordErrors.confirmNewPassword && <span className="error">{passwordErrors.confirmNewPassword}</span>}
          </label>
          <div className="form-actions">
            <button type="submit" disabled={changingPassword}>
              {changingPassword ? "Enregistrement..." : "Changer le mot de passe"}
            </button>
          </div>
        </form>
      </div>
    </>
  );
}
