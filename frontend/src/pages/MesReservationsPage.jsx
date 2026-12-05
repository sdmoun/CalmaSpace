import { useCallback, useEffect, useState } from "react";
import apiClient from "../api/client";
import Navbar from "../components/Navbar";
import ReservationForm, { formatMontant } from "../components/ReservationForm";
import { estModifiable } from "../utils/reservations";

// US6.1 CA4 : tarif figé à la création/modification, ex. « 10 DT/h – 60 DT/jour ».
// Null pour les réservations antérieures à cette règle (jamais recalculé).
function formatTarifApplique(tarifHoraireApplique, tarifJournalierApplique) {
  if (tarifHoraireApplique == null || tarifJournalierApplique == null) return "-";
  return `${formatMontant(tarifHoraireApplique)}/h – ${formatMontant(tarifJournalierApplique)}/jour`;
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

export default function MesReservationsPage() {
  const [reservations, setReservations] = useState({ aVenir: [], passees: [] });
  const [activeTab, setActiveTab] = useState("aVenir");
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  // US5.9 : réservation en cours de modification (null = aucun formulaire ouvert)
  const [enModification, setEnModification] = useState(null);
  const [salles, setSalles] = useState(null);
  const [erreurSalles, setErreurSalles] = useState("");

  // Les setState sont faits dans les callbacks de la promesse (pas directement dans l'effet)
  const chargerReservations = useCallback(() => {
    apiClient.get("/reservations/me")
      .then(({ data }) => {
        setReservations({
          aVenir: Array.isArray(data?.aVenir) ? data.aVenir : [],
          passees: Array.isArray(data?.passees) ? data.passees : [],
        });
      })
      .catch((err) => {
        setError(err.response?.data?.error || "Impossible de charger vos réservations.");
      })
      .finally(() => setLoading(false));
  }, []);

  useEffect(() => {
    chargerReservations();
  }, [chargerReservations]);

  // Ouvre le formulaire de modification ; la liste des salles n'est chargée qu'une fois
  const ouvrirModification = (reservation) => {
    setEnModification(reservation);
    if (salles) return;
    setErreurSalles("");
    apiClient.get("/salles/actives")
      .then(({ data }) => setSalles(Array.isArray(data) ? data : []))
      .catch(() => setErreurSalles("Impossible de charger la liste des salles."));
  };

  const totalCount = reservations.aVenir.length + reservations.passees.length;
  const displayedList = activeTab === "aVenir" ? reservations.aVenir : reservations.passees;

  return (
    <>
      <Navbar />
      <main className="page page-wide">
        <div className="salles-header">
          <div>
            <h1>Mes réservations</h1>
            <p className="subtitle">Suivez vos réservations à venir et passées.</p>
          </div>
        </div>

        {error && <p className="error" role="alert">{error}</p>}

        {enModification && (
          <section style={{ marginBottom: "1.5rem" }}>
            {erreurSalles ? (
              <p className="error" role="alert">{erreurSalles}</p>
            ) : !salles ? (
              <p>Chargement des salles...</p>
            ) : (
              // key : un nouveau formulaire (pré-rempli) pour chaque réservation modifiée
              <ReservationForm
                key={enModification.id}
                reservation={enModification}
                salles={salles}
                onSuccess={chargerReservations}
                onCancel={() => setEnModification(null)}
              />
            )}
          </section>
        )}

        {loading ? (
          <p role="status">Chargement de vos réservations...</p>
        ) : !error && totalCount === 0 ? (
          <p className="empty-state">Vous n&apos;avez aucune réservation.</p>
        ) : !error && (
          <>
            <div className="tabs" role="tablist" aria-label="Filtrer mes réservations">
              <button
                type="button"
                role="tab"
                aria-selected={activeTab === "aVenir"}
                className={`tab-button ${activeTab === "aVenir" ? "active" : ""}`}
                onClick={() => setActiveTab("aVenir")}
              >
                À venir ({reservations.aVenir.length})
              </button>
              <button
                type="button"
                role="tab"
                aria-selected={activeTab === "passees"}
                className={`tab-button ${activeTab === "passees" ? "active" : ""}`}
                onClick={() => setActiveTab("passees")}
              >
                Passées ({reservations.passees.length})
              </button>
            </div>

            {displayedList.length === 0 ? (
              <p className="empty-state">
                {activeTab === "aVenir"
                  ? "Vous n'avez aucune réservation à venir."
                  : "Vous n'avez aucune réservation passée."}
              </p>
            ) : (
              <div className="table-wrapper">
                <table className="salles-table">
                  <thead>
                    <tr>
                      <th>Salle</th>
                      <th>Type de salle</th>
                      <th>Date</th>
                      <th>Créneau</th>
                      <th>Nature</th>
                      <th>Participants</th>
                      <th>Tarif appliqué</th>
                      <th>Statut de paiement</th>
                      {activeTab === "aVenir" && <th>Actions</th>}
                    </tr>
                  </thead>
                  <tbody>
                    {displayedList.map((reservation) => (
                      <tr key={reservation.id}>
                        <th scope="row">{reservation.salleNom}</th>
                        <td>{reservation.typeSalle || "-"}</td>
                        <td>{formatDate(reservation.date)}</td>
                        <td>
                          {formatTime(reservation.heureDebut)} - {formatTime(reservation.heureFin)}
                        </td>
                        <td>{reservation.libelleNature || reservation.nature}</td>
                        <td>{reservation.nombrePersonnes}</td>
                        <td>{formatTarifApplique(reservation.tarifHoraireApplique, reservation.tarifJournalierApplique)}</td>
                        <td>
                          <span
                            className={`status-badge ${
                              reservation.payee ? "status-active" : "status-unpaid"
                            }`}
                          >
                            {reservation.payee ? "Payée" : "Non payée"}
                          </span>
                        </td>
                        {activeTab === "aVenir" && (
                          <td>
                            {estModifiable(reservation) ? (
                              <button
                                type="button"
                                className="btn-secondary"
                                aria-label={`Modifier la réservation ${reservation.salleNom} du ${formatDate(reservation.date)}`}
                                onClick={() => ouvrirModification(reservation)}
                              >
                                Modifier
                              </button>
                            ) : (
                              <span className="subtitle">
                                {reservation.payee ? "Payée : non modifiable" : "En cours"}
                              </span>
                            )}
                          </td>
                        )}
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </>
        )}
      </main>
    </>
  );
}
