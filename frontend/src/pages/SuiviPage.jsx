import { useCallback, useEffect, useState } from "react";
import apiClient from "../api/client";
import Navbar from "../components/Navbar";
import ReservationForm, { formatMontant } from "../components/ReservationForm";
import { estModifiable } from "../utils/reservations";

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

// US6.1 CA4 : tarif figé à la création/modification, ex. « 10 DT/h – 60 DT/jour ».
// Null pour les réservations antérieures à cette règle (jamais recalculé).
function formatTarifApplique(tarifHoraireApplique, tarifJournalierApplique) {
  if (tarifHoraireApplique == null || tarifJournalierApplique == null) return "-";
  return `${formatMontant(tarifHoraireApplique)}/h – ${formatMontant(tarifJournalierApplique)}/jour`;
}

/**
 * Suivi des réservations : saisie par l'agent + liste de toutes les réservations ou planning d'une journée,
 * confirmation des réservations en attente et modification (US5.4, US5.10, US7.1, US7.2).
 */
export default function SuiviPage() {
  const [toutes, setToutes] = useState(true);
  const [date, setDate] = useState("");
  const [salleIdFiltre, setSalleIdFiltre] = useState("");
  const [statutPaiement, setStatutPaiement] = useState("");
  const [reservations, setReservations] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [message, setMessage] = useState("");
  const [confirmBusyId, setConfirmBusyId] = useState(null);
  // US5.10 : réservation en cours de modification (null = aucun formulaire de modification ouvert)
  const [enModification, setEnModification] = useState(null);
  const [salles, setSalles] = useState(null);
  const [erreurSalles, setErreurSalles] = useState("");

  // Les setState sont faits dans les callbacks de la promesse (pas directement dans l'effet)
  const chargerPlanning = useCallback(() => {
    const params = {};
    if (toutes) {
      params.toutes = true;
    } else if (date) {
      params.date = date;
    }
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
        setError(err.response?.data?.error || "Impossible de charger les réservations.");
      })
      .finally(() => setLoading(false));
  }, [toutes, date, salleIdFiltre, statutPaiement]);

  useEffect(() => {
    chargerPlanning();
  }, [chargerPlanning]);

  // Liste des salles actives (nom + type) : pour choisir la salle par son nom, pas par son identifiant.
  useEffect(() => {
    apiClient.get("/salles/actives")
      .then(({ data }) => setSalles(Array.isArray(data) ? data : []))
      .catch(() => setErreurSalles("Impossible de charger la liste des salles."));
  }, []);

  const ouvrirModification = (reservation) => setEnModification(reservation);

  const confirmerReservation = async (reservation) => {
    setConfirmBusyId(reservation.id);
    setError("");
    setMessage("");
    try {
      await apiClient.patch(`/suivi/reservations/${reservation.id}/confirmer`);
      setMessage(`Réservation de ${reservation.client} (${reservation.salleNom}) confirmée.`);
      chargerPlanning();
    } catch (err) {
      setError(err.response?.data?.error || "Impossible de confirmer la réservation.");
    } finally {
      setConfirmBusyId(null);
    }
  };

  return (
    <>
      <Navbar />
      <main className="page page-full">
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
          <h2>{toutes ? "Toutes les réservations des clients" : "Planning du jour"}</h2>

          <div className="agent-form-grid">
            <label>
              Date du planning
              <input
                type="date"
                value={date}
                onChange={(e) => {
                  const valeur = e.target.value;
                  setLoading(true);
                  setDate(valeur);
                  setToutes(!valeur);
                }}
              />
            </label>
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

          <div className="form-actions" style={{ marginBottom: "1rem" }}>
            <button
              type="button"
              className="btn-secondary"
              onClick={() => {
                setLoading(true);
                setToutes(true);
                setDate("");
                setSalleIdFiltre("");
                setStatutPaiement("");
              }}
              disabled={!salleIdFiltre && !statutPaiement && toutes}
            >
              Réinitialiser les filtres
            </button>
          </div>

          {error && <p className="error" role="alert">{error}</p>}
          {message && <p className="info" role="status">{message}</p>}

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
                    <th>Date</th>
                    <th>Créneau</th>
                    <th>Nature</th>
                    <th>Client</th>
                    <th>Participants</th>
                    <th>Tarif appliqué</th>
                    <th>Statut</th>
                    <th>Actions</th>
                  </tr>
                </thead>
                <tbody>
                  {reservations.map((r) => {
                    const estEnAttente = r.statut === "EN_ATTENTE";
                    return (
                      <tr key={r.id}>
                        <th scope="row">{r.salleNom}</th>
                        <td>{formatDate(r.date)}</td>
                        <td>{formatTime(r.heureDebut)} - {formatTime(r.heureFin)}</td>
                        <td>{r.libelleNature || r.nature}</td>
                        <td>{r.client}</td>
                        <td>
                          {r.nombrePersonnes}
                          {r.salleCapacite ? ` / ${r.salleCapacite}` : ""}
                        </td>
                        <td>{formatTarifApplique(r.tarifHoraireApplique, r.tarifJournalierApplique)}</td>
                        <td>
                          <span
                            className={`status-badge ${
                              estEnAttente ? "status-unpaid" : "status-active"
                            }`}
                          >
                            {r.libelleStatut || (estEnAttente ? "En attente" : "Confirmée")}
                          </span>
                        </td>
                        <td>
                          <div className="client-actions">
                            {estEnAttente && (
                              <button
                                type="button"
                                disabled={confirmBusyId === r.id}
                                aria-label={`Confirmer la réservation ${r.salleNom} de ${r.client}`}
                                onClick={() => confirmerReservation(r)}
                              >
                                {confirmBusyId === r.id ? "Confirmation..." : "Confirmer"}
                              </button>
                            )}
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
                              !estEnAttente && (
                                <span className="subtitle">
                                  {r.payee ? "Payée : non modifiable" : "Commencée ou passée"}
                                </span>
                              )
                            )}
                          </div>
                        </td>
                      </tr>
                    );
                  })}
                </tbody>
              </table>
            </div>
          )}
        </section>
      </main>
    </>
  );
}
