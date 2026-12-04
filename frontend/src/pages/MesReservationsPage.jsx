import { useEffect, useState } from "react";
import apiClient from "../api/client";
import Navbar from "../components/Navbar";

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

  useEffect(() => {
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
                      <th>Date</th>
                      <th>Créneau</th>
                      <th>Nature</th>
                      <th>Participants</th>
                      <th>Statut de paiement</th>
                    </tr>
                  </thead>
                  <tbody>
                    {displayedList.map((reservation) => (
                      <tr key={reservation.id}>
                        <th scope="row">{reservation.salleNom}</th>
                        <td>{formatDate(reservation.date)}</td>
                        <td>
                          {formatTime(reservation.heureDebut)} - {formatTime(reservation.heureFin)}
                        </td>
                        <td>{reservation.libelleNature || reservation.nature}</td>
                        <td>{reservation.nombrePersonnes}</td>
                        <td>
                          <span
                            className={`status-badge ${
                              reservation.payee ? "status-active" : "status-unpaid"
                            }`}
                          >
                            {reservation.payee ? "Payée" : "Non payée"}
                          </span>
                        </td>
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
