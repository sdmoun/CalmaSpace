import { useEffect, useState } from "react";
import apiClient from "../api/client";

// Date du jour au format AAAA-MM-JJ (fuseau local, pas UTC), pour empêcher le client de choisir
// une date passée dans le sélecteur (le serveur refuse de toute façon une date ou une heure
// déjà passée : ceci n'est qu'un confort d'affichage).
function aujourdHui() {
  const d = new Date();
  const mois = String(d.getMonth() + 1).padStart(2, "0");
  const jour = String(d.getDate()).padStart(2, "0");
  return `${d.getFullYear()}-${mois}-${jour}`;
}

const NATURES = [
  { value: "REVISION_PERSONNELLE", label: "Révision personnelle" },
  { value: "TACHE_PERSONNELLE", label: "Tâche personnelle" },
  { value: "REUNION", label: "Réunion" },
  { value: "FORMATION_GROUPE", label: "Formation de groupe" },
];

// Types de salle acceptés pour chaque type de réservation.
// Copie du tableau de ReservationValidator (backend) : ici, c'est seulement pour n'afficher que
// les choix possibles. La vraie règle reste appliquée par le serveur, qui refuse le reste.
const SALLES_PAR_NATURE = {
  REVISION_PERSONNELLE: ["BOX_INDIVIDUEL", "SALLE_DE_GROUPE"],
  TACHE_PERSONNELLE: ["BOX_INDIVIDUEL", "SALLE_DE_GROUPE"],
  REUNION: ["SALLE_DE_GROUPE", "SALLE_DE_REUNION"],
  FORMATION_GROUPE: ["SALLE_DE_GROUPE", "SALLE_DE_FORMATION"],
};

// L'API des salles renvoie le libellé (« Salle de réunion ») : on le convertit en code.
const CODE_PAR_LIBELLE_TYPE = {
  "Box individuel": "BOX_INDIVIDUEL",
  "Salle de groupe": "SALLE_DE_GROUPE",
  "Salle de réunion": "SALLE_DE_REUNION",
  "Salle de formation": "SALLE_DE_FORMATION",
};

// Types de réservation proposés pour une salle. Type inconnu (ex. mode agent) -> tous.
export function naturesPourTypeSalle(typeSalle) {
  const code = CODE_PAR_LIBELLE_TYPE[typeSalle] || typeSalle;
  const possibles = NATURES.filter((item) => SALLES_PAR_NATURE[item.value].includes(code));
  return possibles.length > 0 ? possibles : NATURES;
}

// Même message que le backend (US5.4 CA3)
const MESSAGE_NOMBRE_PERSONNES =
  "Le nombre de participants doit être un entier supérieur ou égal à 1.";

// Un champ <input type="number"> renvoie une chaîne : "2.5", "" ou "0" doivent être refusés.
function estEntierPositif(valeur) {
  if (String(valeur).trim() === "") return false;
  const nombre = Number(valeur);
  return Number.isInteger(nombre) && nombre >= 1;
}

function formatDate(dateStr) {
  if (!dateStr) return "-";
  const [year, month, day] = dateStr.split("-");
  if (!year || !month || !day) return dateStr;
  return `${day}/${month}/${year}`;
}

function formatTime(timeStr) {
  if (!timeStr) return "-";
  return timeStr.slice(0, 5);
}

// US6.2 : 90 -> « 1 h 30 », 120 -> « 2 h », 45 -> « 45 min »
export function formatDuree(minutes) {
  const heures = Math.floor(minutes / 60);
  const reste = minutes % 60;
  if (heures === 0) return `${reste} min`;
  return reste === 0 ? `${heures} h` : `${heures} h ${String(reste).padStart(2, "0")}`;
}

// Montant en dinars : jusqu'à 3 décimales (millimes), ex. 45 -> « 45 DT », 3.333 -> « 3,333 DT »
export function formatMontant(montant) {
  return `${Number(montant).toLocaleString("fr-TN", { maximumFractionDigits: 3 })} DT`;
}

