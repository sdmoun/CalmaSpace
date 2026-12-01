import { useEffect, useState } from "react";
import apiClient from "../api/client";
import Navbar from "../components/Navbar";

const AGENT_ROLES = [
  { value: "AGENT_SUIVI", label: "Agent de suivi" },
  { value: "AGENT_PAIEMENT", label: "Agent de paiement" },
];

const EMPTY_FORM = {
  nom: "",
  prenom: "",
  email: "",
  password: "",
  role: "AGENT_SUIVI",
};

export default function AgentsPage() {
  const [agents, setAgents] = useState([]);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState("");

  const [form, setForm] = useState(EMPTY_FORM);
  const [fieldErrors, setFieldErrors] = useState({});
  const [serverError, setServerError] = useState("");
  const [successMessage, setSuccessMessage] = useState("");
  const [saving, setSaving] = useState(false);

  useEffect(() => {
    let cancelled = false;

    apiClient
      .get("/agents")
      .then(({ data }) => {
        if (!cancelled) {
          setAgents(Array.isArray(data) ? data : []);
        }
      })
      .catch((err) => {
        if (!cancelled) {
          setLoadError(
            err.response?.data?.error ||
              err.response?.data?.message ||
              "Impossible de charger la liste des agents."
          );
        }
      })
      .finally(() => {
        if (!cancelled) {
          setLoading(false);
        }
      });

    return () => {
      cancelled = true;
    };
  }, []);

  const validateClient = () => {
    const errors = {};
    if (!form.nom.trim()) {
      errors.nom = "Le nom est obligatoire";
    }
    if (!form.prenom.trim()) {
      errors.prenom = "Le prénom est obligatoire";
    }
    const emailNettoye = form.email.trim();
    if (!emailNettoye) {
      errors.email = "L'email est obligatoire";
    } else if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(emailNettoye)) {
      errors.email = "Format d'email invalide";
    }
    if (!form.password) {
      errors.password = "Le mot de passe est obligatoire";
    } else if (form.password.length < 6) {
      errors.password = "Le mot de passe doit contenir au moins 6 caractères";
    }
    if (!form.role) {
      errors.role = "Le rôle est obligatoire";
    }
    return errors;
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setServerError("");
    setSuccessMessage("");

    const clientErrors = validateClient();
    if (Object.keys(clientErrors).length > 0) {
      setFieldErrors(clientErrors);
      return;
    }

    setFieldErrors({});
    setSaving(true);

    try {
      const { data } = await apiClient.post("/agents", {
        nom: form.nom.trim(),
        prenom: form.prenom.trim(),
        email: form.email.trim(),
        password: form.password,
        role: form.role,
      });

      setAgents((prev) =>
        [...prev, data].sort((a, b) =>
          `${a.nom} ${a.prenom}`.localeCompare(`${b.nom} ${b.prenom}`, "fr")
        )
      );
      setForm(EMPTY_FORM);
      setSuccessMessage(
        `Compte ${data.roleLabel} créé avec succès pour ${data.prenom} ${data.nom} (${data.email}).`
      );
    } catch (err) {
      if (err.response?.status === 400 && err.response.data?.fields) {
        setFieldErrors(err.response.data.fields);
      } else {
        setServerError(
          err.response?.data?.error ||
            err.response?.data?.message ||
            "Erreur lors de la création du compte agent."
        );
      }
    } finally {
      setSaving(false);
    }
  };

  return (
    <>
      <Navbar />
      <div className="page page-wide">
        <div className="salles-header">
          <div>
            <h1>Gestion des comptes agents</h1>
            <p className="subtitle">
              Créez des comptes pour les agents de suivi et les agents de paiement.
            </p>
          </div>
        </div>

        <section className="agent-form-section" aria-label="Créer un compte agent">
          <h2>Créer un agent</h2>

          {successMessage && (
            <p className="info" role="status">
              {successMessage}
            </p>
          )}
          {serverError && (
            <p className="error" role="alert">
              {serverError}
            </p>
          )}

          <form onSubmit={handleSubmit} className="profile-form" noValidate>
            <div className="agent-form-grid">
              <label>
                Nom
                <input
                  type="text"
                  value={form.nom}
                  onChange={(e) => setForm({ ...form, nom: e.target.value })}
                />
                {fieldErrors.nom && <span className="error">{fieldErrors.nom}</span>}
              </label>

              <label>
                Prénom
                <input
                  type="text"
                  value={form.prenom}
                  onChange={(e) => setForm({ ...form, prenom: e.target.value })}
                />
                {fieldErrors.prenom && <span className="error">{fieldErrors.prenom}</span>}
              </label>

              <label>
                Email
                <input
                  type="email"
                  placeholder="agent@calmaspace.com"
                  value={form.email}
                  onChange={(e) => setForm({ ...form, email: e.target.value })}
                />
                {fieldErrors.email && <span className="error">{fieldErrors.email}</span>}
              </label>

              <label>
                Mot de passe
                <input
                  type="password"
                  placeholder="Minimum 6 caractères"
                  value={form.password}
                  onChange={(e) => setForm({ ...form, password: e.target.value })}
                />
                {fieldErrors.password && <span className="error">{fieldErrors.password}</span>}
              </label>

              <label>
                Rôle
                <select
                  value={form.role}
                  onChange={(e) => setForm({ ...form, role: e.target.value })}
                >
                  {AGENT_ROLES.map((roleOption) => (
                    <option key={roleOption.value} value={roleOption.value}>
                      {roleOption.label}
                    </option>
                  ))}
                </select>
                {fieldErrors.role && <span className="error">{fieldErrors.role}</span>}
              </label>
            </div>

            <div className="form-actions">
              <button type="submit" disabled={saving}>
                {saving ? "Création..." : "Créer le compte agent"}
              </button>
            </div>
          </form>
        </section>

        <section className="agents-list-section" aria-label="Liste des agents">
          <h2>Agents existants</h2>

          {loading && <p>Chargement des agents...</p>}

          {!loading && loadError && (
            <p className="error" role="alert">
              {loadError}
            </p>
          )}

          {!loading && !loadError && agents.length === 0 && (
            <p className="empty-state">Aucun compte agent enregistré.</p>
          )}

          {!loading && !loadError && agents.length > 0 && (
            <div className="table-wrapper">
              <table className="salles-table">
                <thead>
                  <tr>
                    <th>Nom</th>
                    <th>Prénom</th>
                    <th>Email</th>
                    <th>Rôle</th>
                  </tr>
                </thead>
                <tbody>
                  {agents.map((agent) => (
                    <tr key={agent.id}>
                      <td>{agent.nom}</td>
                      <td>{agent.prenom}</td>
                      <td>{agent.email}</td>
                      <td>
                        <span
                          className={
                            agent.role === "AGENT_SUIVI"
                              ? "status-badge role-badge-suivi"
                              : "status-badge role-badge-paiement"
                          }
                        >
                          {agent.roleLabel}
                        </span>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </section>
      </div>
    </>
  );
}
