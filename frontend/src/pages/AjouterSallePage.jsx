import { useEffect, useState } from "react";
import { useNavigate } from "react-router-dom";
import apiClient from "../api/client";
import Navbar from "../components/Navbar";

// Valeurs initiales du formulaire. "equipements" contient les libellés cochés.
const FORMULAIRE_VIDE = { nom: "", type: "", capacite: "", equipements: [] };

/**
 * US3.1 — Formulaire « Ajouter une salle » (réservé au gérant).
 * Les types et équipements possibles viennent du backend (GET /salles/referentiel) :
 * ils ne sont donc définis qu'à un seul endroit (les enums Java).
 */
export default function AjouterSallePage() {
  const navigate = useNavigate();

  const [referentiel, setReferentiel] = useState({ types: [], equipements: [] });
  const [chargement, setChargement] = useState(true);
  const [erreurChargement, setErreurChargement] = useState("");

  // Important : en cas d'erreur on ne réinitialise JAMAIS "form",
  // pour que le gérant n'ait pas à tout ressaisir.
  const [form, setForm] = useState(FORMULAIRE_VIDE);
  const [erreursChamps, setErreursChamps] = useState({});
  const [erreurServeur, setErreurServeur] = useState("");
  const [envoiEnCours, setEnvoiEnCours] = useState(false);

  useEffect(() => {
    let annule = false;

    apiClient
      .get("/salles/referentiel")
      .then(({ data }) => {
        if (!annule) {
          setReferentiel(data);
        }
      })
      .catch(() => {
        if (!annule) {
          setErreurChargement("Impossible de charger les types et équipements de salle.");
        }
      })
      .finally(() => {
        if (!annule) {
          setChargement(false);
        }
      });

    // Évite de modifier l'état si la page est quittée avant la réponse
    return () => {
      annule = true;
    };
  }, []);

  const basculerEquipement = (libelle) => {
    setForm((actuel) => ({
      ...actuel,
      equipements: actuel.equipements.includes(libelle)
        ? actuel.equipements.filter((e) => e !== libelle)
        : [...actuel.equipements, libelle],
    }));
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setErreurServeur("");
    setErreursChamps({});
    setEnvoiEnCours(true);

    try {
      await apiClient.post("/salles", {
        nom: form.nom.trim(),
        type: form.type,
        capacite: Number(form.capacite),
        // On garde l'ordre d'affichage du référentiel, quel que soit l'ordre des clics
        equipements: referentiel.equipements.filter((eq) => form.equipements.includes(eq)),
      });
      navigate("/salles");
    } catch (err) {
      const status = err.response?.status;
      const data = err.response?.data;
      if (status === 400 && data?.fields) {
        setErreursChamps(data.fields);
      } else {
        setErreurServeur(data?.error || "Erreur lors de l'ajout de la salle.");
      }
    } finally {
      setEnvoiEnCours(false);
    }
  };

  if (chargement) {
    return (
      <>
        <Navbar />
        <div className="page">
          <p>Chargement du formulaire...</p>
        </div>
      </>
    );
  }

  if (erreurChargement) {
    return (
      <>
        <Navbar />
        <div className="page">
          <p className="error" role="alert">
            {erreurChargement}
          </p>
        </div>
      </>
    );
  }

  return (
    <>
      <Navbar />
      <div className="page">
        <h1>Ajouter une salle</h1>

        {erreurServeur && (
          <p className="error" role="alert">
            {erreurServeur}
          </p>
        )}

        {/* noValidate : on affiche nos propres messages au lieu des bulles du navigateur */}
        <form onSubmit={handleSubmit} className="profile-form" noValidate>
          <label>
            Nom
            <input
              type="text"
              value={form.nom}
              onChange={(e) => setForm({ ...form, nom: e.target.value })}
            />
            {erreursChamps.nom && <span className="error">{erreursChamps.nom}</span>}
          </label>

          <label>
            Type
            <select value={form.type} onChange={(e) => setForm({ ...form, type: e.target.value })}>
              <option value="">-- Choisir un type --</option>
              {referentiel.types.map((type) => (
                <option key={type.code} value={type.code}>
                  {type.libelle}
                </option>
              ))}
            </select>
            {erreursChamps.type && <span className="error">{erreursChamps.type}</span>}
          </label>

          <label>
            Capacité
            <input
              type="number"
              min="1"
              step="1"
              value={form.capacite}
              onChange={(e) => setForm({ ...form, capacite: e.target.value })}
            />
            {erreursChamps.capacite && <span className="error">{erreursChamps.capacite}</span>}
          </label>

          <fieldset className="equipements-fieldset">
            <legend>Équipements</legend>
            {referentiel.equipements.map((libelle) => (
              <label key={libelle} className="checkbox-field">
                <input
                  type="checkbox"
                  checked={form.equipements.includes(libelle)}
                  onChange={() => basculerEquipement(libelle)}
                />
                <span>{libelle}</span>
              </label>
            ))}
            {erreursChamps.equipements && (
              <span className="error">{erreursChamps.equipements}</span>
            )}
          </fieldset>

          <div className="form-actions">
            <button type="submit" disabled={envoiEnCours}>
              {envoiEnCours ? "Enregistrement..." : "Ajouter"}
            </button>
            <button
              type="button"
              className="btn-secondary"
              disabled={envoiEnCours}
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
