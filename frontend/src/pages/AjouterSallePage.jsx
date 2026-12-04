import { useEffect, useState } from "react";
import { useNavigate } from "react-router-dom";
import apiClient from "../api/client";
import Navbar from "../components/Navbar";

// Valeurs initiales du formulaire. "equipements" contient les libellés cochés.
const FORMULAIRE_VIDE = { nom: "", type: "", capacite: "", equipements: [] };

const NOM_LONGUEUR_MAX = 100;

/**
 * Validation côté navigateur (retour immédiat pour le gérant).
 * Les messages sont identiques à ceux du backend (SalleValidator.java),
 * qui reste la vraie protection : un appel direct à l'API est validé là-bas.
 * Renvoie un objet { champ: message } (vide si tout est correct).
 */
function validerFormulaire(form) {
  const erreurs = {};

  const nom = form.nom.trim();
  if (!nom) {
    erreurs.nom = "Le nom de la salle est obligatoire";
  } else if (nom.length > NOM_LONGUEUR_MAX) {
    erreurs.nom = `Le nom ne doit pas dépasser ${NOM_LONGUEUR_MAX} caractères`;
  }

  if (!form.type) {
    erreurs.type = "Le type de salle est obligatoire";
  }

  // L'input type="number" donne une chaîne ("" si vide ou si le texte n'est pas un nombre)
  const capaciteTexte = String(form.capacite).trim();
  const capacite = Number(capaciteTexte);
  if (capaciteTexte === "") {
    erreurs.capacite = "La capacité est obligatoire";
  } else if (!Number.isInteger(capacite)) {
    erreurs.capacite = "La capacité doit être un nombre entier";
  } else if (capacite < 1) {
    erreurs.capacite = "La capacité doit être un entier strictement positif";
  }

  return erreurs;
}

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

    const erreursLocales = validerFormulaire(form);
    if (Object.keys(erreursLocales).length > 0) {
      // On affiche les erreurs sans toucher à "form" : les valeurs saisies restent affichées
      setErreursChamps(erreursLocales);
      return;
    }

    setErreursChamps({});
    setEnvoiEnCours(true);

    try {
      const { data: salleCreee } = await apiClient.post("/salles", {
        nom: form.nom.trim(),
        type: form.type,
        capacite: Number(form.capacite),
        // On garde l'ordre d'affichage du référentiel, quel que soit l'ordre des clics
        equipements: referentiel.equipements.filter((eq) => form.equipements.includes(eq)),
      });
      // Le message de succès est transmis à la page liste, qui l'affiche (même mécanisme que la modification)
      navigate("/salles", {
        state: { successMessage: `Salle « ${salleCreee.nom} » ajoutée avec succès` },
      });
    } catch (err) {
      const status = err.response?.status;
      const data = err.response?.data;

      if (!err.response) {
        // Pas de réponse du tout : backend arrêté ou réseau coupé
        setErreurServeur("Impossible de contacter le serveur. Vérifiez votre connexion puis réessayez.");
      } else if (status === 400 && data?.fields) {
        // Erreurs de validation : un message sous chaque champ concerné
        setErreursChamps(data.fields);
      } else if (status === 409) {
        // Nom déjà utilisé : c'est le champ Nom qu'il faut corriger
        setErreursChamps({ nom: data?.error || "Une salle porte déjà ce nom" });
      } else if (status === 403) {
        setErreurServeur("Accès refusé : seul le gérant peut ajouter une salle.");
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
          {/*
            Les messages d'erreur sont placés HORS du <label> : sinon ils feraient partie du nom
            du champ lu par les lecteurs d'écran. aria-describedby relie le champ à son message.
          */}
          <div className="form-field">
            <label htmlFor="salle-nom">Nom</label>
            <input
              id="salle-nom"
              type="text"
              value={form.nom}
              aria-invalid={Boolean(erreursChamps.nom)}
              aria-describedby={erreursChamps.nom ? "salle-nom-erreur" : undefined}
              onChange={(e) => setForm({ ...form, nom: e.target.value })}
            />
            {erreursChamps.nom && (
              <span id="salle-nom-erreur" className="error">
                {erreursChamps.nom}
              </span>
            )}
          </div>

          <div className="form-field">
            <label htmlFor="salle-type">Type</label>
            <select
              id="salle-type"
              value={form.type}
              aria-invalid={Boolean(erreursChamps.type)}
              aria-describedby={erreursChamps.type ? "salle-type-erreur" : undefined}
              onChange={(e) => setForm({ ...form, type: e.target.value })}
            >
              <option value="">-- Choisir un type --</option>
              {referentiel.types.map((type) => (
                <option key={type.code} value={type.code}>
                  {type.libelle}
                </option>
              ))}
            </select>
            {erreursChamps.type && (
              <span id="salle-type-erreur" className="error">
                {erreursChamps.type}
              </span>
            )}
          </div>

          <div className="form-field">
            <label htmlFor="salle-capacite">Capacité</label>
            <input
              id="salle-capacite"
              type="number"
              min="1"
              step="1"
              value={form.capacite}
              aria-invalid={Boolean(erreursChamps.capacite)}
              aria-describedby={erreursChamps.capacite ? "salle-capacite-erreur" : undefined}
              onChange={(e) => setForm({ ...form, capacite: e.target.value })}
            />
            {erreursChamps.capacite && (
              <span id="salle-capacite-erreur" className="error">
                {erreursChamps.capacite}
              </span>
            )}
          </div>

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
