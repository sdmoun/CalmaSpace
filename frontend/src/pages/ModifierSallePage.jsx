import { useEffect, useState } from "react";
import { Link, useNavigate, useParams } from "react-router-dom";
import apiClient from "../api/client";
import Navbar from "../components/Navbar";

const TYPES_SALLE = [
  { value: "BOX_INDIVIDUEL", label: "Box individuel" },
  { value: "SALLE_DE_GROUPE", label: "Salle de groupe" },
  { value: "SALLE_DE_REUNION", label: "Salle de réunion" },
  { value: "SALLE_DE_FORMATION", label: "Salle de formation" },
];

export default function ModifierSallePage() {
  const { id } = useParams();
  const navigate = useNavigate();

  const [form, setForm] = useState({
    nom: "",
    type: "BOX_INDIVIDUEL",
    capacite: "",
    equipementsTexte: "",
    active: true,
  });
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState("");
  const [fieldErrors, setFieldErrors] = useState({});
  const [serverError, setServerError] = useState("");
  const [saving, setSaving] = useState(false);

  useEffect(() => {
    let cancelled = false;

    // Charge les informations actuelles de la salle pour pré-remplir le formulaire
    apiClient
      .get(`/salles/${id}`)
      .then(({ data }) => {
        if (cancelled) {
          return;
        }
        const matchedType = TYPES_SALLE.find(
          (item) => item.label === data.type || item.value === data.type
        );
        setForm({
          nom: data.nom || "",
          type: matchedType ? matchedType.value : "BOX_INDIVIDUEL",
          capacite: String(data.capacite ?? ""),
          equipementsTexte: Array.isArray(data.equipements)
            ? data.equipements.join(", ")
            : "",
          active: Boolean(data.active),
        });
      })
      .catch((err) => {
        if (cancelled) {
          return;
        }
        if (err.response?.status === 404) {
          setLoadError("Salle introuvable.");
        } else {
          setLoadError(
            err.response?.data?.error ||
              err.response?.data?.message ||
              "Impossible de charger cette salle."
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
  }, [id]);

  const validateClient = () => {
    const errors = {};
    const nomNettoye = form.nom.trim();
    if (!nomNettoye) {
      errors.nom = "Le nom de la salle est obligatoire";
    } else if (nomNettoye.length > 100) {
      errors.nom = "Le nom ne doit pas dépasser 100 caractères";
    }

    if (!form.type) {
      errors.type = "Le type de salle est obligatoire";
    }

    const capaciteNum = Number(form.capacite);
    if (
      form.capacite === "" ||
      Number.isNaN(capaciteNum) ||
      !Number.isInteger(capaciteNum) ||
      capaciteNum < 1
    ) {
      errors.capacite = "La capacité doit être supérieure à 0";
    }

    return errors;
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setServerError("");

    const clientErrors = validateClient();
    if (Object.keys(clientErrors).length > 0) {
      setFieldErrors(clientErrors);
      return;
    }

    setFieldErrors({});
    setSaving(true);

    // Découpe la saisie par virgules en supprimant les espaces superflus, valeurs vides et doublons
    const equipements = Array.from(
      new Set(
        form.equipementsTexte
          .split(",")
          .map((item) => item.trim())
          .filter(Boolean)
      )
    );

    try {
      await apiClient.put(`/salles/${id}`, {
        nom: form.nom.trim(),
        type: form.type,
        capacite: Number(form.capacite),
        equipements,
        active: form.active,
      });

      navigate("/salles", {
        replace: true,
        state: { successMessage: "Salle modifiée avec succès" },
      });
    } catch (err) {
      if (err.response?.status === 400 && err.response.data?.fields) {
        setFieldErrors(err.response.data.fields);
      } else {
        setServerError(
          err.response?.data?.error ||
            err.response?.data?.message ||
            "Erreur lors de la modification de la salle."
        );
      }
    } finally {
      setSaving(false);
    }
  };

  if (loading) {
    return (
      <>
        <Navbar />
        <div className="page">
          <p>Chargement de la salle...</p>
        </div>
      </>
    );
  }

  if (loadError) {
    return (
      <>
        <Navbar />
        <div className="page">
          <div className="not-found-box">
            <h1>Salle introuvable</h1>
            <p className="error" role="alert">
              {loadError}
            </p>
            <Link to="/salles">Retour à la liste des salles</Link>
          </div>
        </div>
      </>
    );
  }

  return (
    <>
      <Navbar />
      <div className="page">
        <h1>Modifier la salle</h1>

        {serverError && (
          <p className="error" role="alert">
            {serverError}
          </p>
        )}

        <form onSubmit={handleSubmit} className="profile-form" noValidate>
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
            Type
            <select
              value={form.type}
              onChange={(e) => setForm({ ...form, type: e.target.value })}
            >
              {TYPES_SALLE.map((typeOption) => (
                <option key={typeOption.value} value={typeOption.value}>
                  {typeOption.label}
                </option>
              ))}
            </select>
            {fieldErrors.type && <span className="error">{fieldErrors.type}</span>}
          </label>

          <label>
            Capacité
            <input
              type="number"
              min="1"
              value={form.capacite}
              onChange={(e) => setForm({ ...form, capacite: e.target.value })}
            />
            {fieldErrors.capacite && (
              <span className="error">{fieldErrors.capacite}</span>
            )}
          </label>

          <label>
            Équipements (séparés par des virgules)
            <input
              type="text"
              placeholder="Ex : Écran, Vidéoprojecteur, Tableau blanc"
              value={form.equipementsTexte}
              onChange={(e) =>
                setForm({ ...form, equipementsTexte: e.target.value })
              }
            />
          </label>

          <label className="checkbox-field">
            <input
              type="checkbox"
              checked={form.active}
              onChange={(e) => setForm({ ...form, active: e.target.checked })}
            />
            <span>
              Statut : {form.active ? "Active" : "Désactivée"}
            </span>
          </label>

          <div className="form-actions">
            <button type="submit" disabled={saving}>
              {saving ? "Enregistrement..." : "Enregistrer"}
            </button>
            <button
              type="button"
              className="btn-secondary"
              disabled={saving}
              onClick={() => navigate("/salles")}
            >
              Annuler
            </button>
          </div>
        </form>
      </div>
    </>
  );
}
