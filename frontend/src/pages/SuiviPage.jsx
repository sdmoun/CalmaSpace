import { useCallback, useEffect, useState } from "react";
import apiClient from "../api/client";
import Navbar from "../components/Navbar";
import ReservationForm, { formatMontant } from "../components/ReservationForm";
import { estModifiable } from "../utils/reservations";

// Date du jour au format AAAA-MM-JJ (fuseau local, pas UTC) pour le champ <input type="date">
function aujourdHui() {
  const d = new Date();
  const mois = String(d.getMonth() + 1).padStart(2, "0");
  const jour = String(d.getDate()).padStart(2, "0");
  return `${d.getFullYear()}-${mois}-${jour}`;
}

function formatTime(timeStr) {
  if (!timeStr) return "-";
  return timeStr.slice(0, 5);
}

// US6.1 CA4 : tarif figé à la création/modification, ex. « 10 DT/h – 60 DT/jour ».
// Null pour les réservations antérieures à cette règle (jamais recalculé).
function formatTarifApplique(tarifHoraireApplique, tarifJournalierApplique) {
  if (tarifHoraireApplique == null || tarifJournalierApplique == null) return "-";
  return `${formatMontant(tarifHoraireApplique)}/h – ${formatMontant(tarifJournalierApplique)}/jour`;
}

/**
 * Suivi des réservations : saisie par l'agent + planning d'une journée (US5.4 CA4 :
 * le nombre de participants de chaque réservation est visible dans le planning).
 * US5.10 : bouton « Modifier » sur chaque réservation du planning.
 */
export default function SuiviPage() {
  const [date, setDate] = useState(aujourdHui());
  const [salleIdFiltre, setSalleIdFiltre] = useState("");
  const [statutPaiement, setStatutPaiement] = useState("");
  const [reservations, setReservations] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  // US5.10 : réservation en cours de modification (null = aucun formulaire de modification ouvert)
  const [enModification, setEnModification] = useState(null);
  const [salles, setSalles] = useState(null);
  const [erreurSalles, setErreurSalles] = useState("");

  // Les setState sont faits dans les callbacks de la promesse (pas directement dans l'effet)
  const chargerPlanning = useCallback(() => {
    const params = { date };
    if (salleIdFiltre) params.salleId = salleIdFiltre;
    if (statutPaiement === "PAYEE") params.payee = true;
    if (statutPaiement === "NON_PAYEE") params.payee = false;

    apiClient
      .get("/suivi/reservations", { params })
      .then(({ data }) => {
        setReservations(Array.isArray(data) ? data : []);
        setError("");
      })
      .catch((err) => {
        setReservations([]);
        setError(err.response?.data?.error || "Impossible de charger le planning.");
      })
      .finally(() => setLoading(false));
  }, [date, salleIdFiltre, statutPaiement]);

  useEffect(() => {
    chargerPlanning();
  }, [chargerPlanning]);

  // Liste des salles actives (nom + type) : pour choisir la salle par son nom, pas par son identifiant,
  // à la saisie comme à la modification. Chargée une seule fois.
  useEffect(() => {
    apiClient.get("/salles/actives")
      .then(({ data }) => setSalles(Array.isArray(data) ? data : []))
      .catch(() => setErreurSalles("Impossible de charger la liste des salles."));
  }, []);

  const ouvrirModification = (reservation) => setEnModification(reservation);

  return (
    <>
      <Navbar />
      <main className="page page-wide">
        <h1>Suivi des réservations</h1>
        {/* Après une saisie réussie, on recharge le planning pour voir la nouvelle réservation */}
        {erreurSalles ? (
          <p className="error" role="alert">{erreurSalles}</p>
        ) : !salles ? (
          <p>Chargement des salles...</p>
        ) : (
          <ReservationForm isAgentMode salles={salles} onSuccess={chargerPlanning} />
        )}

        {enModification && (
          <section style={{ marginTop: "1.5rem" }}>
            {salles && (
              // key : un nouveau formulaire (pré-rempli) pour chaque réservation modifiée
              <ReservationForm
                key={enModification.id}
                isAgentMode
                reservation={enModification}
                salles={salles}
                onSuccess={chargerPlanning}
                onCancel={() => setEnModification(null)}
              />
            )}
          </section>
        )}

        <section style={{ marginTop: "1.5rem" }}>
          <h2>Planning du jour</h2>
          <label>
            Date du planning
            <input
              type="date"
              value={date}
              onChange={(e) => {
                setLoading(true);
                setDate(e.target.value);
              }}
            />
          </label>

          <div className="agent-form-grid">
            <label>
              Filtrer par salle
              <select
                value={salleIdFiltre}
                onChange={(event) => {
                  setLoading(true);
                  setSalleIdFiltre(event.target.value);
                }}
              >
                <option value="">Toutes les salles</option>
                {(salles || []).map((salle) => (
                  <option key={salle.id} value={salle.id}>{salle.nom}</option>
                ))}
              </select>
            </label>
            <label>
              Filtrer par paiement
              <select
                value={statutPaiement}
                onChange={(event) => {
                  setLoading(true);
                  setStatutPaiement(event.target.value);
                }}
              >
                <option value="">Tous les statuts</option>
                <option value="PAYEE">Payées</option>
                <option value="NON_PAYEE">Non payées</option>
              </select>
            </label>
          </div>
          <button
            type="button"
            className="btn-secondary"
            onClick={() => {
              setLoading(true);
              setSalleIdFiltre("");
              setStatutPaiement("");
            }}
            disabled={!salleIdFiltre && !statutPaiement}
          >
            Réinitialiser les filtres
          </button>

          {error && <p className="error" role="alert">{error}</p>}

          {loading ? (
            <p role="status">Chargement du planning...</p>
          ) : !error && reservations.length === 0 ? (
            <p className="empty-state">
              {salleIdFiltre || statutPaiement
                ? "Aucune réservation ne correspond aux filtres sélectionnés."
                : "Aucune réservation pour cette date."}
            </p>
          ) : !error && (
            <div className="table-wrapper">
              <table className="salles-table">
                <thead>
                  <tr>
                    <th>Salle</th>
                    <th>Créneau</th>
                    <th>Nature</th>
                    <th>Client</th>
                    <th>Participants</th>
                    <th>Tarif appliqué</th>
                    <th>Actions</th>
                  </tr>
                </thead>
                <tbody>
                  {reservations.map((r) => (
                    <tr key={r.id}>
                      <th scope="row">{r.salleNom}</th>
                      <td>{formatTime(r.heureDebut)} - {formatTime(r.heureFin)}</td>
                      <td>{r.libelleNature || r.nature}</td>
                      <td>{r.client}</td>
                      <td>
                        {r.nombrePersonnes}
                        {r.salleCapacite ? ` / ${r.salleCapacite}` : ""}
                      </td>
                      <td>{formatTarifApplique(r.tarifHoraireApplique, r.tarifJournalierApplique)}</td>
                      <td>
                        {/* Ni payée, ni commencée/passée : sinon le serveur refuserait la modification */}
                        {estModifiable(r) ? (
                          <button
                            type="button"
                            className="btn-secondary"
                            aria-label={`Modifier la réservation ${r.salleNom} de ${formatTime(r.heureDebut)}`}
                            onClick={() => ouvrirModification(r)}
                          >
                            Modifier
                          </button>
                        ) : (
                          <span className="subtitle">
                            {r.payee ? "Payée : non modifiable" : "Commencée ou passée"}
                          </span>
                        )}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </section>
      </main>
    </>
  );
}