/**
 * Formulaire de réservation, utilisé de 3 façons :
 * - client, page d'une salle : <ReservationForm salleId={..} typeSalle={..} />
 * - agent de suivi : <ReservationForm isAgentMode />
 * - modification par le client (US5.9) : <ReservationForm reservation={..} salles={[..]} onCancel={..} />
 *   -> champs pré-remplis, liste des salles, envoi en PUT au lieu de POST.
 * - modification par l'agent (US5.10) : la même chose avec isAgentMode
 *   -> email du client pré-rempli, PUT sur /suivi/reservations/{id}.
 */
export default function ReservationForm({
  salleId: initialSalleId = "",
  typeSalle = "",
  isAgentMode = false,
  reservation = null,
  salles = null,
  onSuccess,
  onCancel,
}) {
  const enModification = Boolean(reservation);

  const [clientEmail, setClientEmail] = useState(reservation?.clientEmail ?? "");
  const [salleId, setSalleId] = useState(
    String(reservation?.salleId ?? initialSalleId ?? "")
  );

  // Type de la salle choisie : pris dans la liste des salles si on l'a, sinon dans la prop typeSalle
  const typeDeLaSalle = (id) => salles?.find((s) => String(s.id) === String(id))?.type ?? typeSalle;
  const naturesPossibles = naturesPourTypeSalle(typeDeLaSalle(salleId));

  const [date, setDate] = useState(reservation?.date ?? "");
  const [heureDebut, setHeureDebut] = useState(reservation ? formatTime(reservation.heureDebut) : "09:00");
  const [heureFin, setHeureFin] = useState(reservation ? formatTime(reservation.heureFin) : "11:00");
  const [nombrePersonnes, setNombrePersonnes] = useState(reservation?.nombrePersonnes ?? 1);
  // En modification : la nature actuelle. Sinon : le premier type possible pour cette salle
  // (ex. « Réunion » dans une salle de réunion).
  const [nature, setNature] = useState(reservation?.nature ?? naturesPossibles[0].value);

  // Nature réellement utilisée : TOUJOURS une des natures proposées pour la salle choisie.
  // Sans ça, une ancienne réservation (ex. « Formation de groupe » dans une salle de réunion,
  // créée avant la règle sur le type de salle) gardait sa nature en mémoire : la liste affichait
  // « Réunion » mais le formulaire envoyait « Formation de groupe », refusée par le serveur.
  const natureEstPossible = (valeur) => naturesPossibles.some((item) => item.value === valeur);
  const natureEffective = natureEstPossible(nature) ? nature : naturesPossibles[0].value;
  // Modification : la nature d'origine n'est plus possible dans cette salle -> on prévient le client
  const natureOrigineRemplacee = enModification && reservation.nature && !natureEstPossible(reservation.nature)
    ? NATURES.find((item) => item.value === reservation.nature)?.label ?? reservation.nature
    : null;

  // Quand le client change de salle, on garde la nature si elle reste possible, sinon on prend la première
  const changerDeSalle = (nouvelId) => {
    setSalleId(nouvelId);
    const possibles = naturesPourTypeSalle(typeDeLaSalle(nouvelId));
    // On part de la nature affichée (natureEffective), pas d'une ancienne valeur impossible
    setNature(possibles.some((item) => item.value === natureEffective) ? natureEffective : possibles[0].value);
  };
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState("");
  const [recap, setRecap] = useState(null);

  // ---------- US6.2 : prix estimé avant de confirmer ----------
  // Seulement pour le client : la route d'estimation lui est réservée.
  const afficherPrix = !isAgentMode;
  const creneauValide = Boolean(heureDebut && heureFin && heureFin > heureDebut);
  // « Clé » de la demande de prix : l'estimation reçue n'est affichée que si elle correspond
  // encore à la salle et aux horaires saisis (évite d'afficher un ancien prix).
  const cleEstimation = `${salleId}|${heureDebut}|${heureFin}`;
  const [estimation, setEstimation] = useState(null); // { cle, data } ou { cle, erreur }

  useEffect(() => {
    if (!afficherPrix || !salleId || !creneauValide) return undefined;
    let annule = false;
    // On attend 300 ms sans changement avant d'appeler le serveur (pas un appel par touche tapée)
    const minuteur = setTimeout(() => {
      apiClient
        .get("/reservations/estimation-prix", { params: { salleId, heureDebut, heureFin } })
        .then(({ data }) => {
          if (!annule) setEstimation({ cle: cleEstimation, data });
        })
        .catch((err) => {
          if (!annule) {
            setEstimation({
              cle: cleEstimation,
              erreur: err.response?.data?.error || "Impossible de calculer le prix pour le moment.",
            });
          }
        });
    }, 300);
    return () => {
      annule = true;
      clearTimeout(minuteur);
    };
  }, [afficherPrix, salleId, heureDebut, heureFin, creneauValide, cleEstimation]);

  // Ce qu'on affiche dans l'encadré du prix (CA5 : jamais de faux « 0 DT »)
  let contenuPrix = null;
  if (!salleId) {
    contenuPrix = <p className="subtitle">Choisissez une salle pour voir le prix.</p>;
  } else if (!creneauValide) {
    contenuPrix = (
      <p className="subtitle">Choisissez une heure de fin après l&apos;heure de début pour voir le prix.</p>
    );
  } else if (estimation?.cle !== cleEstimation) {
    contenuPrix = <p className="subtitle">Calcul du prix...</p>;
  } else if (estimation.erreur) {
    contenuPrix = <p className="error">{estimation.erreur}</p>;
  } else {
    const { prix, dureeMinutes, tarifHoraire, tarifJournalier, plafondJournalierApplique } = estimation.data;
    contenuPrix = (
      <>
        <p>
          <strong>Prix estimé : {formatMontant(prix)}</strong>
        </p>
        {/* CA3 : détail du calcul */}
        <p className="subtitle">
          {formatDuree(dureeMinutes)} × {formatMontant(tarifHoraire)}/h
          {plafondJournalierApplique
            ? `, plafonné au tarif journalier de ${formatMontant(tarifJournalier)}`
            : ` = ${formatMontant(prix)}`}
        </p>
      </>
    );
  }

  const handleSubmit = async (event) => {
    event.preventDefault();
    setError("");
    setRecap(null);

    if (!natureEffective) {
      setError("La nature de la réservation est obligatoire.");
      return;
    }

    // Contrôles préventifs côté formulaire (ne remplacent pas la validation serveur)
    if (!estEntierPositif(nombrePersonnes)) {
      setError(MESSAGE_NOMBRE_PERSONNES);
      return;
    }

    if (heureDebut && heureFin && heureFin <= heureDebut) {
      setError("L'heure de fin doit être postérieure à l'heure de début.");
      return;
    }

    setSubmitting(true);
    try {
      const endpoint = isAgentMode ? "/suivi/reservations" : "/reservations";
      const payload = {
        ...(isAgentMode ? { clientEmail } : {}),
        salleId: Number(salleId),
        date,
        heureDebut,
        heureFin,
        nombrePersonnes: Number(nombrePersonnes),
        nature: natureEffective,
      };
      // Modification (US5.9 client / US5.10 agent) : PUT sur la réservation existante ; sinon création : POST
      const { data } = enModification
        ? await apiClient.put(`${endpoint}/${reservation.id}`, payload)
        : await apiClient.post(endpoint, payload);
      setRecap(data);
      if (onSuccess) onSuccess(data);
    } catch (err) {
      const fieldErrors = err.response?.data?.fields;
      const firstFieldError = fieldErrors ? Object.values(fieldErrors)[0] : "";
      setError(
        firstFieldError ||
        err.response?.data?.error ||
        "Impossible d'enregistrer la réservation."
      );
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <form className="profile-form" onSubmit={handleSubmit}>
      <h2>
        {enModification
          ? "Modifier la réservation"
          : isAgentMode ? "Saisir une réservation" : "Réserver cette salle"}
      </h2>

      {error && <p className="error" role="alert">{error}</p>}

      {recap && (
        <section className="not-found-box" role="status" aria-label="Récapitulatif de la réservation">
          {/* Bandeau vert de succès (classe .success dans index.css) */}
          <p className="success">
            <span aria-hidden="true">✓ </span>
            {enModification
              ? isAgentMode
                ? `La réservation de ${clientEmail} a bien été modifiée.`
                : "Votre réservation a bien été modifiée."
              : isAgentMode
                ? `La réservation a bien été enregistrée pour ${clientEmail}.`
                : "Votre réservation a bien été enregistrée."}
          </p>
          <ul>
            <li><strong>Salle :</strong> {recap.salleNom}</li>
            <li><strong>Date :</strong> {formatDate(recap.date)}</li>
            <li><strong>Créneau :</strong> {formatTime(recap.heureDebut)} - {formatTime(recap.heureFin)}</li>
            <li><strong>Nature :</strong> {recap.libelleNature || recap.nature}</li>
            <li><strong>Participants :</strong> {recap.nombrePersonnes}</li>
            <li><strong>Prix :</strong> {Number(recap.prix ?? 0).toLocaleString("fr-TN")} DT</li>
          </ul>
        </section>
      )}

      {isAgentMode && (
        <label>
          Email du client
          <input
            type="email"
            required
            value={clientEmail}
            onChange={(e) => setClientEmail(e.target.value)}
            placeholder="client@calmaspace.com"
          />
        </label>
      )}

      {salles && (
        <label>
          Salle
          <select required value={salleId} onChange={(e) => changerDeSalle(e.target.value)}>
            {/* Saisie d'une nouvelle réservation : aucune salle choisie au départ */}
            {!salleId && <option value="" disabled>-- Choisir une salle --</option>}
            {salles.map((s) => (
              <option key={s.id} value={String(s.id)}>
                {s.nom} ({s.type}, {s.capacite} pers.)
              </option>
            ))}
          </select>
        </label>
      )}

      {!salles && !initialSalleId && (
        <label>
          Identifiant de la salle
          <input
            type="number"
            min="1"
            required
            value={salleId}
            onChange={(e) => setSalleId(e.target.value)}
          />
        </label>
      )}

      <div className="search-grid">
        <label>
          Date
          <input
            type="date"
            required
            min={!isAgentMode ? aujourdHui() : undefined}
            value={date}
            onChange={(e) => setDate(e.target.value)}
          />
        </label>
        <label>
          Heure de début
          <input
            type="time"
            required
            value={heureDebut}
            onChange={(e) => setHeureDebut(e.target.value)}
          />
        </label>
        <label>
          Heure de fin
          <input
            type="time"
            required
            value={heureFin}
            onChange={(e) => setHeureFin(e.target.value)}
          />
        </label>
        <label>
          Nombre de participants
          <input
            type="number"
            min="1"
            step="1"
            required
            value={nombrePersonnes}
            onChange={(e) => setNombrePersonnes(e.target.value)}
          />
        </label>
      </div>

      <label>
        Nature de la réservation
        <select required value={natureEffective} onChange={(e) => setNature(e.target.value)}>
          {naturesPossibles.map((item) => (
            <option key={item.value} value={item.value}>{item.label}</option>
          ))}
        </select>
      </label>
      {natureOrigineRemplacee && (
        <p className="subtitle" role="note">
          La nature d&apos;origine « {natureOrigineRemplacee} » n&apos;est pas possible dans cette salle :
          « {naturesPossibles.find((item) => item.value === natureEffective)?.label} » est sélectionnée à la place.
        </p>
      )}

      {afficherPrix && (
        <section className="not-found-box" aria-label="Prix estimé" aria-live="polite">
          {contenuPrix}
        </section>
      )}

      <div className="form-actions">
        <button type="submit" disabled={submitting}>
          {submitting
            ? "Enregistrement..."
            : enModification ? "Enregistrer les modifications" : "Confirmer la réservation"}
        </button>
        {onCancel && (
          <button type="button" className="btn-secondary" disabled={submitting} onClick={onCancel}>
            {recap ? "Fermer" : "Annuler"}
          </button>
        )}
      </div>
    </form>
  );
}
