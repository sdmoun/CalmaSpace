import { useCallback, useEffect, useState } from "react";
import apiClient from "../api/client";
import Navbar from "../components/Navbar";
import ReservationForm from "../components/ReservationForm";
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

// US7.1 CA3 : heure de la dernière actualisation du planning, ex. 14h05 -> « 14:05 »
function formatHeureMinute(date) {
  if (!date) return null;
  const heures = String(date.getHours()).padStart(2, "0");
  const minutes = String(date.getMinutes()).padStart(2, "0");
  return `${heures}:${minutes}`;
}

// US7.1 CA3 : rafraîchissement automatique toutes les 30 s
const INTERVALLE_ACTUALISATION_MS = 30_000;

/**
 * Suivi des réservations : saisie par l'agent + planning d'une journée (US5.4 CA4 :
 * le nombre de participants de chaque réservation est visible dans le planning).
 * US5.10 : bouton « Modifier » sur chaque réservation du planning.
 */
export default function SuiviPage() {
  const [date, setDate] = useState(aujourdHui());
  const [reservations, setReservations] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  // US5.10 : réservation en cours de modification (null = aucun formulaire de modification ouvert)
  const [enModification, setEnModification] = useState(null);
  const [salles, setSalles] = useState(null);
  const [erreurSalles, setErreurSalles] = useState("");
  // US7.1 CA3 : horodatage de la dernière actualisation réussie, affiché à l'agent
  const [derniereMiseAJour, setDerniereMiseAJour] = useState(null);

  // Les setState sont faits dans les callbacks de la promesse (pas directement dans l'effet)
  const chargerPlanning = useCallback(() => {
    apiClient
      .get("/suivi/reservations", { params: { date } })
      .then(({ data }) => {
        setReservations(Array.isArray(data) ? data : []);
        setError("");
        setDerniereMiseAJour(new Date());
      })
      .catch((err) => {
        setReservations([]);
        setError(err.response?.data?.error || "Impossible de charger le planning.");
      })
      .finally(() => setLoading(false));
  }, [date]);

  useEffect(() => {
    chargerPlanning();
    // CA3 : les réservations créées ou annulées apparaissent sans rechargement manuel
    const intervalId = setInterval(chargerPlanning, INTERVALLE_ACTUALISATION_MS);
    return () => clearInterval(intervalId);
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
          <button type="button" className="btn-secondary" onClick={chargerPlanning}>
            Actualiser
          </button>
          {derniereMiseAJour && (
            <span className="subtitle" role="status">
              {" "}Mis à jour à {formatHeureMinute(derniereMiseAJour)}
            </span>
          )}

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
