import { useCallback, useEffect, useState } from "react";
import apiClient from "../api/client";
import Navbar from "../components/Navbar";
import ReservationForm from "../components/ReservationForm";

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

/**
 * Suivi des réservations : saisie par l'agent + planning d'une journée (US5.4 CA4 :
 * le nombre de participants de chaque réservation est visible dans le planning).
 */
export default function SuiviPage() {
  const [date, setDate] = useState(aujourdHui());
  const [reservations, setReservations] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");

  // Les setState sont faits dans les callbacks de la promesse (pas directement dans l'effet)
  const chargerPlanning = useCallback(() => {
    apiClient
      .get("/suivi/reservations", { params: { date } })
      .then(({ data }) => {
        setReservations(Array.isArray(data) ? data : []);
        setError("");
      })
      .catch((err) => {
        setReservations([]);
        setError(err.response?.data?.error || "Impossible de charger le planning.");
      })
      .finally(() => setLoading(false));
  }, [date]);

  useEffect(() => {
    chargerPlanning();
  }, [chargerPlanning]);

  return (
    <>
      <Navbar />
      <main className="page page-wide">
        <h1>Suivi des réservations</h1>
        {/* Après une saisie réussie, on recharge le planning pour voir la nouvelle réservation */}
        <ReservationForm isAgentMode onSuccess={chargerPlanning} />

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

          {error && <p className="error" role="alert">{error}</p>}

          {loading ? (
            <p role="status">Chargement du planning...</p>
          ) : !error && reservations.length === 0 ? (
            <p className="empty-state">Aucune réservation pour cette date.</p>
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
