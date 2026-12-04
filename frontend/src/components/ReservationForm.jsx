import { useState } from "react";
import apiClient from "../api/client";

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

export default function ReservationForm({
  salleId: initialSalleId = "",
  typeSalle = "",
  isAgentMode = false,
  onSuccess,
}) {
  const naturesPossibles = naturesPourTypeSalle(typeSalle);
  const [clientEmail, setClientEmail] = useState("");
  const [salleId, setSalleId] = useState(initialSalleId ? String(initialSalleId) : "");
  const [date, setDate] = useState("");
  const [heureDebut, setHeureDebut] = useState("09:00");
  const [heureFin, setHeureFin] = useState("11:00");
  const [nombrePersonnes, setNombrePersonnes] = useState(1);
  // Présélectionne le premier type possible pour cette salle (ex. « Réunion » dans une salle de réunion)
  const [nature, setNature] = useState(naturesPossibles[0].value);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState("");
  const [recap, setRecap] = useState(null);

  const handleSubmit = async (event) => {
    event.preventDefault();
    setError("");
    setRecap(null);

    if (!nature) {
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
        nature,
      };
      const { data } = await apiClient.post(endpoint, payload);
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
      <h2>{isAgentMode ? "Saisir une réservation" : "Réserver cette salle"}</h2>

      {error && <p className="error" role="alert">{error}</p>}

      {recap && (
        <section className="not-found-box" role="status" aria-label="Récapitulatif de la réservation">
          {/* Bandeau vert de succès (classe .success dans index.css) */}
          <p className="success">
            <span aria-hidden="true">✓ </span>
            {isAgentMode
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

      {!initialSalleId && (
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
        <select required value={nature} onChange={(e) => setNature(e.target.value)}>
          {naturesPossibles.map((item) => (
            <option key={item.value} value={item.value}>{item.label}</option>
          ))}
        </select>
      </label>

      <div className="form-actions">
        <button type="submit" disabled={submitting}>
          {submitting ? "Enregistrement..." : "Confirmer la réservation"}
        </button>
      </div>
    </form>
  );
}
